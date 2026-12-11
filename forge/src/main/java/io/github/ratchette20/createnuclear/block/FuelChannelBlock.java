package io.github.ratchette20.createnuclear.block;

import io.github.ratchette20.createnuclear.core.fuel.FuelTier;
import io.github.ratchette20.createnuclear.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Emplacement de combustible : on y glisse un assemblage (clic droit), on le retire en s'accroupissant
 * les mains vides. Chargé ou non, c'est ce que la détection de structure lit pour la simulation.
 */
public class FuelChannelBlock extends Block {

    /** 0 = vide, 1 = naturel, 2 = enrichi, 3 = très enrichi (voir {@link FuelTier}). */
    public static final IntegerProperty TIER = IntegerProperty.create("tier", 0, 3);

    public FuelChannelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TIER, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIER);
    }

    public static FuelTier tierOf(BlockState state) {
        return FuelTier.fromIndex(state.getValue(TIER));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        FuelTier loaded = tierOf(state);
        FuelTier offered = ModItems.tierOf(held);

        if (!loaded.isLoaded() && offered.isLoaded()) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(TIER, offered.ordinal()), Block.UPDATE_ALL);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (loaded.isLoaded() && held.isEmpty() && player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(TIER, 0), Block.UPDATE_ALL);
                ItemStack back = new ItemStack(ModItems.fuelAssembly(loaded));
                if (!player.getInventory().add(back)) {
                    player.drop(back, false);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }
}
