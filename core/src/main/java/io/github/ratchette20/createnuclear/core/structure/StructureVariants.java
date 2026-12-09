package io.github.ratchette20.createnuclear.core.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static io.github.ratchette20.createnuclear.core.structure.StructureKind.*;

/**
 * Registre des variantes. Les valeurs sont un point de départ à équilibrer :
 * elles seront ensuite lues depuis la configuration ou un datapack.
 */
public final class StructureVariants {

    private final Map<StructureKind, Map<String, StructureVariant>> byKind = new EnumMap<>(StructureKind.class);

    public StructureVariants() {
        for (StructureKind kind : StructureKind.values()) {
            byKind.put(kind, new LinkedHashMap<>());
        }
    }

    public StructureVariants register(StructureVariant variant) {
        Map<String, StructureVariant> variants = byKind.get(variant.kind());
        if (variants.putIfAbsent(variant.id(), variant) != null) {
            throw new IllegalStateException("variante déjà enregistrée : " + variant.fullId());
        }
        return this;
    }

    public Optional<StructureVariant> get(StructureKind kind, String id) {
        return Optional.ofNullable(byKind.get(kind).get(id));
    }

    public List<StructureVariant> of(StructureKind kind) {
        return Collections.unmodifiableList(new ArrayList<>(byKind.get(kind).values()));
    }

    public List<StructureVariant> all() {
        List<StructureVariant> all = new ArrayList<>();
        for (StructureKind kind : StructureKind.values()) {
            all.addAll(byKind.get(kind).values());
        }
        return Collections.unmodifiableList(all);
    }

    /** Les variantes fournies avec le mod. */
    public static StructureVariants defaults() {
        StructureVariants v = new StructureVariants();

        // Cuve : du réacteur expérimental à la cuve de centrale.
        //                      type            id           bar    °C     kJ/K  échange vol  blindage
        v.register(new StructureVariant(REACTOR_VESSEL, "copper",    40,   320,   60, 0.90,  125, 0.20));
        v.register(new StructureVariant(REACTOR_VESSEL, "steel",    160,   450,  120, 0.75,  512, 0.55));
        v.register(new StructureVariant(REACTOR_VESSEL, "reinforced", 175, 600,  200, 0.60, 1331, 0.90));

        // Pressuriseur : plus il est solide, plus il tient une pression élevée (REP).
        v.register(new StructureVariant(PRESSURIZER, "steel",       170,   400,   80, 0.70,   64, 0.40));
        v.register(new StructureVariant(PRESSURIZER, "reinforced",  200,   450,  140, 0.65,  216, 0.70));

        // Générateur de vapeur : tubes de cuivre (bon échange) ou d'acier (robuste).
        v.register(new StructureVariant(STEAM_GENERATOR, "copper_tubes", 120, 350,  90, 0.95,  216, 0.10));
        v.register(new StructureVariant(STEAM_GENERATOR, "steel_tubes",  170, 420, 130, 0.80,  343, 0.30));

        // Condenseur : refroidi par eau ou par air.
        v.register(new StructureVariant(CONDENSER, "water_cooled",  10, 150,  100, 0.95,  125, 0.00));
        v.register(new StructureVariant(CONDENSER, "air_cooled",    10, 160,   70, 0.55,  216, 0.00));

        // Tour aéroréfrigérante : tirage naturel (grande, passive) ou forcé (compacte, consomme de la rotation).
        v.register(new StructureVariant(COOLING_TOWER, "natural_draft", 2, 120, 400, 0.70, 4096, 0.00));
        v.register(new StructureVariant(COOLING_TOWER, "forced_draft",  2, 120, 150, 0.85,  729, 0.00));

        return v;
    }
}
