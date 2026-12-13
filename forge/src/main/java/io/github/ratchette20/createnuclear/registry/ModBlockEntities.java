package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.block.ConsoleBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Blocs à mémoire. */
public final class ModBlockEntities {

    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, CreateNuclear.MOD_ID);

    public static final RegistryObject<BlockEntityType<ConsoleBlockEntity>> CONSOLE = TYPES.register("console",
            () -> BlockEntityType.Builder.of(ConsoleBlockEntity::new,
                    ModBlocks.consoles().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));

    private ModBlockEntities() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
