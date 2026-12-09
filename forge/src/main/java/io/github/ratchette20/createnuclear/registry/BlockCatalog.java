package io.github.ratchette20.createnuclear.registry;

import java.util.List;

/** Généré par tools/generate_assets.py : ne pas modifier à la main. */
public final class BlockCatalog {

    /**
     * Un bloc simple du mod.
     *
     * @param wallMaterial identifiant du matériau de core que ce bloc représente comme paroi de
     *                     structure, ou null si ce n'est pas une paroi
     */
    public record Entry(String name, float hardness, String wallMaterial) {
    }

    public static final List<Entry> BLOCKS = List.of(
            new Entry("copper_casing", 5.0F, "copper"),
            new Entry("brass_casing", 5.0F, "brass"),
            new Entry("steel_casing", 5.0F, "steel"),
            new Entry("lead_casing", 5.0F, "lead"),
            new Entry("concrete_casing", 4.0F, "concrete"),
            new Entry("observation_window", 3.0F, "glass"),
            new Entry("industrial_frame", 5.0F, "steel"),
            new Entry("brass_bracket", 5.0F, "brass"),
            new Entry("reactor_vessel_controller", 6.0F, null),
            new Entry("pressurizer_controller", 6.0F, null),
            new Entry("steam_generator_controller", 6.0F, null),
            new Entry("condenser_controller", 6.0F, null),
            new Entry("cooling_tower_controller", 6.0F, null),
            new Entry("fluid_port", 5.0F, null),
            new Entry("fuel_assembly", 4.0F, null),
            new Entry("control_rod", 4.0F, null),
            new Entry("graphite_moderator", 3.0F, null),
            new Entry("neutron_reflector", 4.0F, null)
    );

    private BlockCatalog() {
    }
}
