package io.github.ratchette20.createnuclear.core.network;

import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;

/**
 * Désigne une structure assemblée : sa dimension et la position de son contrôleur.
 * C'est ce qu'un relais réseau encodé mémorise.
 */
public record StructureBinding(String dimension, Vec3i controller, StructureKind kind) {
}
