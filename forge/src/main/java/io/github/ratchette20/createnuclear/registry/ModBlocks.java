package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.block.ConsoleBlock;
import io.github.ratchette20.createnuclear.block.ControlRodBlock;
import io.github.ratchette20.createnuclear.block.FuelChannelBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Enregistre les blocs listés dans {@link BlockCatalog} (généré avec les textures) et leurs objets de bloc.
 * Le type de chaque bloc (cube, pupitre, emplacement de combustible, grappe) vient du catalogue.
 */
public final class ModBlocks {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, CreateNuclear.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CreateNuclear.MOD_ID);

    private static final List<RegistryObject<Item>> BLOCK_ITEMS = new ArrayList<>();
    private static final List<RegistryObject<Block>> CONSOLES = new ArrayList<>();

    static {
        for (BlockCatalog.Entry entry : BlockCatalog.BLOCKS) {
            RegistryObject<Block> block = BLOCKS.register(entry.name(), () -> create(entry));
            if (entry.kind().equals("console")) {
                CONSOLES.add(block);
            }
            BLOCK_ITEMS.add(ITEMS.register(entry.name(), () -> new BlockItem(block.get(), new Item.Properties())));
        }
    }

    private ModBlocks() {
    }

    private static Block create(BlockCatalog.Entry entry) {
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(entry.hardness(), 6.0F + entry.hardness() * 2.0F)
                .requiresCorrectToolForDrops();
        return switch (entry.kind()) {
            // Un pupitre n'est pas un cube plein : il ne doit pas masquer les faces de ses voisins.
            case "console" -> new ConsoleBlock(props.noOcclusion());
            case "machine" -> new io.github.ratchette20.createnuclear.block.NuclearMachineBlock(props.noOcclusion());
            case "pipe" -> new io.github.ratchette20.createnuclear.block.NuclearPipeBlock(props.noOcclusion());
            case "tower_wall" -> new io.github.ratchette20.createnuclear.block.TowerWallBlock(props.noOcclusion());
            case "fuel_channel" -> new FuelChannelBlock(props);
            case "control_rod" -> new ControlRodBlock(props);
            default -> new Block(props);
        };
    }

    /** Les quatre pupitres : ce sont eux qui portent un relais (voir ConsoleBlockEntity). */
    public static List<RegistryObject<Block>> consoles() {
        return Collections.unmodifiableList(CONSOLES);
    }

    public static List<RegistryObject<Item>> blockItems() {
        return Collections.unmodifiableList(BLOCK_ITEMS);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }
}
