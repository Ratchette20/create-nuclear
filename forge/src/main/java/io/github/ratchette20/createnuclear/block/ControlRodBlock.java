package io.github.ratchette20.createnuclear.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Grappe de contrôle. L'insertion va de 0 (retirée) à 4 (entièrement insérée) par quarts ; la jauge du
 * dessus la montre. Pour l'instant, un clic droit la fait avancer d'un cran, pour pouvoir tester ;
 * le pilotage depuis un pupitre ou par signal redstone viendra ensuite.
 */
public class ControlRodBlock extends Block {

    public static final int MAX_INSERTION = 4;
    public static final IntegerProperty INSERTION = IntegerProperty.create("insertion", 0, MAX_INSERTION);

    public ControlRodBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(INSERTION, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(INSERTION);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            int next = (state.getValue(INSERTION) + 1) % (MAX_INSERTION + 1);
            level.setBlock(pos, state.setValue(INSERTION, next), Block.UPDATE_ALL);
            player.displayClientMessage(Component.translatable("message.createnuclear.control_rod", next * 25), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
