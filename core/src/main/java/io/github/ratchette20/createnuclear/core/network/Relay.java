package io.github.ratchette20.createnuclear.core.network;

import java.util.Optional;

/**
 * Relais réseau : vierge, ou encodé sur une structure. Un relais encodé peut être placé dans un pupitre
 * pour en lire les données, et dupliqué pour distribuer l'information à plusieurs endroits.
 *
 * @param binding la structure visée, ou null si le relais est vierge
 */
public record Relay(StructureBinding binding) {

    public static Relay blank() {
        return new Relay(null);
    }

    public static Relay bound(StructureBinding binding) {
        if (binding == null) {
            throw new IllegalArgumentException("binding manquant");
        }
        return new Relay(binding);
    }

    public boolean isBound() {
        return binding != null;
    }

    /**
     * Encode un relais vierge sur une structure.
     *
     * @throws IllegalArgumentException si ce relais est déjà encodé (on ne réécrit pas par accident)
     */
    public Relay encode(StructureBinding target) {
        if (isBound()) {
            throw new IllegalArgumentException("relais déjà encodé");
        }
        return bound(target);
    }

    /** Duplication : un relais vierge reçoit l'encodage d'un relais encodé. Vide si l'un des deux ne convient pas. */
    public static Optional<Relay> duplicate(Relay source, Relay blank) {
        if (!source.isBound() || blank.isBound()) {
            return Optional.empty();
        }
        return Optional.of(bound(source.binding()));
    }
}
