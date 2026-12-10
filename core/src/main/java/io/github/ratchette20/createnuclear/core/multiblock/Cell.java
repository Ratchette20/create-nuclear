package io.github.ratchette20.createnuclear.core.multiblock;

import io.github.ratchette20.createnuclear.core.structure.Material;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;

/**
 * Ce que le détecteur voit dans une case du monde.
 * Les parois, les contrôleurs et les ports sont tous des éléments de coque et ont un matériau.
 */
public record Cell(Type type, Material material, StructureKind kind, InternalKind internal) {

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

    public static final Cell EMPTY = new Cell(Type.EMPTY, null, null, null);
    public static final Cell OTHER = new Cell(Type.OTHER, null, null, null);

    public static Cell wall(Material material) {
        return new Cell(Type.WALL, material, null, null);
    }

    public static Cell port(Material material) {
        return new Cell(Type.PORT, material, null, null);
    }

    public static Cell controller(StructureKind kind, Material material) {
        return new Cell(Type.CONTROLLER, material, kind, null);
    }

    public static Cell internal(InternalKind internal) {
        return new Cell(Type.INTERNAL, null, null, internal);
    }

    /** Vrai pour les blocs qui forment la coque : paroi, contrôleur, port. */
    public boolean isShell() {
        return type == Type.WALL || type == Type.CONTROLLER || type == Type.PORT;
    }
}
