package io.github.ratchette20.createnuclear;

import io.github.ratchette20.createnuclear.registry.ModBlockEntities;
import io.github.ratchette20.createnuclear.registry.ModBlocks;
import io.github.ratchette20.createnuclear.registry.ModItems;
import io.github.ratchette20.createnuclear.registry.ModTabs;
import io.github.ratchette20.createnuclear.world.ServerStructures;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(CreateNuclear.MOD_ID)
public final class CreateNuclear {

    public static final String MOD_ID = "createnuclear";

    public CreateNuclear() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.register(modBus);
        ModBlockEntities.register(modBus);
        io.github.ratchette20.createnuclear.registry.ModRecipes.register(modBus);
        ModItems.register(modBus);
        ModTabs.register(modBus);
        io.github.ratchette20.createnuclear.registry.ModMenus.register(modBus);
        MinecraftForge.EVENT_BUS.addListener(ServerStructures::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(io.github.ratchette20.createnuclear.world.StructurePersistence::onServerStarted);
        MinecraftForge.EVENT_BUS.addListener(io.github.ratchette20.createnuclear.world.StructurePersistence::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(io.github.ratchette20.createnuclear.world.StructurePersistence::onServerTick);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> modBus.addListener(
                (net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(() -> {
                    net.minecraft.client.gui.screens.MenuScreens.register(
                            io.github.ratchette20.createnuclear.registry.ModMenus.CONSOLE.get(),
                            io.github.ratchette20.createnuclear.client.ConsoleScreen::new);
                    net.createmod.ponder.foundation.PonderIndex.addPlugin(
                            new io.github.ratchette20.createnuclear.ponder.NuclearPonderPlugin());
                })));
    }
}
