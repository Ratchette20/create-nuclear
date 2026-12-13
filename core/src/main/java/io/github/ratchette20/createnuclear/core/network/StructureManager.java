package io.github.ratchette20.createnuclear.core.network;

import io.github.ratchette20.createnuclear.core.multiblock.DetectionResult;
import io.github.ratchette20.createnuclear.core.multiblock.MultiblockDetector;
import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.multiblock.WorldView;
import io.github.ratchette20.createnuclear.core.sim.ReactorSimulator;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registre des structures assemblées. Assembler une structure l'enregistre, la fait vivre (simulation de la
 * cuve) et permet à un relais encodé d'en lire les données. Une structure qui n'est plus valide est retirée :
 * ses relais perdent le signal.
 *
 * <p>Ce registre est en mémoire. Côté Minecraft, il est sauvegardé via {@link #bindings()} et
 * {@link #reactorState}, puis reconstruit au chargement du monde par réassemblage.
 */
public final class StructureManager {

    private record Key(String dimension, Vec3i controller) {
    }

    private static final class Assembled {
        final DetectionResult.Valid detection;
        final ReactorSimulator simulator;   // null hors cuve
        ReactorSimulator.Status status = ReactorSimulator.Status.NORMAL;
        String fluid;
        int fluidMb;
        /** Mesures venues du circuit (pression, température, puissance d'arbre) ; null tant qu'aucun circuit ne les fournit. */
        Double circuitTemperatureC;
        Double circuitPressureBar;
        Double circuitPowerMw;

        Assembled(DetectionResult.Valid detection) {
            this.detection = detection;
            this.simulator = detection.kind() == StructureKind.REACTOR_VESSEL ? ReactorSimulator.of(detection) : null;
        }
    }

    private final Map<Key, Assembled> structures = new HashMap<>();

    /**
     * Assemble la structure dont fait partie le bloc cliqué (n'importe quel bloc de coque).
     * En cas d'échec, une structure déjà assemblée au même endroit est retirée : le monde fait foi.
     */
    public AssemblyOutcome assemble(String dimension, WorldView world, Vec3i clicked) {
        var controllers = MultiblockDetector.findControllers(world, clicked);
        if (controllers.isEmpty()) {
            return new AssemblyOutcome.Failure(DetectionResult.Problem.NOT_A_CONTROLLER, clicked);
        }
        if (controllers.size() > 1) {
            return new AssemblyOutcome.Failure(DetectionResult.Problem.MULTIPLE_CONTROLLERS, clicked);
        }
        Vec3i controller = controllers.get(0);
        Key key = new Key(dimension, controller);
        DetectionResult result = MultiblockDetector.detect(world, controller);
        if (result instanceof DetectionResult.Invalid invalid) {
            structures.remove(key);
            return new AssemblyOutcome.Failure(invalid.problem(), invalid.pos());
        }
        DetectionResult.Valid valid = (DetectionResult.Valid) result;
        structures.put(key, new Assembled(valid));
        return new AssemblyOutcome.Success(new StructureBinding(dimension, controller, valid.kind()), valid);
    }

    /** Encode un relais vierge sur une structure assemblée. */
    public Relay encode(Relay blank, StructureBinding binding) {
        return blank.encode(binding);
    }

    public boolean isAssembled(String dimension, Vec3i controller) {
        return structures.containsKey(new Key(dimension, controller));
    }

    public void disassemble(String dimension, Vec3i controller) {
        structures.remove(new Key(dimension, controller));
    }

    /**
     * Revérifie une structure après un changement dans le monde. Invalide : retirée, ses relais perdent le signal.
     * Valide et identique : la simulation continue. Valide mais modifiée (autre combustible, autres parois) :
     * repart d'un état froid.
     */
    public boolean revalidate(String dimension, WorldView world, Vec3i controller) {
        Key key = new Key(dimension, controller);
        Assembled old = structures.get(key);
        if (old == null) {
            return false;
        }
        DetectionResult result = MultiblockDetector.detect(world, controller);
        if (!(result instanceof DetectionResult.Valid valid)) {
            structures.remove(key);
            return false;
        }
        if (!valid.equals(old.detection)) {
            structures.put(key, new Assembled(valid));
        }
        return true;
    }

    /** Fait avancer la simulation d'une cuve ; sans effet pour les autres structures. */
    public void tick(String dimension, Vec3i controller, double coolantFlow, double coolantC, double dt) {
        Assembled a = structures.get(new Key(dimension, controller));
        if (a == null || a.simulator == null) {
            return;
        }
        a.status = a.simulator.step(a.detection.rodInsertion(), coolantFlow, coolantC, dt);
    }

    /** Structures assemblées, pour la sauvegarde. */
    public java.util.List<StructureBinding> bindings() {
        java.util.List<StructureBinding> out = new java.util.ArrayList<>();
        for (Map.Entry<Key, Assembled> e : structures.entrySet()) {
            out.add(new StructureBinding(e.getKey().dimension(), e.getKey().controller(), e.getValue().detection.kind()));
        }
        return out;
    }

    /** État dynamique de la cuve d'une structure assemblée, ou vide hors cuve. */
    public Optional<ReactorSimulator.State> reactorState(String dimension, Vec3i controller) {
        Assembled a = structures.get(new Key(dimension, controller));
        return a == null || a.simulator == null ? Optional.empty() : Optional.of(a.simulator.state());
    }

    /** Rétablit l'état dynamique d'une cuve après un rechargement ; sans effet si elle n'est pas assemblée. */
    public void restoreReactorState(String dimension, Vec3i controller, ReactorSimulator.State state) {
        Assembled a = structures.get(new Key(dimension, controller));
        if (a != null && a.simulator != null) {
            a.simulator.restore(state);
        }
    }

    /** Renseigne le fluide contenu (alimenté plus tard par la tuyauterie). */
    public void setFluid(String dimension, Vec3i controller, String fluid, int millibuckets) {
        Assembled a = structures.get(new Key(dimension, controller));
        if (a != null) {
            a.fluid = fluid;
            a.fluidMb = millibuckets;
        }
    }

    /** Structures assemblées d'une dimension, avec leur détection (pour construire les circuits). */
    public java.util.List<io.github.ratchette20.createnuclear.core.circuit.PlantBuilder.Structure> structures(String dimension) {
        java.util.List<io.github.ratchette20.createnuclear.core.circuit.PlantBuilder.Structure> out = new java.util.ArrayList<>();
        for (Map.Entry<Key, Assembled> e : structures.entrySet()) {
            if (e.getKey().dimension().equals(dimension)) {
                out.add(new io.github.ratchette20.createnuclear.core.circuit.PlantBuilder.Structure(
                        new StructureBinding(dimension, e.getKey().controller(), e.getValue().detection.kind()),
                        e.getValue().detection));
            }
        }
        return out;
    }

    /** Dimensions qui contiennent au moins une structure assemblée. */
    public java.util.Set<String> dimensions() {
        java.util.Set<String> out = new java.util.TreeSet<>();
        for (Key k : structures.keySet()) {
            out.add(k.dimension());
        }
        return out;
    }

    /** Le simulateur de la cuve d'une structure assemblée (vide hors cuve). */
    public Optional<ReactorSimulator> simulator(String dimension, Vec3i controller) {
        Assembled a = structures.get(new Key(dimension, controller));
        return a == null ? Optional.empty() : Optional.ofNullable(a.simulator);
    }

    public void setReactorStatus(String dimension, Vec3i controller, ReactorSimulator.Status status) {
        Assembled a = structures.get(new Key(dimension, controller));
        if (a != null) {
            a.status = status;
        }
    }

    /** Mesures du circuit auquel appartient la structure : elles remplacent celles qu'elle calculait seule. */
    public void setCircuitReading(String dimension, Vec3i controller, double temperatureC, double pressureBar,
                                  double powerMw, int fluidMb) {
        Assembled a = structures.get(new Key(dimension, controller));
        if (a != null) {
            a.circuitTemperatureC = temperatureC;
            a.circuitPressureBar = pressureBar;
            a.circuitPowerMw = powerMw;
            a.fluidMb = fluidMb;
            if (a.fluid == null) {
                a.fluid = "water";
            }
        }
    }

    public Optional<Telemetry> telemetry(String dimension, Vec3i controller) {
        Assembled a = structures.get(new Key(dimension, controller));
        if (a == null) {
            return Optional.empty();
        }
        DetectionResult.Valid d = a.detection;
        double temperature = a.circuitTemperatureC != null ? a.circuitTemperatureC
                : a.simulator != null ? a.simulator.temperatureC() : ReactorSimulator.AMBIENT_C;
        double pressure = a.circuitPressureBar != null ? a.circuitPressureBar
                : a.simulator != null ? a.simulator.pressureBar() : 1.0;
        double power = a.simulator != null ? a.simulator.thermalPowerMw()
                : a.circuitPowerMw != null ? a.circuitPowerMw : 0.0;
        // La cuve garde sa propre température de cœur ; les autres structures prennent celle du circuit.
        if (a.simulator != null) {
            temperature = a.simulator.temperatureC();
        }
        return Optional.of(new Telemetry(d.kind(), temperature, pressure, power, a.status, a.fluid, a.fluidMb,
                d.interiorVolume()));
    }

    /** Ce qu'un pupitre affiche pour le relais qu'on y a placé. */
    public Reading read(Relay relay) {
        if (!relay.isBound()) {
            return new Reading.Unbound();
        }
        StructureBinding b = relay.binding();
        return telemetry(b.dimension(), b.controller())
                .<Reading>map(t -> new Reading.Live(b, t))
                .orElseGet(() -> new Reading.SignalLost(b));
    }
}
