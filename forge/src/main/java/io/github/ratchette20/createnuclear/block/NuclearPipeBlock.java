package io.github.ratchette20.createnuclear.block;

import io.github.ratchette20.createnuclear.CreateNuclear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Tuyau : un noyau et jusqu'à six bras vers les tuyaux et les ports de fluide voisins. Le matériau (donc la
 * limite de pression et de température) vient du nom du bloc (voir McWorldView). Les propriétés north/south/...
 * sont celles de {@link PipeBlock}.
 */
public class NuclearPipeBlock extends PipeBlock {

    public NuclearPipeBlock(Properties properties) {
        super(0.3125F, properties);   // 5/16 : demi-largeur du noyau
        BlockState state = stateDefinition.any();
        for (Direction d : Direction.values()) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(d), false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connections(context.getLevel(), context.getClickedPos());
    }

    private BlockState connections(BlockGetter level, BlockPos pos) {
        BlockState state = defaultBlockState();
        for (Direction d : Direction.values()) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(d), connectsTo(level.getBlockState(pos.relative(d))));
        }
        return state;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(direction), connectsTo(neighbor));
    }

    private static boolean connectsTo(BlockState neighbor) {
        if (neighbor.getBlock() instanceof NuclearPipeBlock) {
            return true;
        }
        var key = ForgeRegistries.BLOCKS.getKey(neighbor.getBlock());
        return key != null && CreateNuclear.MOD_ID.equals(key.getNamespace()) && key.getPath().equals("fluid_port");
    }
}
