package io.github.ratchette20.createnuclear.core.structure;

/**
 * Les grandes structures d'une centrale. Chacune est un multibloc indépendant,
 * relié aux autres uniquement par des tuyaux.
 */
public enum StructureKind {
    REACTOR_VESSEL("reactor_vessel"),
    PRESSURIZER("pressurizer"),
    STEAM_GENERATOR("steam_generator"),
    CONDENSER("condenser"),
    COOLING_TOWER("cooling_tower");

    private final String id;

    StructureKind(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
