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
 * Pupitre de contrôle : un bureau bas et une rehausse à l'arrière. Le bloc est orienté vers le joueur
 * qui le pose, la rehausse se trouve donc derrière lui. Les modèles et la forme correspondent
 * (voir tools/generate_assets.py, console_model).
 */
public class ConsoleBlock extends HorizontalDirectionalBlock {

    private static final VoxelShape DESK = Block.box(0, 0, 0, 16, 8, 16);
    // Une rehausse par direction de façade : la rehausse est toujours à l'opposé de la façade.
    private static final VoxelShape NORTH = Shapes.or(DESK, Block.box(0, 8, 10, 16, 16, 16));
    private static final VoxelShape SOUTH = Shapes.or(DESK, Block.box(0, 8, 0, 16, 16, 6));
    private static final VoxelShape EAST = Shapes.or(DESK, Block.box(0, 8, 0, 6, 16, 16));
    private static final VoxelShape WEST = Shapes.or(DESK, Block.box(10, 8, 0, 16, 16, 16));

    public ConsoleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
