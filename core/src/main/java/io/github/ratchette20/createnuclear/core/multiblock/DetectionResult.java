package io.github.ratchette20.createnuclear.core.multiblock;

import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import io.github.ratchette20.createnuclear.core.structure.StructureStats;

import java.util.List;
import java.util.Map;

/** Résultat de la détection : une structure valide, ou une erreur précise avec sa position. */
public sealed interface DetectionResult {

    /**
     * @param min            coin minimal de la boîte, parois comprises
     * @param max            coin maximal de la boîte, parois comprises
     * @param interiorVolume nombre de cases à l'intérieur de la coque
     * @param shellBlocks    nombre de blocs de coque
     * @param stats          caractéristiques déduites des matériaux de la coque
     * @param internals      nombre de composants internes par type (emplacements de combustible vides compris)
     * @param fuelLoaded     nombre d'emplacements de combustible chargés
     * @param enrichmentSum  somme des enrichissements des assemblages chargés
     * @param rodInsertion   insertion moyenne des grappes de contrôle (0 s'il n'y en a pas)
     * @param ports          positions des ports de fluide
     */
    record Valid(
            StructureKind kind,
            Vec3i min,
            Vec3i max,
            int interiorVolume,
            int shellBlocks,
            StructureStats stats,
            Map<InternalKind, Integer> internals,
            int fuelLoaded,
            double enrichmentSum,
            double rodInsertion,
            List<Vec3i> ports) implements DetectionResult {

        public int count(InternalKind kind) {
            return internals.getOrDefault(kind, 0);
        }

        /** Enrichissement moyen des assemblages chargés, 0 s'il n'y en a aucun. */
        public double averageEnrichment() {
            return fuelLoaded == 0 ? 0 : enrichmentSum / fuelLoaded;
        }
    }

    enum Problem {
        /** La case de départ n'est pas un contrôleur. */
        NOT_A_CONTROLLER,
        /** Un côté est trop petit pour avoir un intérieur. */
        TOO_SMALL,
        /** Un côté dépasse la taille maximale de la structure. */
        TOO_BIG,
        /** Il manque un bloc de coque (ou un bloc de coque est en trop et agrandit la boîte). */
        INCOMPLETE_SHELL,
        /** Un bloc de coque ou un bloc étranger se trouve à l'intérieur. */
        INTERIOR_BLOCKED,
        /** Plusieurs contrôleurs dans la même structure. */
        MULTIPLE_CONTROLLERS,
        /** Des composants internes dans une structure qui n'en accepte pas. */
        INTERNALS_NOT_ALLOWED
    }

    /** @param pos la case fautive, ou la case de départ si le problème est global */
    record Invalid(Problem problem, Vec3i pos) implements DetectionResult {
    }
}
