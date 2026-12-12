package io.github.ratchette20.createnuclear.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Grappe de contrôle, pilotée par signal Redstone et sûre par construction : sans signal elle est entièrement
 * insérée (le réacteur est étouffé) ; un signal de 15 la retire complètement. L'insertion va de 0 (retirée) à 4
 * (entièrement insérée) par quarts ; la jauge du dessus la montre. Un clic droit affiche l'insertion.
 */
public class ControlRodBlock extends Block {

    public static final int MAX_INSERTION = 4;
    public static final IntegerProperty INSERTION = IntegerProperty.create("insertion", 0, MAX_INSERTION);

    public ControlRodBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(INSERTION, MAX_INSERTION));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(INSERTION);
    }

    /** Insertion voulue pour une intensité de signal : 0 -> 4 (insérée), 15 -> 0 (retirée). */
    public static int insertionForSignal(int signal) {
        return MAX_INSERTION - Math.round(signal * (float) MAX_INSERTION / 15f);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(INSERTION,
                insertionForSignal(context.getLevel().getBestNeighborSignal(context.getClickedPos())));
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide) {
            int target = insertionForSignal(level.getBestNeighborSignal(pos));
            if (target != state.getValue(INSERTION)) {
                level.setBlock(pos, state.setValue(INSERTION, target), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.createnuclear.control_rod",
                    state.getValue(INSERTION) * 25), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
