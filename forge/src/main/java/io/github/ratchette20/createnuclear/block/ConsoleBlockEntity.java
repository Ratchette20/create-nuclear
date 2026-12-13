package io.github.ratchette20.createnuclear.block;

import io.github.ratchette20.createnuclear.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Mémoire d'un pupitre : le relais réseau qu'on y a placé. */
public class ConsoleBlockEntity extends BlockEntity {

    private ItemStack relay = ItemStack.EMPTY;

    public ConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONSOLE.get(), pos, state);
    }

    public ItemStack relay() {
        return relay;
    }

    public boolean hasRelay() {
        return !relay.isEmpty();
    }

    public void setRelay(ItemStack stack) {
        this.relay = stack;
        setChanged();
    }

    /** Retire et renvoie le relais (vide s'il n'y en avait pas). */
    public ItemStack takeRelay() {
        ItemStack out = relay;
        setRelay(ItemStack.EMPTY);
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!relay.isEmpty()) {
            tag.put("Relay", relay.save(new CompoundTag()));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        relay = tag.contains("Relay") ? ItemStack.of(tag.getCompound("Relay")) : ItemStack.EMPTY;
    }
}
