package io.github.ratchette20.createnuclear.registry;

import java.util.List;

/** Généré par tools/generate_assets.py : ne pas modifier à la main. */
public final class BlockCatalog {

    /**
     * Un bloc du mod.
     *
     * @param wallMaterial identifiant du matériau de core que ce bloc représente comme paroi de
     *                     structure, ou null si ce n'est pas une paroi
     * @param kind         cube, console (pupitre orienté en gradins), fuel_channel ou control_rod
     */
    public record Entry(String name, float hardness, String wallMaterial, String kind) {
    }

    public static final List<Entry> BLOCKS = List.of(
            new Entry("console_blank", 4.0F, null, "console"),
            new Entry("console_gauges", 4.0F, null, "console"),
            new Entry("console_levers", 4.0F, null, "console"),
            new Entry("console_screens", 4.0F, null, "console"),
            new Entry("copper_casing", 5.0F, "copper", "cube"),
            new Entry("brass_casing", 5.0F, "brass", "cube"),
            new Entry("steel_casing", 5.0F, "steel", "cube"),
            new Entry("lead_casing", 5.0F, "lead", "cube"),
            new Entry("concrete_casing", 4.0F, "concrete", "cube"),
            new Entry("observation_window", 3.0F, "glass", "cube"),
            new Entry("industrial_frame", 5.0F, "steel", "cube"),
            new Entry("brass_bracket", 5.0F, "brass", "cube"),
            new Entry("reactor_vessel_controller", 6.0F, "steel", "cube"),
            new Entry("pressurizer_controller", 6.0F, "steel", "cube"),
            new Entry("steam_generator_controller", 6.0F, "steel", "cube"),
            new Entry("condenser_controller", 6.0F, "steel", "cube"),
            new Entry("cooling_tower_controller", 6.0F, "steel", "cube"),
            new Entry("turbine_controller", 6.0F, "steel", "cube"),
            new Entry("cooling_tower_wall", 4.0F, "concrete", "tower_wall"),
            new Entry("fluid_port", 5.0F, "brass", "cube"),
            new Entry("fuel_channel", 4.0F, null, "fuel_channel"),
            new Entry("control_rod", 4.0F, null, "control_rod"),
            new Entry("uranium_ore", 3.0F, null, "cube"),
            new Entry("deepslate_uranium_ore", 3.0F, null, "cube"),
            new Entry("lead_ore", 3.0F, null, "cube"),
            new Entry("deepslate_lead_ore", 3.0F, null, "cube"),
            new Entry("pipe_copper", 3.0F, null, "pipe"),
            new Entry("pipe_brass", 3.0F, null, "pipe"),
            new Entry("pipe_steel", 3.0F, null, "pipe"),
            new Entry("pipe_lead", 3.0F, null, "pipe"),
            new Entry("pump", 4.0F, null, "machine"),
            new Entry("valve", 4.0F, null, "machine"),
            new Entry("vent_pipe", 3.0F, null, "pipe"),
            new Entry("graphite_moderator", 3.0F, null, "cube"),
            new Entry("neutron_reflector", 4.0F, null, "cube")
    );

    /** Le bloc de ce nom, ou null s'il n'est pas dans le catalogue. */
    public static Entry byName(String name) {
        for (Entry entry : BLOCKS) {
            if (entry.name().equals(name)) {
                return entry;
            }
        }
        return null;
    }

    private BlockCatalog() {
    }
}
