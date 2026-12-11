package io.github.ratchette20.createnuclear.core.structure;

/**
 * Les grandes structures d'une centrale. Chacune est un multibloc indépendant,
 * relié aux autres uniquement par des tuyaux.
 */
public enum StructureKind {
    REACTOR_VESSEL("reactor_vessel", 15, true),
    PRESSURIZER("pressurizer", 9, false),
    STEAM_GENERATOR("steam_generator", 13, false),
    CONDENSER("condenser", 13, false),
    COOLING_TOWER("cooling_tower", 31, false),
    /** Transforme la vapeur du circuit en mouvement (arbre), qui entraîne un alternateur. */
    TURBINE("turbine", 9, false);

    /** Taille minimale d'un côté, parois comprises : une coque, un intérieur d'au moins 1 bloc. */
    public static final int MIN_SIDE = 3;

    private final String id;
    private final int maxSide;
    private final boolean acceptsInternals;

    StructureKind(String id, int maxSide, boolean acceptsInternals) {
        this.id = id;
        this.maxSide = maxSide;
        this.acceptsInternals = acceptsInternals;
    }

    public String id() {
        return id;
    }

    public static java.util.Optional<StructureKind> fromId(String id) {
        for (StructureKind k : values()) {
            if (k.id.equals(id)) {
                return java.util.Optional.of(k);
            }
        }
        return java.util.Optional.empty();
    }

    /** Taille maximale d'un côté, parois comprises. */
    public int maxSide() {
        return maxSide;
    }

    /** Seule la cuve contient du combustible, des grappes, un modérateur et des réflecteurs. */
    public boolean acceptsInternals() {
        return acceptsInternals;
    }
}
