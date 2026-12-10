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
    public static final double K_MAX = 1.05;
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
        double k = K_MAX - (K_MAX - K_MIN) * rod;
        return k - TEMP_COEFFICIENT * (temperatureC - AMBIENT_C);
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
        if (fuelAssemblies == 0) {
            power = 0;
        }

        decayPower += (power - decayPower) * Math.min(1.0, dt / DECAY_TIME_S);
        double heatInKw = (thermalPowerMw() + DECAY_HEAT_FRACTION * decayPower * ratedPowerMw * fuelAssemblies) * 1000.0;
        double flow = clamp(coolantFlow, 0, 1);
        // Refroidissement : proportionnel au débit, à l'écart de température et à l'efficacité d'échange.
        // Dimensionné pour évacuer ~100 % de la puissance nominale vers 280 °C avec un débit nominal.
        double heatOutKw = flow * vessel.heatTransfer() * 1500.0 * ratedPowerMw * fuelAssemblies
                * Math.max(0, temperatureC - coolantC) / 300.0;
        double capacityKjPerK = vessel.heatCapacityKjK() * Math.max(1, fuelAssemblies);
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
