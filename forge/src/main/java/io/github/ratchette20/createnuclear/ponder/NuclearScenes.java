package io.github.ratchette20.createnuclear.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;

/** Déroulé commun des scènes : plaque, coque qui apparaît couche par couche, puis un texte par étape. */
final class NuclearScenes {

    private NuclearScenes() {}

    static void play(PonderCatalog.Scene s, SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(s.id(), s.title());
        scene.configureBasePlate(0, 0, s.plate());
        scene.showBasePlate();
        scene.idle(10);

        // Les couches montent une à une (y = 1 est la première au-dessus de la plaque).
        for (int y = 1; y < s.height(); y++) {
            scene.world().showSection(util.select().layer(y), Direction.DOWN);
            scene.idle(4);
        }
        scene.idle(10);

        var focus = util.vector().centerOf(s.focusX(), s.focusY(), s.focusZ());
        var focusPos = util.grid().at(s.focusX(), s.focusY(), s.focusZ());
        for (String text : s.texts()) {
            scene.overlay().showText(80)
                    .text(text)
                    .pointAt(focus)
                    .placeNearTarget();
            scene.overlay().showOutline(PonderPalette.GREEN, "focus", util.select().position(focusPos), 60);
            scene.idle(90);
        }
        scene.markAsFinished();
    }
}
