package io.github.ratchette20.createnuclear.world;

import io.github.ratchette20.createnuclear.core.multiblock.Vec3i;
import io.github.ratchette20.createnuclear.core.network.StructureBinding;
import io.github.ratchette20.createnuclear.core.sim.ReactorSimulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Sauvegarde des structures assemblées : liaisons (dimension, contrôleur) et état de la cuve. Au démarrage, chaque
 * structure est réassemblée depuis le monde (le monde fait foi : une structure détruite hors ligne disparaît), puis
 * l'état dynamique est restauré. Non compilé contre Forge : à vérifier en jeu.
 */
public final class StructurePersistence {

    private static final String DATA_NAME = "createnuclear_structures";
    /** La simulation avance d'un pas de 1 s toutes les 20 ticks ; sauvegarde toutes les 30 s. */
    private static final int SIM_PERIOD_TICKS = 20;
    private static final int SAVE_PERIOD_TICKS = 600;

    private StructurePersistence() {
    }

    /** Données stockées dans le dossier du monde. */
    public static final class Data extends SavedData {

        record Entry(StructureBinding binding, ReactorSimulator.State state) {
        }

        private final List<Entry> entries = new ArrayList<>();

        static Data load(CompoundTag tag) {
            Data data = new Data();
            for (Tag t : tag.getList("Structures", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                var kind = io.github.ratchette20.createnuclear.core.structure.StructureKind.fromId(c.getString("Kind"));
                if (kind.isEmpty()) {
                    continue;   // structure inconnue (mod mis à jour) : ignorée
                }
                StructureBinding binding = new StructureBinding(c.getString("Dimension"),
                        new Vec3i(c.getInt("X"), c.getInt("Y"), c.getInt("Z")), kind.get());
                ReactorSimulator.State state = c.contains("Power")
                        ? new ReactorSimulator.State(c.getDouble("Power"), c.getDouble("Temperature"),
                        c.getDouble("Decay"), c.getDouble("Burnup"))
                        : null;
                data.entries.add(new Entry(binding, state));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag list = new ListTag();
            for (Entry e : entries) {
                CompoundTag c = new CompoundTag();
                c.putString("Dimension", e.binding().dimension());
                c.putInt("X", e.binding().controller().x());
                c.putInt("Y", e.binding().controller().y());
                c.putInt("Z", e.binding().controller().z());
                c.putString("Kind", e.binding().kind().id());
                if (e.state() != null) {
                    c.putDouble("Power", e.state().power());
                    c.putDouble("Temperature", e.state().temperatureC());
                    c.putDouble("Decay", e.state().decayPower());
                    c.putDouble("Burnup", e.state().burnup());
                }
                list.add(c);
            }
            tag.put("Structures", list);
            return tag;
        }

        void snapshot() {
            entries.clear();
            var manager = ServerStructures.get();
            for (StructureBinding b : manager.bindings()) {
                entries.add(new Entry(b, manager.reactorState(b.dimension(), b.controller()).orElse(null)));
            }
            setDirty();
        }
    }

    private static Data data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, DATA_NAME);
    }

    private static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        var manager = ServerStructures.get();
        for (Data.Entry e : data(server).entries) {
            ServerLevel level = level(server, e.binding().dimension());
            if (level == null) {
                continue;
            }
            Vec3i c = e.binding().controller();
            if (!level.isLoaded(new BlockPos(c.x(), c.y(), c.z()))) {
                level.getChunkAt(new BlockPos(c.x(), c.y(), c.z()));   // charge le chunk du contrôleur
            }
            manager.assemble(e.binding().dimension(), new McWorldView(level), c);
            if (e.state() != null) {
                manager.restoreReactorState(e.binding().dimension(), c, e.state());
            }
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        data(event.getServer()).snapshot();
    }

    /** Effets des incidents : fuite (vapeur brûlante, un coup toutes les 4 s) et fusion (explosion, structure détruite). */
    private static void applyIncidents(MinecraftServer server, int tick) {
        for (var incident : ServerStructures.runtime().drainIncidents()) {
            ServerLevel level = level(server, incident.dimension());
            if (level == null) {
                continue;
            }
            Vec3i c = incident.controller();
            BlockPos pos = new BlockPos(c.x(), c.y(), c.z());
            switch (incident.type()) {
                case LEAK -> {
                    if (tick % 80 == 0) {
                        level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                                c.x() + 0.5, c.y() + 1.0, c.z() + 0.5, 30, 0.6, 0.6, 0.6, 0.05);
                        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
                                net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.6F);
                        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                                new net.minecraft.world.phys.AABB(pos).inflate(3.0))) {
                            e.hurt(level.damageSources().generic(), 2.0F);   // vapeur brûlante
                        }
                    }
                }
                case MELTDOWN -> {
                    level.explode(null, c.x() + 0.5, c.y() + 0.5, c.z() + 0.5, 6.0F,
                            net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
                    for (var player : level.players()) {
                        if (player.blockPosition().closerThan(pos, 128)) {
                            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                                    "message.createnuclear.meltdown", c.x(), c.y(), c.z()));
                        }
                    }
                }
            }
        }
    }

    /** Panache de vapeur au sommet des tours aéroréfrigérantes qui évacuent de la chaleur. */
    private static void towerSteam(ServerLevel level, String dimension,
                                   io.github.ratchette20.createnuclear.core.network.StructureManager manager) {
        for (var st : manager.structures(dimension)) {
            var d = st.detection();
            if (d.kind() != io.github.ratchette20.createnuclear.core.structure.StructureKind.COOLING_TOWER) {
                continue;
            }
            var ctrl = st.binding().controller();
            var t = manager.telemetry(dimension, ctrl);
            if (t.isEmpty() || t.get().temperatureC() < 35.0) {
                continue;
            }
            // Plus la tour est chaude, plus le panache est dense (jusqu'à 14 bouffées par seconde).
            int puffs = (int) Math.max(2, Math.min(14, (t.get().temperatureC() - 30.0) / 4.0));
            double cx = (d.min().x() + d.max().x()) / 2.0 + 0.5, cz = (d.min().z() + d.max().z()) / 2.0 + 0.5;
            double radius = Math.max(1.0, Math.min(d.max().x() - d.min().x(), d.max().z() - d.min().z()) / 4.0);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                    cx, d.max().y() + 1.0, cz, puffs, radius, 0.3, radius, 0.01);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                    cx, d.max().y() + 1.5, cz, puffs, radius, 0.5, radius, 0.02);
        }
    }

    /** Fait vivre les structures assemblées. Les circuits (tuyaux) donnent le refroidissement ; la centrale ne tourne que si toutes ses structures sont chargées. */
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        if (tick % SIM_PERIOD_TICKS != 0) {
            return;
        }
        var manager = ServerStructures.get();
        // Chunks chargés uniquement : une structure dont le contrôleur est déchargé attend (et reste figée).
        for (String dimension : manager.dimensions()) {
            ServerLevel level = level(server, dimension);
            if (level == null) {
                continue;
            }
            var view = new McWorldView(level);
            boolean allLoaded = true;
            for (StructureBinding b : manager.bindings()) {
                Vec3i c = b.controller();
                if (!b.dimension().equals(dimension)) {
                    continue;
                }
                if (!level.isLoaded(new BlockPos(c.x(), c.y(), c.z()))) {
                    allLoaded = false;
                } else {
                    manager.revalidate(dimension, view, c);   // une structure cassée est retirée
                }
            }
            if (allLoaded) {
                ServerStructures.runtime().step(dimension, view, SIM_PERIOD_TICKS / 20.0);
                towerSteam(level, dimension, manager);
            }
        }
        applyIncidents(server, tick);
        if (tick % SAVE_PERIOD_TICKS == 0) {
            data(server).snapshot();
        }
    }
}
