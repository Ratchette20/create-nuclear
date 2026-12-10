package io.github.ratchette20.createnuclear.core.multiblock;

/** Les composants qu'on place à l'intérieur d'une cuve. */
public enum InternalKind {
    /** Emplacement de combustible : vide, ou chargé avec un assemblage (niveau = enrichissement, 0 si vide). */
    FUEL_CHANNEL,
    /** Grappe de contrôle (niveau = insertion de 0, retirée, à 1, entièrement insérée). */
    CONTROL_ROD,
    MODERATOR,
    REFLECTOR
}
