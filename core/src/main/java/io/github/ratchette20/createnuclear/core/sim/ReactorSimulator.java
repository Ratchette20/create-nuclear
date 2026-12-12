package io.github.ratchette20.createnuclear.core.sim;

import io.github.ratchette20.createnuclear.core.multiblock.DetectionResult;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import io.github.ratchette20.createnuclear.core.structure.StructureStats;

/**
 * Simulation simplifiée d'une cuve : réactivité, puissance, température, pression.
 * Aucune dépendance Minecraft. Un appel à {@link #step} fait avancer le temps de dt secondes.
 */
public final class ReactorSimulator {

    /** Réactivité avec barres totalement retirées / insérées. */
    /** Réactivité barres retirées, selon l'enrichissement e : K_BASE + K_ENRICHMENT * e (1,02 à 1,08). */
    public static final double K_BASE = 1.02;
    public static final double K_ENRICHMENT = 0.06;
    public static final double K_MAX = K_BASE + K_ENRICHMENT * 0.5;   // valeur de référence : enrichi (0,5)

    /** Réactivité maximale d'un cœur d'enrichissement moyen e (0 à 1). */
    public static double kMax(double enrichment) {
        return K_BASE + K_ENRICHMENT * clamp(enrichment, 0, 1);
    }

    /** Température d'équilibre approximative (barres retirées) : là où le coefficient de température annule l'excès de réactivité. */
    public static double equilibriumTemperatureC(double enrichment) {
        return AMBIENT_C + (kMax(enrichment) - 1.0) / TEMP_COEFFICIENT;
    }
    public static final double K_MIN = 0.90;
    /** Perte de réactivité par °C au-dessus de la température ambiante (effet Doppler, simplifié). */
    public static final double TEMP_COEFFICIENT = 0.00030;
    public static final double AMBIENT_C = 20.0;
    /** Temps caractéristique de variation de la puissance, en secondes. */
    public static final double GENERATION_TIME_S = 2.0;
    public static final double MIN_POWER = 1e-4;
    public static final double MAX_POWER = 1.5;
    /** Chaleur résiduelle : fraction de la puissance moyenne récente qui persiste après l'arrêt. */
    public static final double DECAY_HEAT_FRACTION = 0.07;
    /** Constante de temps de la moyenne de puissance, en secondes. */
    public static final double DECAY_TIME_S = 600.0;

    /** Puissance thermique d'un assemblage chargé à enrichissement 1, en MW. */
    public static final double BASE_ASSEMBLY_MW = 10.0;

    /**
     * Durée de vie d'un assemblage d'enrichissement 1 à pleine puissance, en secondes réelles (2 h).
     * Un assemblage moins enrichi dure moins longtemps : voir {@link #fullPowerLifetimeS(double)}.
     */
    public static final double BASE_LIFETIME_S = 7200.0;
    /** Perte de réactivité d'un combustible entièrement brûlé (poisons de fission, simplifié). */
    public static final double BURNUP_PENALTY = 0.04;

    /** Secondes de fonctionnement à pleine puissance avant épuisement, pour un enrichissement donné (0..1). */
    public static double fullPowerLifetimeS(double enrichment) {
        return BASE_LIFETIME_S * (0.5 + clamp(enrichment, 0, 1)) / 1.5;
    }

    public enum Status { NORMAL, OVERPRESSURE, OVERHEAT }

    /** Simulateur d'une cuve détectée : assemblages chargés et enrichissement moyen tirés de la structure. */
    public static ReactorSimulator of(DetectionResult.Valid vessel) {
        if (vessel.kind() != StructureKind.REACTOR_VESSEL) {
            throw new IllegalArgumentException("pas une cuve : " + vessel.kind());
        }
        double rated = BASE_ASSEMBLY_MW * Math.max(vessel.averageEnrichment(), 1e-9);
        return new ReactorSimulator(vessel.stats(), vessel.fuelLoaded(), rated);
    }

    private final StructureStats vessel;
    private final int fuelAssemblies;
    private final double ratedPowerMw;

    private double power = MIN_POWER;
    private double temperatureC = AMBIENT_C;
    private double decayPower = 0.0;
    /** Fraction de combustible consommée, 0 (neuf) à 1 (épuisé). */
    private double burnup = 0.0;
    private double lastHeatOutKw = 0.0;

    /**
     * @param vessel         caractéristiques de la cuve (déduites de ses parois)
     * @param fuelAssemblies nombre d'assemblages de combustible dans le cœur
     * @param ratedPowerMw   puissance thermique d'un assemblage à 100 % (MW)
     */
    public ReactorSimulator(StructureStats vessel, int fuelAssemblies, double ratedPowerMw) {
        if (fuelAssemblies < 0 || ratedPowerMw <= 0) {
            throw new IllegalArgumentException("cœur invalide");
        }
        this.vessel = vessel;
        this.fuelAssemblies = fuelAssemblies;
        this.ratedPowerMw = ratedPowerMw;
    }

    /** Réactivité effective pour une insertion des barres de 0 (retirées) à 1 (insérées). */
    public double reactivity(double rodInsertion) {
        double rod = clamp(rodInsertion, 0, 1);
        double kMax = kMax(ratedPowerMw / BASE_ASSEMBLY_MW);
        double k = kMax - (kMax - K_MIN) * rod;
        return k - BURNUP_PENALTY * burnup - TEMP_COEFFICIENT * (temperatureC - AMBIENT_C);
    }

    /**
     * @param rodInsertion barres de contrôle, 0 à 1
     * @param coolantFlow  débit de refroidissement normalisé, 0 (arrêté) à 1 (nominal)
     * @param coolantC     température du fluide qui entre dans la cuve
     * @param dt           pas de temps en secondes
     */
    public Status step(double rodInsertion, double coolantFlow, double coolantC, double dt) {
        double k = reactivity(rodInsertion);
        power = clamp(power * Math.exp((k - 1.0) * dt / GENERATION_TIME_S), MIN_POWER, MAX_POWER);
        if (fuelAssemblies == 0 || isDepleted()) {
            power = 0;
        }
        // Consommation proportionnelle à la puissance : à l'arrêt, presque rien ne brûle.
        burnup = Math.min(1.0, burnup + power * dt / fullPowerLifetimeS(ratedPowerMw / BASE_ASSEMBLY_MW));

        decayPower += (power - decayPower) * Math.min(1.0, dt / DECAY_TIME_S);
        double heatInKw = (thermalPowerMw() + DECAY_HEAT_FRACTION * decayPower * ratedPowerMw * fuelAssemblies) * 1000.0;
        double flow = clamp(coolantFlow, 0, 1);
        // Refroidissement : proportionnel au débit, à l'écart de température et à l'efficacité d'échange.
        // Dimensionné pour évacuer ~100 % de la puissance nominale vers 280 °C avec un débit nominal.
        double heatOutKw = flow * vessel.heatTransfer() * 1500.0 * ratedPowerMw * fuelAssemblies
                * Math.max(0, temperatureC - coolantC) / 300.0;
        double capacityKjPerK = vessel.heatCapacityKjK() * Math.max(1, fuelAssemblies);
        lastHeatOutKw = heatOutKw;
        temperatureC += (heatInKw - heatOutKw) * dt / capacityKjPerK;
        temperatureC = Math.max(temperatureC, Math.min(coolantC, AMBIENT_C));

        if (pressureBar() > vessel.maxPressureBar()) {
            return Status.OVERPRESSURE;
        }
        if (temperatureC > vessel.maxTemperatureC()) {
            return Status.OVERHEAT;
        }
        return Status.NORMAL;
    }

    /** Pression de vapeur saturante approchée : 1 bar à 100 °C, ~81 bar à 300 °C. */
    public double pressureBar() {
        return Math.max(1.0, Math.pow(temperatureC / 100.0, 4));
    }

    /** État dynamique sauvegardable (le cœur lui-même est redétecté depuis le monde). */
    public record State(double power, double temperatureC, double decayPower, double burnup) {}

    public State state() {
        return new State(power, temperatureC, decayPower, burnup);
    }

    public void restore(State s) {
        this.power = clamp(s.power(), MIN_POWER, MAX_POWER);
        this.temperatureC = Math.max(AMBIENT_C, s.temperatureC());
        this.decayPower = Math.max(0, s.decayPower());
        this.burnup = clamp(s.burnup(), 0, 1);
    }

    /** Fraction de combustible consommée (0 à 1). */
    public double burnup() {
        return burnup;
    }

    public boolean isDepleted() {
        return burnup >= 1.0;
    }

    /** Chaleur cédée au fluide lors du dernier pas, en kW (à fournir au circuit). */
    public double lastHeatOutKw() {
        return lastHeatOutKw;
    }

    public double power() {
        return power;
    }

    public double thermalPowerMw() {
        return power * ratedPowerMw * fuelAssemblies;
    }

    public double temperatureC() {
        return temperatureC;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
