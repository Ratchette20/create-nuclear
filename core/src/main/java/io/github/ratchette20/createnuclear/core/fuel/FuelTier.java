package io.github.ratchette20.createnuclear.core.fuel;

import io.github.ratchette20.createnuclear.core.sim.ReactorSimulator;

import java.util.Optional;

/**
 * Niveaux de combustible. L'enrichissement fixe la puissance d'un assemblage (BASE_ASSEMBLY_MW x enrichissement)
 * et sa durée de vie ; passer au niveau supérieur coûte {@link #inputsForNextTier()} assemblages du niveau courant.
 */
public enum FuelTier {
    NONE("none", 0.0, 0),
    NATURAL("natural", 0.2, 3),
    LOW("low", 0.5, 3),
    HIGH("high", 1.0, 0);

    private final String id;
    private final double enrichment;
    private final int inputsForNext;

    FuelTier(String id, double enrichment, int inputsForNext) {
        this.id = id;
        this.enrichment = enrichment;
        this.inputsForNext = inputsForNext;
    }

    public String id() {
        return id;
    }

    /** Enrichissement de 0 à 1, tel que lu par la simulation de la cuve. */
    public double enrichment() {
        return enrichment;
    }

    /** Nombre d'assemblages de ce niveau consommés pour en obtenir un du niveau suivant (0 si dernier niveau). */
    public int inputsForNextTier() {
        return inputsForNext;
    }

    public boolean isLoaded() {
        return this != NONE;
    }

    public Optional<FuelTier> next() {
        return this == NATURAL ? Optional.of(LOW) : this == LOW ? Optional.of(HIGH) : Optional.empty();
    }

    /** Énergie thermique totale d'un assemblage sur sa vie, en gigajoules. */
    public double energyGj() {
        if (this == NONE) {
            return 0;
        }
        double ratedMw = ReactorSimulator.BASE_ASSEMBLY_MW * enrichment;
        return ratedMw * ReactorSimulator.fullPowerLifetimeS(enrichment) / 1000.0;
    }

    public static FuelTier fromIndex(int index) {
        FuelTier[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, index))];
    }
}
