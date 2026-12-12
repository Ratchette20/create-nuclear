package io.github.ratchette20.createnuclear.core.network;

import io.github.ratchette20.createnuclear.core.circuit.CircuitGraph;
import io.github.ratchette20.createnuclear.core.circuit.PlantBuilder;
import io.github.ratchette20.createnuclear.core.circuit.PlantSimulator;
import io.github.ratchette20.createnuclear.core.multiblock.WorldView;
import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fait vivre toutes les structures assemblées d'une dimension : reconstruit les circuits depuis les tuyaux du monde,
 * fait avancer la simulation de la centrale, puis renvoie les mesures de chaque circuit aux structures (pupitres).
 * Quand la tuyauterie change, la centrale est reconstruite : les circuits repartent à froid, les cuves gardent leur état.
 */
public final class PlantRuntime {

    private static final class Running {
        final String signature;
        final PlantBuilder.Plant plant;
        final PlantSimulator sim;

        Running(String signature, PlantBuilder.Plant plant, PlantSimulator sim) {
            this.signature = signature;
            this.plant = plant;
            this.sim = sim;
        }
    }

    /** Seuil de défaut du cœur (statut non normal) avant la fusion, en secondes. */
    public static final double MELTDOWN_AFTER_S = 20.0;

    public enum IncidentType {
        /** Le circuit a cédé (pression ou température au-delà du maillon faible) : fuite en cours. */
        LEAK,
        /** Le cœur est resté en défaut trop longtemps : la structure est détruite. */
        MELTDOWN
    }

    public record Incident(String dimension, Vec3i controller, IncidentType type) {}

    private final java.util.List<Incident> incidents = new java.util.ArrayList<>();
    private final Map<StructureBinding, Double> faultSeconds = new HashMap<>();

    /** Incidents survenus depuis le dernier appel ; la vidange les retire. À exécuter côté Minecraft (effets). */
    public java.util.List<Incident> drainIncidents() {
        java.util.List<Incident> out = new java.util.ArrayList<>(incidents);
        incidents.clear();
        return out;
    }

    private final StructureManager manager;
    private final Map<String, Running> running = new HashMap<>();

    public PlantRuntime(StructureManager manager) {
        this.manager = manager;
    }

    /** Fait avancer la centrale de dt secondes pour une dimension dont on fournit la vue du monde. */
    public void step(String dimension, WorldView world, double dt) {
        List<PlantBuilder.Structure> structures = manager.structures(dimension);
        if (structures.isEmpty()) {
            running.remove(dimension);
            return;
        }
        PlantBuilder.Plant plant = PlantBuilder.build(world, structures);
        StringBuilder sig = new StringBuilder(signature(plant.graph()));
        for (PlantBuilder.Structure s : structures) {   // une cuve reconstruite (combustible changé) a un nouveau simulateur
            manager.simulator(dimension, s.binding().controller())
                    .ifPresent(sim -> sig.append('@').append(System.identityHashCode(sim)));
        }
        String signature = sig.toString();
        Running r = running.get(dimension);
        if (r == null || !r.signature.equals(signature)) {
            PlantSimulator sim = new PlantSimulator(plant.graph());
            for (PlantBuilder.Structure s : structures) {
                String id = PlantBuilder.id(s.binding());
                if (s.binding().kind() == StructureKind.REACTOR_VESSEL) {
                    manager.simulator(dimension, s.binding().controller()).ifPresent(sim2 -> {
                        sim.addReactor(id, sim2);
                        sim.setAutoScram(id, true);
                    });
                } else if (s.binding().kind() == StructureKind.TURBINE) {
                    sim.setValve(id, 1.0);   // provisoire : vanne grande ouverte tant qu'aucune commande n'existe
                }
            }
            r = new Running(signature, plant, sim);
            running.put(dimension, r);
        }
        for (PlantBuilder.Structure s : structures) {
            if (s.binding().kind() == StructureKind.REACTOR_VESSEL) {
                r.sim.setRods(PlantBuilder.id(s.binding()), s.detection().rodInsertion());
            }
        }
        r.sim.step(dt);

        for (PlantBuilder.Structure s : structures) {
            String id = PlantBuilder.id(s.binding());
            var reading = r.sim.read(id);
            double powerMw = s.binding().kind() == StructureKind.TURBINE ? r.sim.shaftKw(id) / 1000.0 : 0.0;
            int fluidMb = (int) Math.round(reading.fluidFraction() * s.detection().interiorVolume() * PlantSimulator.BLOCK_FLUID_MB);
            manager.setCircuitReading(dimension, s.binding().controller(), reading.temperatureC(), reading.pressureBar(),
                    powerMw, fluidMb);
            if (s.binding().kind() == StructureKind.REACTOR_VESSEL) {
                manager.setReactorStatus(dimension, s.binding().controller(), r.sim.reactorStatus(id));
            }
            if (reading.status() != PlantSimulator.Status.NORMAL) {
                incidents.add(new Incident(dimension, s.binding().controller(), IncidentType.LEAK));
            }
            if (s.binding().kind() == StructureKind.REACTOR_VESSEL) {
                if (r.sim.reactorStatus(id) == io.github.ratchette20.createnuclear.core.sim.ReactorSimulator.Status.NORMAL) {
                    faultSeconds.remove(s.binding());
                } else if (faultSeconds.merge(s.binding(), dt, Double::sum) >= MELTDOWN_AFTER_S) {
                    faultSeconds.remove(s.binding());
                    incidents.add(new Incident(dimension, s.binding().controller(), IncidentType.MELTDOWN));
                    manager.disassemble(dimension, s.binding().controller());
                }
            }
        }
    }

    /** Représentation de la topologie : nœuds, tuyaux (matériau) ; change quand on casse ou ajoute un tuyau. */
    private static String signature(CircuitGraph graph) {
        StringBuilder sb = new StringBuilder();
        for (CircuitGraph.Node n : graph.nodes().values()) {
            sb.append(n.id()).append(':').append(n.kind()).append(':').append(n.volume()).append(';');
        }
        for (CircuitGraph.Circuit c : graph.circuits()) {
            sb.append('|').append(c.endpoints()).append(c.closed()).append(c.maxPressureBar());
        }
        return sb.toString();
    }

    public PlantSimulator simulator(String dimension) {
        Running r = running.get(dimension);
        return r == null ? null : r.sim;
    }
}
