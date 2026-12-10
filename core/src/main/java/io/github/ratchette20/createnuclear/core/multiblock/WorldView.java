package io.github.ratchette20.createnuclear.core.multiblock;

/** Accès en lecture au monde. Côté Minecraft, une implémentation lit le niveau ; côté test, une grille. */
@FunctionalInterface
public interface WorldView {
    Cell at(Vec3i pos);
}
