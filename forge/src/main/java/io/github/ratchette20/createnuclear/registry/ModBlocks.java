package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.core.structure.StructureVariant;
import io.github.ratchette20.createnuclear.core.structure.StructureVariants;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Enregistre un bloc de paroi par variante de structure, générés depuis le registre de :core.
 * Les blocs fonctionnels (contrôleurs, ports, internes de cuve) viendront ensuite.
 */
public final class ModBlocks {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, CreateNuclear.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CreateNuclear.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreateNuclear.MOD_ID);

    public static final StructureVariants VARIANTS = StructureVariants.defaults();

    private static final List<RegistryObject<Item>> WALL_ITEMS = new ArrayList<>();

    static {
        for (StructureVariant variant : VARIANTS.all()) {
            // Nom de registre : "reactor_vessel_steel_wall"
            String name = variant.kind().id() + "_" + variant.id() + "_wall";
            RegistryObject<Block> block = BLOCKS.register(name, () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(5.0F, 6.0F + (float) variant.maxPressureBar() / 10F)
                            .requiresCorrectToolForDrops()));
            WALL_ITEMS.add(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        }

        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + CreateNuclear.MOD_ID))
                .icon(() -> WALL_ITEMS.get(0).get().getDefaultInstance())
                .displayItems((params, output) -> WALL_ITEMS.forEach(item -> output.accept(item.get())))
                .build());
    }

    private ModBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
