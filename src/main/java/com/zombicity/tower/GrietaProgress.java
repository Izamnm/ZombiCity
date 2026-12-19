package com.zombicity.tower;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Progreso de cada jugador en la torre. Se guarda con el mundo. */
public class GrietaProgress extends SavedData {
    private static final String NAME = "zombicity_grieta";
    private final Map<UUID, Run> runs = new HashMap<>();

    public static GrietaProgress get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GrietaProgress::load, GrietaProgress::new, NAME);
    }

    public Run run(UUID player) {
        return runs.computeIfAbsent(player, id -> new Run());
    }

    private static GrietaProgress load(CompoundTag tag) {
        GrietaProgress p = new GrietaProgress();
        CompoundTag players = tag.getCompound("players");
        for (String key : players.getAllKeys()) {
            try {
                p.runs.put(UUID.fromString(key), Run.load(players.getCompound(key)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return p;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag players = new CompoundTag();
        runs.forEach((id, run) -> players.put(id.toString(), run.save()));
        tag.put("players", players);
        return tag;
    }

    /** Estado de un jugador. */
    public static final class Run {
        /** Piso mas alto que ha despejado alguna vez (no se pierde al morir). */
        public int maxCleared;
        /** Piso en el que esta en la subida actual (0 = isla, fuera de la torre). */
        public int floor;
        /** Ya aparecieron los zombis de este piso. */
        public boolean spawned;
        /** Ya los mato a todos: la escalera de este piso esta abierta para el. */
        public boolean cleared = true;
        /** Cuantos zombis salieron en este piso (para la barra). */
        public int waveSize;
        /** Los zombis de este piso. */
        public final java.util.List<UUID> wave = new java.util.ArrayList<>();

        public boolean canClimbFrom(int stairFloor) {
            return floor == stairFloor && cleared;
        }

        public int openStairFloor() {
            return cleared && floor >= 1 ? floor : -1;
        }

        void reset() {
            floor = 0;
            spawned = false;
            cleared = true;
            waveSize = 0;
            wave.clear();
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("maxCleared", maxCleared);
            t.putInt("floor", floor);
            t.putBoolean("spawned", spawned);
            t.putBoolean("cleared", cleared);
            t.putInt("waveSize", waveSize);
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            for (UUID id : wave) list.add(net.minecraft.nbt.NbtUtils.createUUID(id));
            t.put("wave", list);
            return t;
        }

        static Run load(CompoundTag t) {
            Run r = new Run();
            r.maxCleared = t.getInt("maxCleared");
            r.floor = t.getInt("floor");
            r.spawned = t.getBoolean("spawned");
            r.cleared = !t.contains("cleared") || t.getBoolean("cleared");
            r.waveSize = t.getInt("waveSize");
            for (net.minecraft.nbt.Tag id : t.getList("wave", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
                r.wave.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
            }
            return r;
        }
    }
}
