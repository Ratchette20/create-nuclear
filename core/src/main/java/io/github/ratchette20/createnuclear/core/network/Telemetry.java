package io.github.ratchette20.createnuclear.core.network;

import io.github.ratchette20.createnuclear.core.sim.ReactorSimulator;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;

/**
 * Ce qu'un pupitre affiche d'une structure.
 *
 * @param fluid          fluide contenu, ou null s'il n'y en a pas encore (alimenté plus tard par la tuyauterie)
 * @param fluidMb        quantité de fluide en millibuckets
 * @param interiorVolume nombre de cases à l'intérieur
 */
public record Telemetry(
        StructureKind kind,
        double temperatureC,
        double pressureBar,
        double powerMw,
        ReactorSimulator.Status status,
        String fluid,
        int fluidMb,
        int interiorVolume) {
}
