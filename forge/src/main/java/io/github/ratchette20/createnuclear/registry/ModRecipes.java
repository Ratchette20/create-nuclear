package io.github.ratchette20.createnuclear.registry;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.item.RelayDuplicationRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Recettes spéciales (à code). */
public final class ModRecipes {

    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, CreateNuclear.MOD_ID);

    public static final RegistryObject<RecipeSerializer<RelayDuplicationRecipe>> RELAY_DUPLICATION =
            SERIALIZERS.register("relay_duplication", () -> new SimpleCraftingRecipeSerializer<>(RelayDuplicationRecipe::new));

    private ModRecipes() {
    }

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }
}
