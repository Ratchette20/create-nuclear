package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.block.ConsoleBlock;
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
 * Enregistre les blocs de construction listés dans {@link BlockCatalog} (généré avec les textures).
 * Pour l'instant ce sont des blocs sans comportement : carcasses, contrôleurs, pupitres, port de
 * fluide et internes de cuve. La détection de multibloc et la logique viennent ensuite.
 */
public final class ModBlocks {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, CreateNuclear.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CreateNuclear.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreateNuclear.MOD_ID);

    private static final List<RegistryObject<Item>> BLOCK_ITEMS = new ArrayList<>();

    static {
        for (BlockCatalog.Entry entry : BlockCatalog.BLOCKS) {
            RegistryObject<Block> block = BLOCKS.register(entry.name(), () -> {
                BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .strength(entry.hardness(), 6.0F + entry.hardness() * 2.0F)
                        .requiresCorrectToolForDrops();
                // Un pupitre n'est pas un cube plein : il ne doit pas masquer les faces de ses voisins.
                return entry.console() ? new ConsoleBlock(props.noOcclusion()) : new Block(props);
            });
            BLOCK_ITEMS.add(ITEMS.register(entry.name(), () -> new BlockItem(block.get(), new Item.Properties())));
        }

        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + CreateNuclear.MOD_ID))
                .icon(() -> BLOCK_ITEMS.get(0).get().getDefaultInstance())
                .displayItems((params, output) -> BLOCK_ITEMS.forEach(item -> output.accept(item.get())))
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
