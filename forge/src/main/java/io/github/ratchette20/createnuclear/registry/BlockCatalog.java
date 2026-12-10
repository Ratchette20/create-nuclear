package io.github.ratchette20.createnuclear.registry;

import java.util.List;

/** Généré par tools/generate_assets.py : ne pas modifier à la main. */
public final class BlockCatalog {

    /**
     * Un bloc simple du mod.
     *
     * @param console      vrai pour un pupitre : bloc orienté, en gradins, qui n'occulte pas ses voisins
     * @param wallMaterial identifiant du matériau de core que ce bloc représente comme paroi de
     *                     structure, ou null si ce n'est pas une paroi
     */
    public record Entry(String name, float hardness, String wallMaterial, boolean console) {
    }

    public static final List<Entry> BLOCKS = List.of(
            new Entry("console_blank", 4.0F, null, true),
            new Entry("console_gauges", 4.0F, null, true),
            new Entry("console_levers", 4.0F, null, true),
            new Entry("console_screens", 4.0F, null, true),
            new Entry("copper_casing", 5.0F, "copper", false),
            new Entry("brass_casing", 5.0F, "brass", false),
            new Entry("steel_casing", 5.0F, "steel", false),
            new Entry("lead_casing", 5.0F, "lead", false),
            new Entry("concrete_casing", 4.0F, "concrete", false),
            new Entry("observation_window", 3.0F, "glass", false),
            new Entry("industrial_frame", 5.0F, "steel", false),
            new Entry("brass_bracket", 5.0F, "brass", false),
            new Entry("reactor_vessel_controller", 6.0F, "steel", false),
            new Entry("pressurizer_controller", 6.0F, "steel", false),
            new Entry("steam_generator_controller", 6.0F, "steel", false),
            new Entry("condenser_controller", 6.0F, "steel", false),
            new Entry("cooling_tower_controller", 6.0F, "steel", false),
            new Entry("fluid_port", 5.0F, "brass", false),
            new Entry("fuel_assembly", 4.0F, null, false),
            new Entry("control_rod", 4.0F, null, false),
            new Entry("graphite_moderator", 3.0F, null, false),
            new Entry("neutron_reflector", 4.0F, null, false)
    );

    private BlockCatalog() {
    }
}
