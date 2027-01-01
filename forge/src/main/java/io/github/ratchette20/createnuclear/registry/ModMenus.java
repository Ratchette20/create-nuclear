package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.menu.ConsoleMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Menus (interfaces) du mod. */
public final class ModMenus {

    private static final DeferredRegister<MenuType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, CreateNuclear.MOD_ID);

    public static final RegistryObject<MenuType<ConsoleMenu>> CONSOLE = TYPES.register("console",
            () -> IForgeMenuType.create(ConsoleMenu::new));

    private ModMenus() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
