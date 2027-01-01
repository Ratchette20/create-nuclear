package io.github.ratchette20.createnuclear.block;

import net.minecraft.core.BlockPos;
import io.github.ratchette20.createnuclear.core.network.Reading;
import io.github.ratchette20.createnuclear.core.network.Relay;
import io.github.ratchette20.createnuclear.item.RelayData;
import io.github.ratchette20.createnuclear.registry.ModItems;
import io.github.ratchette20.createnuclear.world.ServerStructures;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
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
public class ConsoleBlock extends HorizontalDirectionalBlock implements EntityBlock {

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

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConsoleBlockEntity(pos, state);
    }

    /**
     * Relais encodé en main : on le place. Accroupi, main vide : on le reprend. Main vide : on lit les mesures
     * de la structure liée (température, pression, puissance, état, fluide).
     */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ConsoleBlockEntity console)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (held.is(ModItems.NETWORK_RELAY.get())) {
            if (console.hasRelay()) {
                player.displayClientMessage(Component.translatable("message.createnuclear.console.has_relay"), true);
            } else {
                ItemStack one = held.copy();
                one.setCount(1);
                console.setRelay(one);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                player.displayClientMessage(Component.translatable("message.createnuclear.console.inserted"), true);
            }
            return InteractionResult.CONSUME;
        }
        if (!held.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!console.hasRelay()) {
            player.displayClientMessage(Component.translatable("message.createnuclear.console.no_relay"), true);
            return InteractionResult.CONSUME;
        }
        if (player.isShiftKeyDown()) {
            ItemStack back = console.takeRelay();
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
            player.displayClientMessage(Component.translatable("message.createnuclear.console.removed"), true);
            return InteractionResult.CONSUME;
        }
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            net.minecraftforge.network.NetworkHooks.openScreen(sp, new net.minecraft.world.MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return Component.translatable("gui.createnuclear.console.title");
                }

                @Override
                public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id,
                        net.minecraft.world.entity.player.Inventory inv, Player p) {
                    return new io.github.ratchette20.createnuclear.menu.ConsoleMenu(id, pos, console);
                }
            }, pos);
        }
        return InteractionResult.CONSUME;
    }

    @SuppressWarnings("unused")
    private static void readout(Player player, ItemStack relayStack) {
        var binding = RelayData.read(relayStack);
        if (binding.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.createnuclear.console.no_relay"), true);
            return;
        }
        Reading reading = ServerStructures.get().read(Relay.blank().encode(binding.get()));
        if (!(reading instanceof Reading.Live live)) {
            player.displayClientMessage(Component.translatable("message.createnuclear.console.signal_lost"), true);
            return;
        }
        var t = live.telemetry();
        player.sendSystemMessage(Component.translatable("message.createnuclear.console.header",
                Component.translatable("structure.createnuclear." + t.kind().id())));
        player.sendSystemMessage(Component.translatable("message.createnuclear.console.temperature", String.format("%.0f", t.temperatureC())));
        player.sendSystemMessage(Component.translatable("message.createnuclear.console.pressure", String.format("%.1f", t.pressureBar())));
        player.sendSystemMessage(Component.translatable("message.createnuclear.console.power", String.format("%.1f", t.powerMw())));
        player.sendSystemMessage(Component.translatable("message.createnuclear.console.status", t.status().name()));
        if (t.fluid() != null) {
            player.sendSystemMessage(Component.translatable("message.createnuclear.console.fluid", t.fluid(), t.fluidMb()));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ConsoleBlockEntity console
                && console.hasRelay()) {
            Block.popResource(level, pos, console.takeRelay());
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
