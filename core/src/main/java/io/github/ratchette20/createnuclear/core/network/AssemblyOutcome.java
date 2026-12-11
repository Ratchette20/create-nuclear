package io.github.ratchette20.createnuclear.core.network;

import io.github.ratchette20.createnuclear.core.multiblock.DetectionResult;
import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;

/** Résultat d'un assemblage : réussi avec la structure désignée, ou échec avec la raison et la case fautive. */
public sealed interface AssemblyOutcome {

    record Success(StructureBinding binding, DetectionResult.Valid detection) implements AssemblyOutcome {
    }

    /** @param pos la case à signaler au joueur */
    record Failure(DetectionResult.Problem problem, Vec3i pos) implements AssemblyOutcome {
    }
}
