package io.github.ratchette20.createnuclear.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Relais réseau vierge : à encoder avec la clé d'assemblage sur une structure. */
public class BlankRelayItem extends Item {

    public BlankRelayItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.createnuclear.relay.blank").withStyle(ChatFormatting.GRAY));
    }
}
