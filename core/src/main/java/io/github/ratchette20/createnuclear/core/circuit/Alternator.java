package io.github.ratchette20.createnuclear.core.circuit;

/** Convertit la puissance mécanique d'un arbre en puissance électrique. */
public final class Alternator {

    public static final double DEFAULT_EFFICIENCY = 0.92;

    private final double efficiency;

    public Alternator() {
        this(DEFAULT_EFFICIENCY);
    }

    public Alternator(double efficiency) {
        if (efficiency <= 0 || efficiency > 1) {
            throw new IllegalArgumentException("rendement invalide : " + efficiency);
        }
        this.efficiency = efficiency;
    }

    /** @param shaftKw puissance mécanique reçue, en kW */
    public double electricKw(double shaftKw) {
        return Math.max(0, shaftKw) * efficiency;
    }
}
