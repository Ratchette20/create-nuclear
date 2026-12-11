package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

/** Onglet créatif du mod : les objets d'abord, puis les blocs. */
public final class ModTabs {

    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreateNuclear.MOD_ID);

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + CreateNuclear.MOD_ID))
                .icon(() -> ModItems.ASSEMBLY_WRENCH.get().getDefaultInstance())
                .displayItems((params, output) -> {
                    ModItems.all().forEach(item -> output.accept(item.get()));
                    ModBlocks.blockItems().forEach(item -> output.accept(item.get()));
                })
                .build());
    }

    private ModTabs() {
    }

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
