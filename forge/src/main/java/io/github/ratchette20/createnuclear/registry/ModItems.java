package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.item.AssemblyWrenchItem;
import io.github.ratchette20.createnuclear.item.BlankRelayItem;
import io.github.ratchette20.createnuclear.item.EncodedRelayItem;
import io.github.ratchette20.createnuclear.core.fuel.FuelTier;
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
    public static final RegistryObject<Item> FUEL_ASSEMBLY_NATURAL = ITEMS.register(ItemCatalog.FUEL_ASSEMBLY_NATURAL,
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FUEL_ASSEMBLY_LOW = ITEMS.register(ItemCatalog.FUEL_ASSEMBLY_LOW,
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FUEL_ASSEMBLY_HIGH = ITEMS.register(ItemCatalog.FUEL_ASSEMBLY_HIGH,
            () -> new Item(new Item.Properties()));

    /** L'assemblage de combustible d'un niveau (null pour NONE). */
    public static Item fuelAssembly(FuelTier tier) {
        return switch (tier) {
            case NATURAL -> FUEL_ASSEMBLY_NATURAL.get();
            case LOW -> FUEL_ASSEMBLY_LOW.get();
            case HIGH -> FUEL_ASSEMBLY_HIGH.get();
            case NONE -> null;
        };
    }

    /** Le niveau d'un assemblage tenu en main, ou NONE si ce n'est pas du combustible. */
    public static FuelTier tierOf(net.minecraft.world.item.ItemStack stack) {
        for (FuelTier tier : FuelTier.values()) {
            Item item = fuelAssembly(tier);
            if (item != null && stack.is(item)) {
                return tier;
            }
        }
        return FuelTier.NONE;
    }

    /** Matières premières et lingots (voir {@link ItemCatalog#SIMPLE}) : aucun comportement propre. */
    private static final java.util.Map<String, RegistryObject<Item>> SIMPLE = new java.util.LinkedHashMap<>();

    static {
        for (String name : ItemCatalog.SIMPLE) {
            SIMPLE.put(name, ITEMS.register(name, () -> new Item(new Item.Properties())));
        }
    }

    public static Item simple(String name) {
        return SIMPLE.get(name).get();
    }

    private ModItems() {
    }

    public static List<RegistryObject<Item>> all() {
        List<RegistryObject<Item>> all = new java.util.ArrayList<>(List.of(ASSEMBLY_WRENCH, NETWORK_RELAY_BLANK,
                NETWORK_RELAY, FUEL_ASSEMBLY_NATURAL, FUEL_ASSEMBLY_LOW, FUEL_ASSEMBLY_HIGH));
        all.addAll(SIMPLE.values());
        return all;
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
