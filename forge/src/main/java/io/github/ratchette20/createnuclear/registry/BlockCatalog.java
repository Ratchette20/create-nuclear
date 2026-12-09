package io.github.ratchette20.createnuclear.registry;

import java.util.List;

/** Généré par tools/generate_assets.py : ne pas modifier à la main. */
public final class BlockCatalog {

    /** Un bloc simple du mod : nom de registre et dureté. */
    public record Entry(String name, float hardness) {
    }

    public static final List<Entry> BLOCKS = List.of(
            new Entry("reactor_vessel_copper_casing", 5.0F),
            new Entry("reactor_vessel_steel_casing", 5.0F),
            new Entry("reactor_vessel_reinforced_casing", 5.0F),
            new Entry("pressurizer_steel_casing", 5.0F),
            new Entry("pressurizer_reinforced_casing", 5.0F),
            new Entry("steam_generator_copper_tubes_casing", 5.0F),
            new Entry("steam_generator_steel_tubes_casing", 5.0F),
            new Entry("condenser_water_cooled_casing", 5.0F),
            new Entry("condenser_air_cooled_casing", 5.0F),
            new Entry("cooling_tower_natural_draft_casing", 5.0F),
            new Entry("cooling_tower_forced_draft_casing", 5.0F),
            new Entry("reactor_vessel_controller", 6.0F),
            new Entry("pressurizer_controller", 6.0F),
            new Entry("steam_generator_controller", 6.0F),
            new Entry("condenser_controller", 6.0F),
            new Entry("cooling_tower_controller", 6.0F),
            new Entry("fluid_port", 5.0F),
            new Entry("fuel_assembly", 4.0F),
            new Entry("control_rod", 4.0F),
            new Entry("graphite_moderator", 3.0F),
            new Entry("neutron_reflector", 4.0F)
    );

    private BlockCatalog() {
    }
}
