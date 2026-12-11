package io.github.ratchette20.createnuclear.ponder;

import io.github.ratchette20.createnuclear.CreateNuclear;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/**
 * Tutoriels animés (Ponder). ATTENTION : écrit d'après la doc de Ponder (branche 1.21.1),
 * non compilé contre la version 1.20.1 : les noms de paquets/méthodes peuvent demander un ajustement.
 */
public final class NuclearPonderPlugin implements PonderPlugin {

    @Override
    public String getModId() {
        return CreateNuclear.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        for (PonderCatalog.Scene scene : PonderCatalog.SCENES) {
            var targets = scene.targets().stream().map(helper::asLocation).toList();
            // Le schéma est cherché dans assets/createnuclear/ponder/<schematic>.nbt
            helper.forComponents(targets)
                    .addStoryBoard(scene.schematic(), (builder, util) -> NuclearScenes.play(scene, builder, util));
        }
    }
}
