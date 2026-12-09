package io.github.ratchette20.createnuclear;

import io.github.ratchette20.createnuclear.registry.ModBlocks;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(CreateNuclear.MOD_ID)
public final class CreateNuclear {

    public static final String MOD_ID = "createnuclear";

    public CreateNuclear() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.register(modBus);
    }
}
