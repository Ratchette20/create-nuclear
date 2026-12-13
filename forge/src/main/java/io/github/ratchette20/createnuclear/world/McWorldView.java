package io.github.ratchette20.createnuclear.world;

import io.github.ratchette20.createnuclear.CreateNuclear;
import io.github.ratchette20.createnuclear.block.ControlRodBlock;
import io.github.ratchette20.createnuclear.block.FuelChannelBlock;
import io.github.ratchette20.createnuclear.block.NuclearMachineBlock;
import io.github.ratchette20.createnuclear.core.multiblock.Cell;
import io.github.ratchette20.createnuclear.core.multiblock.InternalKind;
import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.multiblock.WorldView;
import io.github.ratchette20.createnuclear.core.structure.Materials;
import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import io.github.ratchette20.createnuclear.registry.BlockCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/** Lit un niveau Minecraft pour la détection de structures : chaque bloc devient une case du core. */
public final class McWorldView implements WorldView {

    public static final Materials MATERIALS = Materials.defaults();
    private static final String CONTROLLER_SUFFIX = "_controller";

    private final Level level;

    public McWorldView(Level level) {
        this.level = level;
    }

    @Override
    public Cell at(Vec3i pos) {
        return toCell(level.getBlockState(new BlockPos(pos.x(), pos.y(), pos.z())));
    }

    /** Vrai pour un bloc de coque du mod : c'est ce sur quoi la clé d'assemblage agit. */
    public static boolean isStructureBlock(BlockState state) {
        BlockCatalog.Entry entry = entry(state);
        return entry != null && entry.wallMaterial() != null;
    }

    private static BlockCatalog.Entry entry(BlockState state) {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (key == null || !CreateNuclear.MOD_ID.equals(key.getNamespace())) {
            return null;
        }
        return BlockCatalog.byName(key.getPath());
    }

    static Cell toCell(BlockState state) {
        // L'air et les fluides (eau dans une cuve) ne gênent pas l'intérieur d'une structure.
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) {
            return Cell.EMPTY;
        }
        BlockCatalog.Entry entry = entry(state);
        if (entry == null) {
            return Cell.OTHER;
        }
        String name = entry.name();
        if (entry.wallMaterial() != null) {
            var material = MATERIALS.get(entry.wallMaterial()).orElseThrow();
            if (name.endsWith(CONTROLLER_SUFFIX)) {
                String kindId = name.substring(0, name.length() - CONTROLLER_SUFFIX.length());
                return StructureKind.fromId(kindId).map(kind -> Cell.controller(kind, material)).orElse(Cell.OTHER);
            }
            if (name.equals("fluid_port")) {
                return Cell.port(material);
            }
            return Cell.wall(material);
        }
        return switch (name) {
            case "fuel_channel" -> Cell.internal(InternalKind.FUEL_CHANNEL, FuelChannelBlock.tierOf(state).enrichment());
            case "control_rod" -> Cell.internal(InternalKind.CONTROL_ROD,
                    state.getValue(ControlRodBlock.INSERTION) / (double) ControlRodBlock.MAX_INSERTION);
            case "graphite_moderator" -> Cell.internal(InternalKind.MODERATOR);
            case "neutron_reflector" -> Cell.internal(InternalKind.REFLECTOR);
            // Pompe en marche si alimentée (sinon simple tuyau) ; vanne fermée si alimentée (coupe le réseau).
            case "pump" -> state.getValue(NuclearMachineBlock.POWERED)
                    ? Cell.pump(MATERIALS.get("steel").orElseThrow()) : Cell.pipe(MATERIALS.get("steel").orElseThrow());
            case "valve" -> state.getValue(NuclearMachineBlock.POWERED)
                    ? Cell.OTHER : Cell.pipe(MATERIALS.get("steel").orElseThrow());
            default -> pipeCell(name);
        };
    }

    /** Tuyaux : pipe_<matériau> ; vent_pipe est un tuyau ouvert à l'air libre (acier, la pression n'y compte pas). */
    private static Cell pipeCell(String name) {
        if (name.equals("vent_pipe")) {
            return Cell.vent(MATERIALS.get("steel").orElseThrow());
        }
        if (name.startsWith("pipe_")) {
            return MATERIALS.get(name.substring("pipe_".length())).map(Cell::pipe).orElse(Cell.OTHER);
        }
        return Cell.OTHER;
    }
}
