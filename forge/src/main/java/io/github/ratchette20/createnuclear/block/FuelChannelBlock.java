package io.github.ratchette20.createnuclear.block;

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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Emplacement de combustible : on y glisse un assemblage (clic droit), on le retire en s'accroupissant
 * les mains vides. Chargé ou non, c'est ce que la détection de structure lit pour la simulation.
 */
public class FuelChannelBlock extends Block {

    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");

    public FuelChannelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LOADED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LOADED);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean loaded = state.getValue(LOADED);

        if (!loaded && held.is(ModItems.FUEL_ASSEMBLY.get())) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(LOADED, true), Block.UPDATE_ALL);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (loaded && held.isEmpty() && player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(LOADED, false), Block.UPDATE_ALL);
                ItemStack back = new ItemStack(ModItems.FUEL_ASSEMBLY.get());
                if (!player.getInventory().add(back)) {
                    player.drop(back, false);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }
}
