package io.github.ratchette20.createnuclear.item;

import io.github.ratchette20.createnuclear.registry.ModItems;
import io.github.ratchette20.createnuclear.registry.ModRecipes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Duplication d'un relais : un relais encodé + un relais vierge donnent deux relais liés à la même structure.
 * Le relais encodé d'origine reste dans la grille (il n'est pas consommé).
 */
public class RelayDuplicationRecipe extends CustomRecipe {

    public RelayDuplicationRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        int encoded = 0;
        int blank = 0;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            if (s.is(ModItems.NETWORK_RELAY.get()) && RelayData.read(s).isPresent()) {
                encoded++;
            } else if (s.is(ModItems.NETWORK_RELAY_BLANK.get())) {
                blank++;
            } else {
                return false;
            }
        }
        return encoded == 1 && blank == 1;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (s.is(ModItems.NETWORK_RELAY.get())) {
                ItemStack copy = s.copy();
                copy.setCount(1);
                return copy;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        NonNullList<ItemStack> rest = NonNullList.withSize(grid.getContainerSize(), ItemStack.EMPTY);
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (s.is(ModItems.NETWORK_RELAY.get())) {
                ItemStack keep = s.copy();
                keep.setCount(1);
                rest.set(i, keep);   // l'original reste dans la grille
            }
        }
        return rest;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.RELAY_DUPLICATION.get();
    }
}
