package io.github.ratchette20.createnuclear.core.network;

/** Résultat de la lecture d'un relais par un pupitre. */
public sealed interface Reading {

    /** Relais vierge : rien à lire. */
    record Unbound() implements Reading {
    }

    /** Relais encodé, mais la structure n'est plus assemblée (détruite, modifiée, jamais réassemblée). */
    record SignalLost(StructureBinding binding) implements Reading {
    }

    record Live(StructureBinding binding, Telemetry telemetry) implements Reading {
    }
}
