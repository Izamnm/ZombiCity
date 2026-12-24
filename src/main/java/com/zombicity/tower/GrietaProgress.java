package com.zombicity.tower;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Progreso del EQUIPO en la torre (todos los jugadores del mundo suben juntos). Se guarda con el mundo.
 */
public class GrietaProgress extends SavedData {
    private static final String NAME = "zombicity_grieta";

    /** Piso mas alto que el equipo ha despejado alguna vez (no se pierde al morir). */
    public int maxCleared;
    /** Piso en el que esta el equipo en la subida actual (0 = todavia en la isla). */
    public int floor;
    /** Ya aparecieron los zombis de este piso. */
    public boolean spawned;
    /** Ya los mataron a todos: la escalera de este piso esta abierta. */
    public boolean cleared = true;
    /** Cuantos zombis salieron en este piso (para la barra). */
    public int waveSize;
    /** Los zombis de este piso. */
    public final List<UUID> wave = new ArrayList<>();
    /** Hay un jefe en este piso (la barra normal se esconde). */
    public boolean bossFight;
    /** Evento del piso actual (ver FloorEvent). */
    public int event;
    /** Nueva partida+: cuantas veces se ha vencido al jefe final. Todo es mas fuerte y suelta mas. */
    public int corruption;
    /** Objetivo del piso actual (ver FloorObjective). */
    public int objective;
    /** Ticks que le quedan al objetivo (aguantar, proteger). */
    public int objTimer;
    /** Ticks totales del objetivo (para la barra). */
    public int objTotal;
    /** Lo que falta del objetivo: elites vivas, runas por activar... */
    public int objLeft;
    /** El explorador que hay que proteger, o el minijefe. */
    @javax.annotation.Nullable
    public UUID objEntity;
    /** Runas del cruce de lava y cuanto lleva cada una (20 = activada). */
    public final List<net.minecraft.core.BlockPos> runes = new ArrayList<>();
    public int[] runeProgress = new int[0];
    /** Bloques que cambio el cruce de lava, para dejarlos como estaban. */
    public final ListTag savedBlocks = new ListTag();
    /** Jugadores que estan dentro de La Grieta en esta subida (aunque esten desconectados). */
    public final Set<UUID> members = new LinkedHashSet<>();

    public static GrietaProgress get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GrietaProgress::load, GrietaProgress::new, NAME);
    }

    public boolean canClimbFrom(int stairFloor) {
        return floor == stairFloor && cleared;
    }

    public int openStairFloor() {
        return cleared && floor >= 1 ? floor : -1;
    }

    public boolean isActive() {
        return floor > 0;
    }

    /** Nueva subida desde la isla. Lo desbloqueado (maxCleared) se queda. */
    void resetRun() {
        floor = 0;
        spawned = false;
        cleared = true;
        waveSize = 0;
        bossFight = false;
        event = 0;
        wave.clear();
        clearObjective();
        setDirty();
    }

    public void clearObjective() {
        objective = 0;
        objTimer = 0;
        objTotal = 0;
        objLeft = 0;
        objEntity = null;
        runes.clear();
        runeProgress = new int[0];
    }

    private static GrietaProgress load(CompoundTag t) {
        GrietaProgress p = new GrietaProgress();
        p.maxCleared = t.getInt("maxCleared");
        p.floor = t.getInt("floor");
        p.spawned = t.getBoolean("spawned");
        p.cleared = !t.contains("cleared") || t.getBoolean("cleared");
        p.waveSize = t.getInt("waveSize");
        p.bossFight = t.getBoolean("bossFight");
        p.event = t.getInt("event");
        p.corruption = t.getInt("corruption");
        p.objective = t.getInt("objective");
        p.objTimer = t.getInt("objTimer");
        p.objTotal = t.getInt("objTotal");
        p.objLeft = t.getInt("objLeft");
        if (t.hasUUID("objEntity")) p.objEntity = t.getUUID("objEntity");
        for (long l : t.getLongArray("runes")) p.runes.add(net.minecraft.core.BlockPos.of(l));
        p.runeProgress = t.getIntArray("runeProgress");
        if (p.runeProgress.length != p.runes.size()) p.runeProgress = new int[p.runes.size()];
        p.savedBlocks.addAll(t.getList("savedBlocks", Tag.TAG_COMPOUND));
        for (Tag id : t.getList("wave", Tag.TAG_INT_ARRAY)) p.wave.add(NbtUtils.loadUUID(id));
        for (Tag id : t.getList("members", Tag.TAG_INT_ARRAY)) p.members.add(NbtUtils.loadUUID(id));
        return p;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("maxCleared", maxCleared);
        t.putInt("floor", floor);
        t.putBoolean("spawned", spawned);
        t.putBoolean("cleared", cleared);
        t.putInt("waveSize", waveSize);
        t.putBoolean("bossFight", bossFight);
        t.putInt("event", event);
        t.putInt("corruption", corruption);
        t.putInt("objective", objective);
        t.putInt("objTimer", objTimer);
        t.putInt("objTotal", objTotal);
        t.putInt("objLeft", objLeft);
        if (objEntity != null) t.putUUID("objEntity", objEntity);
        t.putLongArray("runes", runes.stream().mapToLong(net.minecraft.core.BlockPos::asLong).toArray());
        t.putIntArray("runeProgress", runeProgress);
        t.put("savedBlocks", savedBlocks.copy());
        ListTag w = new ListTag();
        for (UUID id : wave) w.add(NbtUtils.createUUID(id));
        t.put("wave", w);
        ListTag m = new ListTag();
        for (UUID id : members) m.add(NbtUtils.createUUID(id));
        t.put("members", m);
        return t;
    }
}
