package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.item.AssemblyWrenchItem;
import io.github.ratchette20.createnuclear.item.BlankRelayItem;
import io.github.ratchette20.createnuclear.item.EncodedRelayItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Les objets du mod (les objets de bloc sont dans {@link ModBlocks}). Les noms viennent de {@link ItemCatalog}. */
public final class ModItems {

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CreateNuclear.MOD_ID);

    public static final RegistryObject<Item> ASSEMBLY_WRENCH = ITEMS.register(ItemCatalog.ASSEMBLY_WRENCH,
            () -> new AssemblyWrenchItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> NETWORK_RELAY_BLANK = ITEMS.register(ItemCatalog.NETWORK_RELAY_BLANK,
            () -> new BlankRelayItem(new Item.Properties()));
    public static final RegistryObject<Item> NETWORK_RELAY = ITEMS.register(ItemCatalog.NETWORK_RELAY,
            () -> new EncodedRelayItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> FUEL_ASSEMBLY = ITEMS.register(ItemCatalog.FUEL_ASSEMBLY,
            () -> new Item(new Item.Properties()));

    private ModItems() {
    }

    public static List<RegistryObject<Item>> all() {
        return List.of(ASSEMBLY_WRENCH, NETWORK_RELAY_BLANK, NETWORK_RELAY, FUEL_ASSEMBLY);
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
