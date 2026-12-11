package io.github.ratchette20.createnuclear.core.multiblock;

import io.github.ratchette20.createnuclear.core.structure.Material;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;

/**
 * Ce que le détecteur voit dans une case du monde.
 * Les parois, les contrôleurs et les ports sont tous des éléments de coque et ont un matériau.
 *
 * @param level pour un composant interne : enrichissement du combustible chargé (0 si l'emplacement est
 *              vide) ou insertion de la grappe, entre 0 et 1 ; ignoré pour les autres cases
 */
public record Cell(Type type, Material material, StructureKind kind, InternalKind internal, double level) {

    public enum Type {
        /** Air ou fluide : l'intérieur d'une structure peut en contenir. */
        EMPTY,
        WALL,
        CONTROLLER,
        PORT,
        INTERNAL,
        /** N'importe quel autre bloc : interdit dans une structure. */
        OTHER
    }

    public static final Cell EMPTY = new Cell(Type.EMPTY, null, null, null, 0);
    public static final Cell OTHER = new Cell(Type.OTHER, null, null, null, 0);

    public static Cell wall(Material material) {
        return new Cell(Type.WALL, material, null, null, 0);
    }

    public static Cell port(Material material) {
        return new Cell(Type.PORT, material, null, null, 0);
    }

    public static Cell controller(StructureKind kind, Material material) {
        return new Cell(Type.CONTROLLER, material, kind, null, 0);
    }

    public static Cell internal(InternalKind internal, double level) {
        if (level < 0 || level > 1) {
            throw new IllegalArgumentException("level hors [0,1] : " + level);
        }
        return new Cell(Type.INTERNAL, null, null, internal, level);
    }

    public static Cell internal(InternalKind internal) {
        return internal(internal, 0);
    }

    /** Vrai pour les blocs qui forment la coque : paroi, contrôleur, port. */
    public boolean isShell() {
        return type == Type.WALL || type == Type.CONTROLLER || type == Type.PORT;
    }
}
