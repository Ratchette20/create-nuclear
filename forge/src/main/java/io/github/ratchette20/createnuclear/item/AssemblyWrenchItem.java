package io.github.ratchette20.createnuclear.item;

import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.network.AssemblyOutcome;
import io.github.ratchette20.createnuclear.registry.ModItems;
import io.github.ratchette20.createnuclear.world.McWorldView;
import io.github.ratchette20.createnuclear.world.ServerStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.Locale;

/**
 * Clé d'assemblage. Clic droit sur n'importe quel bloc d'une structure : elle est assemblée. Si le joueur a un
 * relais réseau vierge (en main secondaire, sinon dans l'inventaire), il est consommé et remplacé par un relais
 * encodé sur la structure. En cas d'échec, un message indique la raison et la position fautive.
 */
public class AssemblyWrenchItem extends Item {

    public AssemblyWrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!McWorldView.isStructureBlock(level.getBlockState(pos))) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        String dimension = level.dimension().location().toString();
        AssemblyOutcome outcome = ServerStructures.get()
                .assemble(dimension, new McWorldView(level), new Vec3i(pos.getX(), pos.getY(), pos.getZ()));

        if (outcome instanceof AssemblyOutcome.Failure failure) {
            Vec3i at = failure.pos();
            player.displayClientMessage(Component.translatable(
                    "message.createnuclear.assembly." + failure.problem().name().toLowerCase(Locale.ROOT),
                    at.x(), at.y(), at.z()), true);
            return InteractionResult.CONSUME;
        }

        AssemblyOutcome.Success success = (AssemblyOutcome.Success) outcome;
        player.displayClientMessage(Component.translatable("message.createnuclear.assembly.success",
                Component.translatable("structure.createnuclear." + success.binding().kind().id()),
                success.detection().interiorVolume()), false);

        ItemStack blank = findBlankRelay(player);
        if (blank.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.createnuclear.assembly.no_blank_relay"), true);
        } else {
            ItemStack encoded = new ItemStack(ModItems.NETWORK_RELAY.get());
            RelayData.write(encoded, success.binding());
            if (!player.getAbilities().instabuild) {
                blank.shrink(1);
            }
            if (!player.getInventory().add(encoded)) {
                player.drop(encoded, false);
            }
            player.displayClientMessage(Component.translatable("message.createnuclear.assembly.relay_encoded"), true);
        }
        return InteractionResult.CONSUME;
    }

    private static ItemStack findBlankRelay(Player player) {
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(ModItems.NETWORK_RELAY_BLANK.get())) {
            return offhand;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.NETWORK_RELAY_BLANK.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
}
