package io.github.ratchette20.createnuclear.core.circuit;

import io.github.ratchette20.createnuclear.core.circuit.CircuitGraph.Circuit;
import io.github.ratchette20.createnuclear.core.circuit.CircuitGraph.Node;
import io.github.ratchette20.createnuclear.core.sim.ReactorSimulator;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fait vivre une centrale : chaque circuit a une température, une pression et une quantité de fluide partagées
 * par toutes ses structures. Les cuves y déposent leur chaleur, l'échangeur la passe du primaire au secondaire,
 * le condenseur la passe du circuit de vapeur au circuit de refroidissement, la tour la rejette dans l'air. Le pressuriseur maintient la pression d'un circuit fermé.
 * Simplifications : un seul fluide (eau), pas de turbine pour l'instant (la vapeur n'est pas encore consommée).
 */
public final class PlantSimulator {

    public static final double AMBIENT_C = ReactorSimulator.AMBIENT_C;
    /** Eau : 4,18 kJ/(kg·K), 1 case = 1 m³ = 1000 kg. */
    public static final double WATER_KJ_PER_K_BLOCK = 4180.0;
    public static final double BLOCK_FLUID_MB = 1000.0;
    /** Conductance de l'échangeur, kW/K par case d'intérieur et par unité d'échange de chaleur. */
    public static final double EXCHANGER_KW_PER_K_BLOCK = 40.0;
    public static final double TOWER_KW_PER_K_BLOCK = 30.0;
    public static final double CONDENSER_KW_PER_K_BLOCK = 15.0;
    /** Prise de vapeur d'une turbine, kW par kelvin au-dessus de 100 °C et par case, vanne ouverte. */
    public static final double TURBINE_KW_PER_K_BLOCK = 25.0;
    /** Rendement réel = cette part du rendement de Carnot (pertes mécaniques, frottements...). */
    public static final double TURBINE_CARNOT_SHARE = 0.6;
    /** Température de la source froide de la turbine (eau du condenseur), en °C. */
    public static final double COLD_SINK_C = 35.0;
    /** Chaleur latente de vaporisation de l'eau, kJ/kg (1 kg ≈ 1 mB). */
    public static final double LATENT_KJ_PER_MB = 2.257;
    /** Circulation naturelle d'un circuit sans pompe (thermosiphon), part du débit nominal. */
    public static final double NATURAL_FLOW = 0.15;
    /** Une pompe en marche assure le débit nominal de ce nombre de cases de circuit. */
    public static final double PUMP_VOLUME_BLOCKS = 30.0;
    /** Pression de consigne par défaut d'un pressuriseur, en bar. */
    public static final double DEFAULT_SETPOINT_BAR = 60.0;
    /** Fuite d'un circuit percé : part du fluide perdue par seconde. */
    public static final double LEAK_PER_S = 0.05;

    public enum Status { NORMAL, OVERPRESSURE, OVERHEAT, LEAK }

    /** Ce que chaque structure d'un circuit "voit" : identique pour toutes (c'est ce qui se transmet par les tuyaux). */
    public record Reading(int circuit, boolean closed, double temperatureC, double pressureBar,
                          double fluidFraction, Status status, String weakest) {}

    private static final class State {
        double temperatureC = AMBIENT_C;
        double pressureBar = 1.0;
        double fluidMb;
        double initialMb;
        boolean leaking;
        Status status = Status.NORMAL;
        String weakest = "";
        double flow = 1.0;
        Double manualFlow;
        double heatInKw;
    }

    private final CircuitGraph graph;
    private final List<Circuit> circuits;
    private final State[] states;
    private final Map<String, ReactorSimulator> reactors = new HashMap<>();
    private final Map<String, Double> rods = new HashMap<>();
    private final Map<String, Double> setpoints = new HashMap<>();
    private final Map<String, Double> valves = new HashMap<>();
    private final Map<String, Double> shaftKw = new HashMap<>();
    private final Map<String, ReactorSimulator.Status> reactorStatus = new HashMap<>();

    public PlantSimulator(CircuitGraph graph) {
        this.graph = graph;
        this.circuits = graph.circuits();
        this.states = new State[circuits.size()];
        for (Circuit c : circuits) {
            State s = new State();
            s.initialMb = s.fluidMb = c.volume() * BLOCK_FLUID_MB;
            states[c.index()] = s;
        }
    }

    public PlantSimulator addReactor(String nodeId, ReactorSimulator sim) {
        requireKind(nodeId, StructureKind.REACTOR_VESSEL);
        reactors.put(nodeId, sim);
        rods.put(nodeId, 1.0);
        return this;
    }

    public void setRods(String nodeId, double insertion) {
        rods.put(nodeId, insertion);
    }

    public void setSetpoint(String pressurizerId, double bar) {
        requireKind(pressurizerId, StructureKind.PRESSURIZER);
        setpoints.put(pressurizerId, bar);
    }

    /** Vanne d'admission d'une turbine : 0 (fermée) à 1 (grande ouverte). Fermée par défaut. */
    public void setValve(String turbineId, double opening) {
        requireKind(turbineId, StructureKind.TURBINE);
        valves.put(turbineId, Math.max(0, Math.min(1, opening)));
    }

    /** Puissance mécanique sur l'arbre de la turbine au dernier pas, en kW. */
    public double shaftKw(String turbineId) {
        return shaftKw.getOrDefault(turbineId, 0.0);
    }

    /** Débit des pompes du circuit qui contient ce côté de structure, de 0 à 1. */
    public void setFlow(String nodeId, int side, double flow) {
        states[circuitIndex(nodeId, side)].manualFlow = Math.max(0, Math.min(1, flow));
    }

    /** Arrêt d'urgence automatique : les barres s'insèrent si le circuit dépasse cette part de ses limites. */
    public static final double SCRAM_MARGIN = 0.9;

    private final java.util.Set<String> autoScram = new java.util.HashSet<>();

    public void setAutoScram(String reactorId, boolean enabled) {
        requireKind(reactorId, StructureKind.REACTOR_VESSEL);
        if (enabled) {
            autoScram.add(reactorId);
        } else {
            autoScram.remove(reactorId);
        }
    }

    /** True si les barres de cette cuve ont été insérées par la sécurité. */
    public boolean scrammed(String reactorId) {
        return scrammed.contains(reactorId);
    }

    private final java.util.Set<String> scrammed = new java.util.HashSet<>();

    /** État dynamique d'un circuit, pour la sauvegarde. */
    public record CircuitSave(double temperatureC, double fluidMb, boolean leaking, double flow) {}

    public java.util.List<CircuitSave> saveCircuits() {
        java.util.List<CircuitSave> out = new java.util.ArrayList<>();
        for (State s : states) {
            out.add(new CircuitSave(s.temperatureC, s.fluidMb, s.leaking, s.flow));
        }
        return out;
    }

    /** Recharge l'état des circuits (même topologie, donc même ordre) ; refuse un nombre de circuits différent. */
    public void restoreCircuits(java.util.List<CircuitSave> saved) {
        if (saved.size() != states.length) {
            throw new IllegalArgumentException("topologie différente : " + saved.size() + " circuits au lieu de " + states.length);
        }
        for (int i = 0; i < states.length; i++) {
            CircuitSave c = saved.get(i);
            states[i].temperatureC = Math.max(AMBIENT_C, c.temperatureC());
            states[i].fluidMb = Math.max(0, Math.min(states[i].initialMb, c.fluidMb()));
            states[i].leaking = c.leaking();
            states[i].flow = Math.max(0, Math.min(1, c.flow()));
        }
    }

    public Reading read(String nodeId, int side) {
        int i = circuitIndex(nodeId, side);
        State s = states[i];
        return new Reading(i, circuits.get(i).closed() && !s.leaking, s.temperatureC, s.pressureBar,
                s.initialMb == 0 ? 0 : s.fluidMb / s.initialMb, s.status, s.weakest);
    }

    public Reading read(String nodeId) {
        return read(nodeId, 0);
    }

    public ReactorSimulator.Status reactorStatus(String nodeId) {
        return reactorStatus.getOrDefault(nodeId, ReactorSimulator.Status.NORMAL);
    }

    public List<Circuit> circuits() {
        return circuits;
    }

    public void step(double dt) {
        for (State s : states) {
            s.heatInKw = 0;
        }
        // Débit de chaque circuit : commande manuelle, sinon pompes (si elles sont modélisées), sinon nominal.
        for (Circuit c : circuits) {
            State st = states[c.index()];
            if (st.manualFlow != null) {
                st.flow = st.manualFlow;
            } else if (graph.pumpsModelled()) {
                st.flow = Math.min(1.0, NATURAL_FLOW + c.pumps() * PUMP_VOLUME_BLOCKS / Math.max(1, c.volume()));
            } else {
                st.flow = 1.0;
            }
        }
        // 0. Sécurité : insertion automatique des barres près des limites du circuit.
        for (String id : autoScram) {
            State st = states[circuitIndex(id, 0)];
            Circuit c = circuits.get(circuitIndex(id, 0));
            if (st.pressureBar > SCRAM_MARGIN * c.maxPressureBar() || st.temperatureC > SCRAM_MARGIN * c.maxTemperatureC()) {
                rods.put(id, 1.0);
                scrammed.add(id);
            }
        }
        // 1. Cuves : elles voient la température et le débit effectif de leur circuit.
        for (Map.Entry<String, ReactorSimulator> e : reactors.entrySet()) {
            State s = states[circuitIndex(e.getKey(), 0)];
            double effectiveFlow = s.flow * fluidFraction(s);
            reactorStatus.put(e.getKey(), e.getValue().step(rods.get(e.getKey()), effectiveFlow, s.temperatureC, dt));
            s.heatInKw += e.getValue().lastHeatOutKw();
        }
        // 2. Échangeurs, condenseurs, tours.
        for (Node n : graph.nodes().values()) {
            switch (n.kind()) {
                case STEAM_GENERATOR -> exchange(n, EXCHANGER_KW_PER_K_BLOCK);
                case CONDENSER -> exchange(n, CONDENSER_KW_PER_K_BLOCK);
                case COOLING_TOWER -> reject(n, TOWER_KW_PER_K_BLOCK);
                case TURBINE -> {
                    State s = states[circuitIndex(n.id(), 0)];
                    double hot = Math.max(0, s.temperatureC - 100.0);
                    double carnot = s.temperatureC > 100.0
                            ? 1.0 - (COLD_SINK_C + 273.15) / (s.temperatureC + 273.15) : 0.0;
                    double drawKw = TURBINE_KW_PER_K_BLOCK * n.volume() * hot * valves.getOrDefault(n.id(), 0.0)
                            * s.flow * fluidFraction(s);
                    double work = drawKw * TURBINE_CARNOT_SHARE * carnot;
                    shaftKw.put(n.id(), work);
                    s.heatInKw -= work;   // seule la part convertie en travail quitte le circuit
                }
                default -> { }
            }
        }
        // 3. Température, pression, fuites, limites.
        for (Circuit c : circuits) {
            advance(c, states[c.index()], dt);
        }
    }

    /** Échangeur : la chaleur passe du côté 0 (chaud) au côté 1 sans mélange des fluides. */
    private void exchange(Node n, double kwPerKBlock) {
        State hot = states[circuitIndex(n.id(), 0)];
        State cold = states[circuitIndex(n.id(), 1)];
        double flow = Math.min(hot.flow * fluidFraction(hot), cold.flow * fluidFraction(cold));
        double kw = n.stats().heatTransfer() * kwPerKBlock * n.volume() * flow * (hot.temperatureC - cold.temperatureC);
        hot.heatInKw -= kw;
        cold.heatInKw += kw;
    }

    private void reject(Node n, double kwPerKBlock) {
        State s = states[circuitIndex(n.id(), 0)];
        double kw = n.stats().heatTransfer() * kwPerKBlock * n.volume() * s.flow * fluidFraction(s)
                * Math.max(0, s.temperatureC - AMBIENT_C);
        s.heatInKw -= kw;
    }

    private void advance(Circuit c, State s, double dt) {
        double fraction = fluidFraction(s);
        double capacity = c.volume() * WATER_KJ_PER_K_BLOCK * Math.max(0.02, fraction);
        s.temperatureC += s.heatInKw * dt / capacity;
        s.temperatureC = Math.max(s.temperatureC, AMBIENT_C);

        boolean open = !c.closed() || s.leaking;
        if (open && s.temperatureC > 100.0) {
            // À l'air libre l'eau ne dépasse pas 100 °C : l'excès de chaleur part en vapeur, donc en fluide perdu.
            double excessKj = (s.temperatureC - 100.0) * capacity;
            s.fluidMb = Math.max(0, s.fluidMb - excessKj / LATENT_KJ_PER_MB);
            s.temperatureC = 100.0;
        }
        if (s.leaking) {
            s.fluidMb = Math.max(0, s.fluidMb - s.initialMb * LEAK_PER_S * dt);
        }

        double saturation = Math.max(1.0, Math.pow(s.temperatureC / 100.0, 4));
        double setpoint = pressurizerSetpoint(c);
        s.pressureBar = open ? 1.0 : Math.max(saturation, setpoint);

        if (!s.leaking) {
            if (s.pressureBar > c.maxPressureBar()) {
                s.status = Status.OVERPRESSURE;
                s.weakest = c.weakestPressure();
                s.leaking = true;
            } else if (s.temperatureC > c.maxTemperatureC()) {
                s.status = Status.OVERHEAT;
                s.weakest = c.weakestTemperature();
                s.leaking = true;
            }
        }
        if (s.leaking && s.status == Status.NORMAL) {
            s.status = Status.LEAK;
        }
    }

    private double pressurizerSetpoint(Circuit c) {
        double best = 0;
        for (Node n : graph.nodes().values()) {
            if (n.kind() == StructureKind.PRESSURIZER && c.contains(n.id(), 0)) {
                best = Math.max(best, setpoints.getOrDefault(n.id(), DEFAULT_SETPOINT_BAR));
            }
        }
        return best;
    }

    private static double fluidFraction(State s) {
        return s.initialMb == 0 ? 0 : s.fluidMb / s.initialMb;
    }

    private int circuitIndex(String nodeId, int side) {
        for (Circuit c : circuits) {
            if (c.contains(nodeId, side)) {
                return c.index();
            }
        }
        throw new IllegalArgumentException("structure inconnue : " + nodeId + " côté " + side);
    }

    private void requireKind(String id, StructureKind kind) {
        Node n = graph.node(id);
        if (n == null || n.kind() != kind) {
            throw new IllegalArgumentException(id + " n'est pas un(e) " + kind);
        }
    }
}
