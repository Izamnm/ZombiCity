package com.zombicity.world;

import com.zombicity.ZombiCity;
import com.zombicity.tower.GrietaProgress;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Entrar a La Grieta sin congelar el servidor: la primera vez hay que crear la isla y la torre de ese equipo, y si se
 * cruza sin mas el juego entero espera a que terminen. Aqui se piden en segundo plano y se cruza cuando ya estan.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class Arrivals {
    /** Mantiene cargada la llegada un rato (15 s) mientras se crea y se cruza. */
    private static final TicketType<Unit> TICKET = TicketType.create("zombicity_arrival", (a, b) -> 0, 300);
    /** Si en 30 s no estuvo lista (servidor ahogado), se cruza igual y que espere. */
    private static final int MAX_WAIT = 600;
    /** Si se aleja del portal mientras tanto, ya no quiere entrar. */
    private static final double MAX_DIST = 5.0D;

    private static final Map<UUID, Waiting> WAITING = new LinkedHashMap<>();
    private static final java.util.Set<ServerPlayer> LEAVING = new java.util.LinkedHashSet<>();

    private Arrivals() {}

    private static final class Waiting {
        private final Entity entity;
        private final Vec3 from;
        private int age;

        private Waiting(Entity entity) {
            this.entity = entity;
            this.from = entity.position();
        }
    }

    /** Empieza a cargar (o crear) la llegada de ese equipo, sin esperar (el resto de la torre se carga al cruzar, como siempre). */
    public static void prepare(ServerLevel grieta, GrietaProgress team) {
        ChunkPos center = spawnChunk(team);
        grieta.getChunkSource().addRegionTicket(TICKET, center, 1, Unit.INSTANCE);
        if (team.isActive()) grieta.getChunkSource().addRegionTicket(TICKET, floorChunk(team), 1, Unit.INSTANCE);
    }

    /** La llegada (la entrada, los atajos y, si el equipo va subiendo, su piso) ya se puede pisar sin esperar. */
    public static boolean isReady(ServerLevel grieta, GrietaProgress team) {
        ChunkPos c = spawnChunk(team);
        for (int x = c.x - 1; x <= c.x; x++)
            for (int z = c.z - 1; z <= c.z + 1; z++) if (grieta.getChunkSource().getChunkNow(x, z) == null) return false;
        if (!team.isActive()) return true;
        ChunkPos f = floorChunk(team);
        return grieta.getChunkSource().getChunkNow(f.x, f.z) != null;
    }

    private static ChunkPos spawnChunk(GrietaProgress team) {
        Vec3 s = team.spawn();
        return new ChunkPos(net.minecraft.core.BlockPos.containing(s));
    }

    private static ChunkPos floorChunk(GrietaProgress team) {
        return new ChunkPos(net.minecraft.core.BlockPos.containing(team.arrival(team.floor)));
    }

    /** Un jugador toco la salida: cruza al final de este tick (ver {@link #request}). */
    public static void requestExit(ServerPlayer player) {
        if (ModWorldGen.isGrieta(player.level())) LEAVING.add(player);
    }

    /** Alguien (o algo) toco el portal: entra al final de este tick si su torre esta lista; si no, en cuanto lo este. */
    public static void request(Entity entity) {
        if (!(entity.level() instanceof ServerLevel from) || ModWorldGen.isGrieta(from)) return;
        ServerLevel grieta = from.getServer().getLevel(ModWorldGen.LA_GRIETA);
        if (grieta == null) return;
        if (WAITING.containsKey(entity.getUUID())) return;
        GrietaProgress team = GrietaTravel.teamFor(from.getServer(), entity);
        prepare(grieta, team);
        // Nunca desde el bloque: el juego sigue mirando lo que tocabas y buscaria esas coordenadas en la otra dimension
        WAITING.put(entity.getUUID(), new Waiting(entity));
        if (entity instanceof ServerPlayer && !isReady(grieta, team)) from.playSound(null, entity.blockPosition(), SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 0.5F, 0.8F);
    }

    /**
     * El juego recuerda el bloque que pisabas y, al cambiar de dimension, lo busca con las mismas coordenadas en la
     * nueva: carga (o crea) un chunk lejano que no hace falta y congela todo mientras tanto.
     */
    public static void forgetGround(Entity entity) {
        entity.mainSupportingBlockPos = java.util.Optional.empty();
    }

    public static boolean isWaiting(Entity entity) {
        return WAITING.containsKey(entity.getUUID());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !(WAITING.isEmpty() && LEAVING.isEmpty())) tick(event.getServer());
    }

    public static void tick(MinecraftServer server) {
        List<ServerPlayer> leaving = List.copyOf(LEAVING);
        LEAVING.clear();
        for (ServerPlayer p : leaving) if (!p.isRemoved() && p.isAlive() && ModWorldGen.isGrieta(p.level())) GrietaTravel.exit(p);
        ServerLevel grieta = server.getLevel(ModWorldGen.LA_GRIETA);
        if (grieta == null) {
            WAITING.clear();
            return;
        }
        List<Entity> arrived = new java.util.ArrayList<>();
        for (Iterator<Waiting> it = WAITING.values().iterator(); it.hasNext(); ) {
            Waiting w = it.next();
            Entity e = w.entity;
            if (e.isRemoved() || !e.isAlive() || ModWorldGen.isGrieta(e.level()) || e.distanceToSqr(w.from) > MAX_DIST * MAX_DIST) {
                it.remove();
                continue;
            }
            // (el equipo se mira cada vez: puede aceptar una invitacion mientras espera)
            GrietaProgress team = GrietaTravel.teamFor(server, e);
            if (isReady(grieta, team) || ++w.age > MAX_WAIT) {
                it.remove();
                arrived.add(e);
                continue;
            }
            if (w.age % 20 == 0) prepare(grieta, team);
            if (w.age % 4 == 0 && e.level() instanceof ServerLevel from) {
                com.zombicity.fx.Particles.send(from, ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 0.8D, e.getZ(), 6, 0.4D, 0.6D, 0.4D, 0.03D);
            }
        }
        // (fuera del recorrido: cruzar puede avisar a otros sitios)
        for (Entity e : arrived) GrietaTravel.enter(e);
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        LEAVING.clear();
        WAITING.clear();
    }
}
