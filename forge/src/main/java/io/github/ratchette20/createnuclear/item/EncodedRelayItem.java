package io.github.ratchette20.createnuclear.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Relais réseau encodé sur une structure : à placer dans un pupitre pour en lire les données. */
public class EncodedRelayItem extends Item {

    public EncodedRelayItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        RelayData.read(stack).ifPresent(binding -> {
            tooltip.add(Component.translatable("tooltip.createnuclear.relay.bound",
                    Component.translatable("structure.createnuclear." + binding.kind().id())).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.createnuclear.relay.position", binding.dimension(),
                    binding.controller().x(), binding.controller().y(), binding.controller().z())
                    .withStyle(ChatFormatting.DARK_GRAY));
        });
    }
}
