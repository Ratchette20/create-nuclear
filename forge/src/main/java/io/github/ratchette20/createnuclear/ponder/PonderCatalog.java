package io.github.ratchette20.createnuclear.ponder;

import java.util.List;

/** Généré par tools/generate_assets.py (tools/ponder_data.py) : ne pas modifier à la main. */
public final class PonderCatalog {

    /** Une scène Ponder : schéma, articles qui l'ouvrent, plaque de base, hauteur, point visé, textes. */
    public record Scene(String id, String schematic, List<String> targets, int plate, int height,
                        int focusX, int focusY, int focusZ, String title, List<String> texts) {}

    public static final List<Scene> SCENES = List.of(
        new Scene("reactor_vessel", "reactor_vessel", List.of("reactor_vessel_controller"), 7, 6, 2, 3, 1, "The reactor vessel", List.of("A vessel is a hollow box: its whole surface must be made of shell blocks.", "Place the controller on one face. Only one controller per structure.", "Inside you can arrange fuel channels, control rods and moderator.", "Max pressure and temperature are set by the weakest link of the shell.")),
        new Scene("mixed_materials", "mixed_materials", List.of("observation_window"), 7, 6, 2, 3, 1, "Mixing materials", List.of("Copper, brass, steel, lead, concrete: pick what you like, even mixed.", "The weakest material limits pressure and temperature.", "Heat capacity, transfer and shielding are block-weighted averages.", "Windows, frames and brackets are decorative: they count as their material.")),
        new Scene("pressurizer", "pressurizer", List.of("pressurizer_controller"), 5, 7, 1, 3, 0, "The pressurizer", List.of("The pressurizer is a separate structure, smaller than the vessel.", "Connect it to the vessel with pipes plugged into its fluid ports.", "It keeps the loop pressurized so the water does not boil.")),
        new Scene("steam_generator", "steam_generator", List.of("steam_generator_controller"), 5, 6, 1, 3, 0, "The steam generator", List.of("In a two-loop plant it separates the primary from the secondary loop.", "Hot primary water enters on one side; secondary water turns to steam.", "Steam goes on to the turbines, never touching the primary loop.")),
        new Scene("condenser", "condenser", List.of("condenser_controller"), 5, 4, 2, 2, 0, "The condenser", List.of("After the turbine, steam is turned back into liquid water.", "The water returns to the steam generator or the vessel.", "It rejects its heat to a cooling tower.")),
        new Scene("cooling_tower", "cooling_tower", List.of("cooling_tower_controller"), 7, 9, 3, 3, 0, "The cooling tower", List.of("The biggest structure: concrete is recommended for its thermal capacity.", "It takes hot water from the condenser through a port and returns it cooled.")),
        new Scene("assembly", "assembly", List.of("assembly_wrench", "network_relay", "network_relay_blank"), 5, 5, 1, 2, 2, "Assembling and encoding a relay", List.of("Build your structure, then right-click the controller with the assembly wrench.", "Hold a blank network relay: it is consumed and replaced by an encoded relay.", "Place the encoded relay in a console to read temperature, pressure and fluid.", "You can duplicate the relay to feed several consoles."))
    );

    private PonderCatalog() {}
}
