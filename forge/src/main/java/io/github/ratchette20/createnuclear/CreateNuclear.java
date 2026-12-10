package io.github.ratchette20.createnuclear;

import io.github.ratchette20.createnuclear.registry.ModBlocks;
import io.github.ratchette20.createnuclear.registry.ModItems;
import io.github.ratchette20.createnuclear.registry.ModTabs;
import io.github.ratchette20.createnuclear.world.ServerStructures;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(CreateNuclear.MOD_ID)
public final class CreateNuclear {

    public static final String MOD_ID = "createnuclear";

    public CreateNuclear() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.register(modBus);
        ModItems.register(modBus);
        ModTabs.register(modBus);
        MinecraftForge.EVENT_BUS.addListener(ServerStructures::onServerStopped);
    }
}
