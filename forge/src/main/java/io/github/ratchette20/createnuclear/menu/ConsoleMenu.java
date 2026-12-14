package io.github.ratchette20.createnuclear.menu;

import io.github.ratchette20.createnuclear.block.ConsoleBlockEntity;
import io.github.ratchette20.createnuclear.core.network.Reading;
import io.github.ratchette20.createnuclear.core.network.Relay;
import io.github.ratchette20.createnuclear.item.RelayData;
import io.github.ratchette20.createnuclear.registry.ModMenus;
import io.github.ratchette20.createnuclear.world.ServerStructures;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;

/**
 * Menu du pupitre : les mesures de la structure liée sont synchronisées au client par des entiers 16 bits
 * (aucun paquet personnalisé). Indices : 0 signal (0 aucun relais, 1 perdu, 2 en direct), 1 type de structure,
 * 2 température °C, 3 pression bar ×10, 4 puissance MW ×10, 5 état, 6 fluide en dixièmes de bucket, 7 volume.
 */
public class ConsoleMenu extends AbstractContainerMenu {

    public static final int FIELDS = 8;
    public static final int NO_RELAY = 0, LOST = 1, LIVE = 2;

    private final ContainerData data;
    private final BlockPos pos;

    /** Côté client. */
    public ConsoleMenu(int id, net.minecraft.world.entity.player.Inventory inv, FriendlyByteBuf buf) {
        this(id, buf.readBlockPos(), new SimpleContainerData(FIELDS), null);
    }

    /** Côté serveur. */
    public ConsoleMenu(int id, BlockPos pos, ConsoleBlockEntity console) {
        this(id, pos, serverData(console), console);
    }

    private ConsoleMenu(int id, BlockPos pos, ContainerData data, ConsoleBlockEntity console) {
        super(ModMenus.CONSOLE.get(), id);
        this.pos = pos;
        this.data = data;
        addDataSlots(data);
    }

    public BlockPos pos() {
        return pos;
    }

    public int field(int i) {
        return data.get(i);
    }

    private static ContainerData serverData(ConsoleBlockEntity console) {
        return new ContainerData() {
            @Override
            public int get(int i) {
                return read(console, i);
            }

            @Override
            public void set(int i, int value) {
            }

            @Override
            public int getCount() {
                return FIELDS;
            }
        };
    }

    private static int clamp(double v) {
        return (int) Math.max(-32000, Math.min(32000, Math.round(v)));
    }

    private static int read(ConsoleBlockEntity console, int i) {
        ItemStack stack = console.relay();
        var binding = stack.isEmpty() ? java.util.Optional.<io.github.ratchette20.createnuclear.core.network.StructureBinding>empty()
                : RelayData.read(stack);
        if (binding.isEmpty()) {
            return i == 0 ? NO_RELAY : 0;
        }
        Reading reading = ServerStructures.get().read(Relay.blank().encode(binding.get()));
        if (!(reading instanceof Reading.Live live)) {
            return i == 0 ? LOST : 0;
        }
        var t = live.telemetry();
        return switch (i) {
            case 0 -> LIVE;
            case 1 -> t.kind().ordinal();
            case 2 -> clamp(t.temperatureC());
            case 3 -> clamp(t.pressureBar() * 10);
            case 4 -> clamp(t.powerMw() * 10);
            case 5 -> t.status().ordinal();
            case 6 -> clamp(t.fluidMb() / 100.0);
            case 7 -> t.interiorVolume();
            default -> 0;
        };
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
