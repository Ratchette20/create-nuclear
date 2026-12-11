package io.github.ratchette20.createnuclear.item;

import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.network.StructureBinding;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Lecture et écriture de la liaison d'un relais encodé dans les données de l'objet. */
public final class RelayData {

    private static final String TAG = "Binding";

    private RelayData() {
    }

    public static void write(ItemStack stack, StructureBinding binding) {
        CompoundTag tag = stack.getOrCreateTagElement(TAG);
        tag.putString("Dimension", binding.dimension());
        tag.putInt("X", binding.controller().x());
        tag.putInt("Y", binding.controller().y());
        tag.putInt("Z", binding.controller().z());
        tag.putString("Kind", binding.kind().id());
    }

    public static Optional<StructureBinding> read(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(TAG);
        if (tag == null) {
            return Optional.empty();
        }
        return StructureKind.fromId(tag.getString("Kind")).map(kind -> new StructureBinding(
                tag.getString("Dimension"), new Vec3i(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")), kind));
    }
}
