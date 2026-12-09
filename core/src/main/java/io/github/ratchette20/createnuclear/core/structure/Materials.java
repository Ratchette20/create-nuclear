package io.github.ratchette20.createnuclear.core.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Registre des matériaux. Les valeurs sont un point de départ à équilibrer :
 * elles seront ensuite lues depuis la configuration ou un datapack.
 */
public final class Materials {

    private final Map<String, Material> byId = new LinkedHashMap<>();

    public Materials register(Material material) {
        if (byId.putIfAbsent(material.id(), material) != null) {
            throw new IllegalStateException("matériau déjà enregistré : " + material.id());
        }
        return this;
    }

    public Optional<Material> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public List<Material> all() {
        return Collections.unmodifiableList(new ArrayList<>(byId.values()));
    }

    /** Les matériaux fournis avec le mod. */
    public static Materials defaults() {
        return new Materials()
                //                  id         bar   °C    kJ/K  échange blindage
                .register(new Material("copper",   60, 350,   60, 0.95, 0.15))  // conduit très bien la chaleur, fragile
                .register(new Material("brass",    90, 380,   80, 0.85, 0.20))
                .register(new Material("steel",   170, 500,  120, 0.70, 0.50))  // le métal de pression
                .register(new Material("lead",    120, 450,  140, 0.50, 0.95))  // blindage
                .register(new Material("concrete", 40, 300,  400, 0.25, 0.80))  // masse et blindage, mauvais conducteur
                .register(new Material("glass",    80, 400,   40, 0.30, 0.30)); // vitre blindée : le point faible d'une paroi
    }
}
