package io.github.ratchette20.createnuclear.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Paroi inclinée de tour aéroréfrigérante : la face extérieure recule de 2 px sur la hauteur du bloc.
 * En empilant ces blocs en cercle, chacun tourné vers l'extérieur, on dessine le fût incliné d'une vraie tour.
 * Compte comme une paroi en béton pour la détection de structure.
 */
public class TowerWallBlock extends HorizontalDirectionalBlock {

    private static final VoxelShape NORTH = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(0, 5, 1, 16, 11, 16),
            Block.box(0, 11, 2, 16, 16, 16));
    private static final VoxelShape SOUTH = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(0, 5, 0, 16, 11, 15),
            Block.box(0, 11, 0, 16, 16, 14));
    private static final VoxelShape EAST = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(0, 5, 0, 15, 11, 16),
            Block.box(0, 11, 0, 14, 16, 16));
    private static final VoxelShape WEST = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(1, 5, 0, 16, 11, 16),
            Block.box(2, 11, 0, 16, 16, 16));

    public TowerWallBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** La face extérieure regarde dans la direction opposée à celle du joueur : on la pose depuis l'intérieur. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> NORTH;
        };
    }
}
