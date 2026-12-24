package com.zombicity.tower;

import com.zombicity.ModConfigs;

import com.zombicity.ModEntities;
import com.zombicity.ModSounds;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.entity.ShopType;
import com.zombicity.network.ModNetwork;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Reglas de la subida (cada equipo en su torre, ver {@link GrietaTeams}):
 * - Al llegar a un piso nuevo aparecen sus zombis (nunca antes), multiplicados por el numero de jugadores.
 * - La escalera hacia arriba solo se abre cuando los matan a todos.
 * - Cuando alguien sube, los que se quedaron abajo aparecen arriba con el. No se puede bajar.
 * - Si alguien muere o sale, el equipo sigue. Si vuelve a entrar, aparece en el piso del equipo.
 * - Cuando no queda nadie del equipo dentro, se reinicia la subida; los pisos ya superados tienen 1-3 zombis por jugador.
 * - Por piso, como maximo un zombi por jugador sale potenciado con 1 a 3 efectos al azar.
 * - Cada 5 pisos, al despejarlo, aparece un explorador con una tienda.
 */
public final class TowerManager {
    public static final String TAG_WAVE = "zombicity_wave";
    public static final String TAG_FLOOR = "zombicity_floor";
    public static final String TAG_EMPOWERED = "zombicity_empowered";
    private static final UUID HEALTH_ID = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e01");
    private static final UUID DAMAGE_ID = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e02");
    private static final UUID ARMOR_ID = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e03");
    private static final UUID KNOCK_ID = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e04");
    private static final List<MobEffect> EFFECTS = List.of(
            MobEffects.DAMAGE_RESISTANCE, MobEffects.FIRE_RESISTANCE, MobEffects.REGENERATION,
            MobEffects.MOVEMENT_SPEED, MobEffects.DAMAGE_BOOST, MobEffects.JUMP, MobEffects.ABSORPTION);

    private TowerManager() {}

    /** Al cerrar el mundo se olvidan los golpes pendientes (si no, en un jugador pasarian al mundo siguiente). */
    public static void onServerStopped() {
        Strikes.clear();
    }

    private static void hideBar(GrietaProgress team) {
        if (team.bar == null) return;
        team.bar.removeAllPlayers();
        team.bar = null;
    }

    // ------------------------------------------------------------------ equipo

    public static boolean plays(ServerPlayer p) {
        return !p.isCreative() && !p.isSpectator();
    }

    /** Jugadores de ese equipo que estan conectados y vivos dentro de La Grieta. */
    public static List<ServerPlayer> activePlayers(ServerLevel grieta, GrietaProgress team) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : grieta.players()) {
            if (plays(p) && p.isAlive() && GrietaProgress.of(p) == team) list.add(p);
        }
        return list;
    }

    /** Un jugador entra a La Grieta: se une al equipo (si ya van subiendo, aparece en su piso). */
    public static void join(ServerPlayer player) {
        if (!plays(player)) return;
        GrietaProgress team = GrietaProgress.of(player);
        team.members.add(player.getUUID());
        team.setDirty();
        com.zombicity.combo.ComboTracker.join(player, team);
        RiftWarps.ensure(player.serverLevel(), team);
        if (team.isActive()) {
            Vec3 pos = team.arrival(team.floor);
            player.teleportTo(player.serverLevel(), pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
            player.displayClientMessage(Component.translatable("zombicity.tower.joined", team.floor).withStyle(ChatFormatting.GOLD), false);
        }
        sync(player);
    }

    /** Un jugador sale de La Grieta (muerte o puerta). Si no queda nadie, se reinicia la subida. */
    public static void leave(ServerPlayer player) {
        GrietaProgress team = GrietaProgress.of(player);
        if (team.bar != null) team.bar.removePlayer(player);
        ModNetwork.sendOpenStair(player, -1);
        forget(player.server, team, player.getUUID());
    }

    /** Ese jugador ya no esta en la subida de ese equipo (aunque este desconectado). */
    static void forget(MinecraftServer server, GrietaProgress team, UUID id) {
        if (!team.members.remove(id)) return;
        team.setDirty();
        if (team.members.isEmpty()) resetRun(server, team);
    }

    /** Cambio de equipo estando dentro de La Grieta: a la isla de su torre nueva (o al piso donde va su equipo). */
    static void toTeamTower(ServerPlayer player) {
        GrietaProgress team = GrietaProgress.of(player);
        // Si su torre todavia no existe (o no esta cargada) se prepara sin congelar el juego: tick lo vuelve a intentar
        if (!com.zombicity.world.Arrivals.isReady(player.serverLevel(), team)) {
            com.zombicity.world.Arrivals.prepare(player.serverLevel(), team);
            return;
        }
        Vec3 pos = team.spawn();
        player.stopRiding();
        com.zombicity.world.Arrivals.forgetGround(player);
        player.teleportTo(player.serverLevel(), pos.x, pos.y, pos.z, TowerLayout.SPAWN_YAW, 0.0F);
        player.serverLevel().playSound(null, BlockPos.containing(pos), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.8F);
        RiftWarps.ensure(player.serverLevel(), team);
        join(player);
        sync(player);
    }

    private static void resetRun(MinecraftServer server, GrietaProgress team) {
        removeWaveEntities(server, team);
        ServerLevel grieta = server.getLevel(ModWorldGen.LA_GRIETA);
        if (grieta != null) Objectives.restoreBlocks(grieta, team);
        team.resetRun();
        hideBar(team);
    }

    /**
     * Portal de atajo de la isla: el equipo empieza la subida en ese piso (ya despejado, con la escalera abierta).
     * Solo si ya vencieron a su jefe y no estan subiendo ya (en ese caso te manda con ellos).
     */
    public static void warp(ServerPlayer player, int floor) {
        ServerLevel level = player.serverLevel();
        GrietaProgress team = GrietaProgress.of(player);
        com.zombicity.entity.boss.BossKind boss = com.zombicity.entity.boss.BossKind.forFloor(floor);
        if (plays(player) && team.maxCleared < floor) {
            player.displayClientMessage(Component.translatable("zombicity.warp.locked", boss == null ? Component.literal("?")
                    : Component.translatable(boss.translationKey())).withStyle(ChatFormatting.RED), true);
            level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 0.6F, 1.2F);
            return;
        }
        if (plays(player) && team.isActive()) {
            // El equipo ya va subiendo: con ellos
            Vec3 pos = team.arrival(team.floor);
            player.teleportTo(level, pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
            player.displayClientMessage(Component.translatable("zombicity.tower.joined", team.floor).withStyle(ChatFormatting.GOLD), false);
            return;
        }
        if (plays(player)) {
            removeExplorers(level, team);
            team.floor = floor;
            team.cleared = true;
            team.spawned = true;
            team.wave.clear();
            team.waveSize = 0;
            team.bossFight = false;
            team.event = 0;
            team.setDirty();
        }
        Vec3 pos = team.arrival(floor);
        player.teleportTo(level, pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
        com.zombicity.fx.Particles.send(level, net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, pos.x, pos.y + 1, pos.z, 40, 0.4D, 0.8D, 0.4D, 0.05D);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.8F);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
        player.connection.send(new ClientboundSetTitleTextPacket(
                Component.translatable("zombicity.floor", floor, TowerLayout.FLOORS).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("zombicity.warp.arrived").withStyle(ChatFormatting.GRAY)));
        if (plays(player)) {
            syncAll(level, team);
            // Si en ese piso hay tienda, el explorador esta (cerrado: ya pasaste por aqui)
            if (TowerLayout.isShopFloor(floor)) spawnExplorer(level, team, floor, false, activePlayers(level, team));
        }
    }

    /** /lagrieta piso N: limpia el piso actual y deja al equipo listo para entrar al piso N al llegar. */
    public static void adminStartAt(ServerLevel level, GrietaProgress team, int floor) {
        removeWaveEntities(level.getServer(), team);
        removeExplorers(level, team);
        Objectives.restoreBlocks(level, team);
        team.clearObjective();
        team.floor = floor - 1;
        team.cleared = true;
        team.spawned = true;
        team.wave.clear();
        team.waveSize = 0;
        team.bossFight = false;
        team.event = 0;
        team.maxCleared = Math.max(team.maxCleared, floor - 1);
        team.setDirty();
    }

    public static void onLogin(ServerPlayer player) {
        GrietaTeams.get(player.server).onLogin(player);
        sync(player);
        // (mundos de antes de los atajos: si ya estabas dentro, se construyen al conectarte)
        if (com.zombicity.world.ModWorldGen.isGrieta(player.level())) RiftWarps.ensure(player.serverLevel(), GrietaProgress.of(player));
    }

    public static void onLogout(ServerPlayer player) {
        GrietaProgress team = GrietaProgress.of(player);
        if (team.bar != null) team.bar.removePlayer(player);
    }

    public static void sync(ServerPlayer player) {
        GrietaProgress team = GrietaProgress.of(player);
        ModNetwork.sendOpenStair(player, ModWorldGen.isGrieta(player.level()) ? team.openStairFloor() : -1);
    }

    private static void syncAll(ServerLevel grieta, GrietaProgress team) {
        for (ServerPlayer p : grieta.players()) if (GrietaProgress.of(p) == team) sync(p);
    }

    // ------------------------------------------------------------------ tick

    /** Se llama cada pocos ticks en La Grieta. */
    public static void tick(ServerLevel grieta) {
        // Cada torre con gente adentro, por separado
        java.util.Set<GrietaProgress> teams = new java.util.LinkedHashSet<>();
        for (ServerPlayer p : grieta.players()) teams.add(GrietaProgress.of(p));
        for (GrietaProgress team : teams) tick(grieta, team);
    }

    private static void tick(ServerLevel grieta, GrietaProgress team) {
        List<ServerPlayer> players = activePlayers(grieta, team);
        for (ServerPlayer p : players) {
            // En la torre de otro equipo (lo sacaron estando desconectado, llego volando...): a la suya
            if (!team.owns(p.getX())) {
                toTeamTower(p);
                continue;
            }
            if (!team.members.contains(p.getUUID())) join(p);
            CorruptionRules.tickPlayer(p, team);
        }
        // (los que esperan a que su torre este lista todavia no estan en ella)
        players.removeIf(p -> !team.owns(p.getX()));

        for (ServerPlayer p : players) {
            if (!TowerLayout.isInsideTower(p.getX(), p.getZ())) continue;
            int floor = TowerLayout.floorAt(p.getY());
            if (floor < 1 || floor > TowerLayout.FLOORS || floor == team.floor) continue;
            if (floor == team.floor + 1 && team.cleared) {
                enterFloor(grieta, team, floor, players);
            } else {
                // Se quedo abajo, se colo arriba o tomo un atajo: al piso del equipo
                Vec3 pos = team.arrival(Math.max(1, team.floor));
                p.teleportTo(grieta, pos.x, pos.y, pos.z, p.getYRot(), p.getXRot());
                if (floor > team.floor) {
                    p.displayClientMessage(Component.translatable("zombicity.tower.blocked").withStyle(ChatFormatting.DARK_RED), true);
                }
            }
        }

        if (team.spawned && !team.cleared) CorruptDecor.aura(grieta, team);
        if (team.spawned && !team.cleared && team.event == FloorEvent.DARKNESS.ordinal()) {
            for (ServerPlayer p : players) {
                com.zombicity.fx.Particles.darkness(p, 60, false);
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
            }
        }
        if (team.spawned && !team.cleared) {
            // Si el piso no esta cargado no se puede contar (por ejemplo, justo al volver a conectarse)
            if (!floorLoaded(grieta, team)) return;
            int alive = countAlive(grieta, team);
            if (Objectives.tick(grieta, team, players, alive)) floorCleared(grieta, team, players);
            else if (!team.bossFight) updateBar(grieta, team, alive);
            else hideBar(team);
        } else {
            hideBar(team);
            // (por si el servidor se cerro a medio cruce de lava)
            if (!team.savedBlocks.isEmpty()) Objectives.restoreBlocks(grieta, team);
        }
    }

    /**
     * Las criaturas se cargan un poco despues que los bloques: si se contara antes, el piso pareceria vacio y se
     * despejaria solo al volver a entrar al mundo.
     */
    static boolean floorLoaded(ServerLevel level, GrietaProgress team) {
        int cx = team.originX() >> 4, r = (TowerLayout.R >> 4) + 1;
        for (int x = -r; x < r; x++) {
            for (int z = -r; z < r; z++) {
                net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(cx + x, z);
                if (!level.areEntitiesLoaded(cp.toLong()) || !level.isPositionEntityTicking(cp.getWorldPosition())) return false;
            }
        }
        return true;
    }

    private static void enterFloor(ServerLevel level, GrietaProgress team, int floor, List<ServerPlayer> players) {
        removeExplorers(level, team);
        team.teamSize = Math.max(1, players.size());
        if (team.corruption > 0) CorruptDecor.corruptFloor(level, team, floor);
        team.floor = floor;
        team.cleared = false;
        team.spawned = true;
        team.wave.clear();
        boolean beaten = floor <= team.maxCleared;
        com.zombicity.entity.boss.BossKind boss = beaten ? null : com.zombicity.entity.boss.BossKind.forFloor(floor);
        team.bossFight = boss != null;
        team.clearObjective();
        // Pisos tranquilos: los de tienda, el anterior a un jefe y los siguientes a uno especial son "mata a todos" y ya
        boolean calm = team.calm > 0 || FloorObjective.isCalmFloor(floor);
        FloorObjective objective = beaten || boss != null ? FloorObjective.KILL_ALL : FloorObjective.roll(level.random, floor, calm);
        FloorEvent event = beaten || boss != null || objective != FloorObjective.KILL_ALL ? FloorEvent.NONE : FloorEvent.roll(level.random, floor, calm);
        if (objective != FloorObjective.KILL_ALL || event != FloorEvent.NONE) team.calm = ModConfigs.i(ModConfigs.CALM_FLOORS);
        else if (!beaten && team.calm > 0) team.calm--;
        team.event = event.ordinal();
        team.objective = objective.ordinal();
        team.share = beaten ? 1.0F / team.teamSize : (float) (baseWave(floor) / (double) Math.max(1, teamWave(floor, team.teamSize)));
        team.waveSize = boss != null ? spawnBoss(level, team, boss, floor, players) : Objectives.start(level, team, floor, players, objective);
        team.setDirty();
        // Combos: el par del piso es la vida de todo lo que aparecio
        float waveHp = 0;
        for (UUID id : team.wave) if (level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity l) waveHp += l.getMaxHealth();
        com.zombicity.combo.ComboTracker.startFloor(team.slot, players, waveHp);
        syncAll(level, team);

        for (ServerPlayer p : players) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(5, boss != null ? 60 : 30, 10));
            if (boss != null) {
                p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(boss.translationKey())
                        .withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(boss.color).withBold(true))));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("zombicity.boss.intro." + boss.id).withStyle(ChatFormatting.GRAY)));
            } else if (objective != FloorObjective.KILL_ALL) {
                p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(objective.key()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(objective.key() + ".desc", Objectives.describeArg(team, objective))
                        .withStyle(ChatFormatting.YELLOW)));
                level.playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.8F, 0.7F);
            } else if (event != FloorEvent.NONE) {
                p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(event.key()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(event.key() + ".desc").withStyle(ChatFormatting.GOLD)));
                level.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.6F, 1.2F);
            } else {
                p.connection.send(new ClientboundSetTitleTextPacket(
                        Component.translatable("zombicity.floor", floor, TowerLayout.FLOORS).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
                p.connection.send(new ClientboundSetSubtitleTextPacket(team.corruption > 0
                        ? Component.translatable("zombicity.ngplus.floor", team.corruption).withStyle(ChatFormatting.DARK_PURPLE)
                        : Component.translatable(beaten ? "zombicity.tower.revisit" : "zombicity.tower.clear_it").withStyle(ChatFormatting.GRAY)));
            }
        }
        if (floor == 1 && team.corruption > 0) CorruptionRules.announce(team, players);
        if (team.waveSize == 0 && objective.clearsWhenEmpty()) floorCleared(level, team, players);
        else if (!team.bossFight) updateBar(level, team, team.waveSize);
    }

    private static void floorCleared(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        int floor = team.floor;
        boolean firstTime = floor > team.maxCleared;
        Objectives.finish(level, team, players);
        team.cleared = true;
        if (firstTime) team.maxCleared = floor;
        boolean bossDown = team.bossFight;
        team.bossFight = false;
        if (team.event == FloorEvent.DARKNESS.ordinal()) {
            for (ServerPlayer p : players) {
                p.removeEffect(MobEffects.DARKNESS);
                p.removeEffect(MobEffects.BLINDNESS);
            }
        }
        team.event = 0;
        team.setDirty();
        com.zombicity.combo.ComboTracker.finishFloor(team.slot, players, floor);
        GrietaTeams.get(level.getServer()).credit(team, floor, bossDown, team.corruption, players);
        for (ServerPlayer p : players) {
            if (floor == 25 || floor == 50 || floor == 75) com.zombicity.ModAdvancements.award(p, "floor_" + floor);
        }
        if (bossDown) bossDefeated(level, team, floor, players);
        if (bossDown && floor < TowerLayout.FLOORS) {
            RiftWarps.ensure(level, team);
            Component warp = Component.translatable("zombicity.warp.unlocked", floor).withStyle(ChatFormatting.LIGHT_PURPLE);
            for (ServerPlayer p : players) p.displayClientMessage(warp, false);
        }
        hideBar(team);
        syncAll(level, team);

        Component msg = floor >= TowerLayout.FLOORS
                ? Component.translatable("zombicity.tower.conquered").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                : Component.translatable("zombicity.tower.cleared", floor).withStyle(ChatFormatting.GREEN);
        for (ServerPlayer p : players) {
            level.playSound(null, p.blockPosition(), ModSounds.FLOOR_CLEARED.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            p.displayClientMessage(msg, false);
        }
        if (TowerLayout.isShopFloor(floor)) spawnExplorer(level, team, floor, firstTime, players);
    }

    // ------------------------------------------------------------------ zombis

    /** Vida extra de los zombis por piso (de fabrica +4.5%: x5.5 en el piso 100). */
    public static double hpPerFloor() {
        return ModConfigs.d(ModConfigs.HP_PER_FLOOR);
    }

    /** Zombis de un piso nuevo para UN jugador. */
    public static int baseWave(int floor) {
        return Math.min(ModConfigs.i(ModConfigs.WAVE_BASE) + floor, ModConfigs.i(ModConfigs.WAVE_MAX_PER_PLAYER));
    }

    /**
     * Zombis de un piso nuevo para todo el equipo: cada jugador de mas suma un 70% (no el 100%) y hay un tope
     * (48 de fabrica) para que con 4 jugadores no sean 96 zombis. Lo que no cabe se vuelve vida (ver {@link #teamHealth}).
     */
    public static int teamWave(int floor, int players) {
        double raw = baseWave(floor) * (1.0D + ModConfigs.d(ModConfigs.WAVE_EXTRA_PLAYER) * Math.max(0, players - 1));
        return (int) Math.min(Math.round(raw), ModConfigs.i(ModConfigs.WAVE_CAP));
    }

    /** Multiplicador de vida de cada zombi segun el equipo (+10% por jugador de mas, y lo que no cupo por el tope). */
    public static double teamHealth(int floor, int players) {
        if (players <= 1) return 1.0D;
        double raw = baseWave(floor) * (1.0D + ModConfigs.d(ModConfigs.WAVE_EXTRA_PLAYER) * (players - 1));
        double capped = Math.max(1.0D, raw / Math.max(1, teamWave(floor, players)));
        return (1.0D + ModConfigs.d(ModConfigs.HP_EXTRA_PLAYER) * (players - 1)) * capped;
    }

    /** Vida por nivel de corrupcion: 1 + 0.5 c + 0.25 (c-1)^2 (x1.5, x2.25, x3.5, x5.25...). */
    public static double corruptionHealth(int corruption) {
        if (corruption <= 0) return 1.0D;
        int extra = corruption - 1;
        return 1.0D + ModConfigs.d(ModConfigs.CORRUPTION_HP) * corruption + ModConfigs.d(ModConfigs.CORRUPTION_HP_GROWTH) * extra * extra;
    }

    private static List<EntityType<? extends Zombie>> poolFor(int floor) {
        List<EntityType<? extends Zombie>> pool = new ArrayList<>(List.of(
                EntityType.ZOMBIE, EntityType.ZOMBIE, EntityType.HUSK, EntityType.ZOMBIE_VILLAGER));
        if (floor >= 6) { pool.add(ModEntities.SNOWY_ZOMBIE.get()); pool.add(ModEntities.SNOWY_ZOMBIE.get()); }
        if (floor >= 7) { pool.add(ModEntities.RUNNER_ZOMBIE.get()); pool.add(ModEntities.RUNNER_ZOMBIE.get()); }
        if (floor >= 10) { pool.add(ModEntities.HAMMER_ZOMBIE.get()); pool.add(ModEntities.HAMMER_ZOMBIE.get()); }
        if (floor >= 12) pool.add(ModEntities.BRUTE_ZOMBIE.get());
        if (floor >= 15) pool.add(ModEntities.NECROMANCER_ZOMBIE.get());
        if (floor >= 18) pool.add(ModEntities.MUMMY_ZOMBIE.get());
        if (floor >= 9) pool.add(ModEntities.THIEF_ZOMBIE.get());
        if (floor >= 14) pool.add(ModEntities.EXPLOSIVE_ZOMBIE.get());
        if (floor >= 20) pool.add(ModEntities.SHIELD_ZOMBIE.get());
        // Arriba de la mitad ya casi no quedan zombis comunes: mas brutos y nigromantes
        if (floor >= 50) { pool.add(ModEntities.BRUTE_ZOMBIE.get()); pool.add(ModEntities.HAMMER_ZOMBIE.get()); }
        if (floor >= 60) pool.add(ModEntities.MUMMY_ZOMBIE.get());
        if (floor >= 75) { pool.add(ModEntities.NECROMANCER_ZOMBIE.get()); pool.add(ModEntities.BRUTE_ZOMBIE.get()); }
        return pool;
    }

    /** Probabilidad de que salga un zombi potenciado (por jugador): sube con la altura. */
    public static float empowerChance(int floor) {
        return (float) Math.min(1.0D, ModConfigs.d(ModConfigs.EMPOWER_BASE) + floor * ModConfigs.d(ModConfigs.EMPOWER_PER_FLOOR));
    }

    /** Cuantos potenciados puede haber por jugador: 1, 2 desde el piso 40 y 3 desde el 80. */
    public static int maxEmpoweredPerPlayer(int floor) {
        return 1 + floor / 40;
    }

    /** La vida de los zombis tambien depende de la dificultad del mundo. */
    public static double difficultyHealth(net.minecraft.world.Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL, EASY -> 0.8D;
            case NORMAL -> 1.0D;
            case HARD -> 1.3D;
        };
    }

    static int spawnWave(ServerLevel level, GrietaProgress team, int floor, List<ServerPlayer> players) {
        return spawnWave(level, team, floor, players, 1.0D);
    }

    /** {@code countMult}: parte de los zombis normales (los pisos con objetivo traen menos). */
    static int spawnWave(ServerLevel level, GrietaProgress team, int floor, List<ServerPlayer> players, double countMult) {
        RandomSource random = level.random;
        int teamSize = Math.max(1, players.size());
        boolean beaten = floor <= team.maxCleared;
        int count = 0;
        if (beaten) for (int i = 0; i < teamSize; i++) count += 1 + random.nextInt(3);
        else count = teamWave(floor, teamSize);
        FloorEvent event = FloorEvent.byId(team.event);
        count = Math.max(beaten ? 1 : (countMult < 1.0D ? 1 : 3), (int) Math.round(count * event.countMultiplier * countMult));

        List<Zombie> spawned = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Zombie zombie = spawnZombie(level, team, floor, players, null);
            if (zombie != null) spawned.add(zombie);
        }

        // Potenciados: 1 por jugador (2 desde el piso 40, 3 desde el 80), elegidos al azar entre todos los tipos
        int empowered = 0;
        for (int i = 0; i < (event == FloorEvent.HORDE ? 0 : teamSize); i++) {
            for (int k = 0; k < maxEmpoweredPerPlayer(floor); k++) if (random.nextFloat() < empowerChance(floor) / (k + 1)) empowered++;
        }
        // Grieta Corrupta (nivel 4+): el doble de potenciados
        if (CorruptionRules.has(team, CorruptionRules.Rule.DOUBLE_EMPOWERED)) empowered *= 2;
        Collections.shuffle(spawned, new java.util.Random(random.nextLong()));
        for (int i = 0; i < Math.min(empowered, spawned.size()); i++) empower(spawned.get(i), random);
        if (empowered > 0) {
            for (ServerPlayer p : players) {
                p.displayClientMessage(Component.translatable("zombicity.tower.empowered").withStyle(ChatFormatting.DARK_PURPLE), false);
            }
        }

        for (ServerPlayer p : players) {
            level.playSound(null, p.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 0.8F, 0.5F);
        }
        return spawned.size();
    }

    /**
     * Un zombi del piso en un lugar libre lejos de los jugadores. {@code type}: null = al azar segun el piso.
     * Ya queda en la oleada del piso.
     */
    @Nullable
    static Zombie spawnZombie(ServerLevel level, GrietaProgress team, int floor, List<ServerPlayer> players, @Nullable EntityType<? extends Zombie> type) {
        RandomSource random = level.random;
        FloorEvent event = FloorEvent.byId(team.event);
        BlockPos pos = findSpawn(level, players, team.originX(), TowerLayout.floorBaseY(floor) + 1, random);
        if (pos == null) return null;
        if (type == null) {
            List<EntityType<? extends Zombie>> pool = poolFor(floor);
            type = pool.get(random.nextInt(pool.size()));
        }
        Zombie zombie = type.create(level);
        if (zombie == null) return null;
        zombie.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
        zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
        if (zombie.isBaby()) zombie.setBaby(false);
        if (zombie.getVehicle() != null) {
            Entity vehicle = zombie.getVehicle();
            zombie.stopRiding();
            vehicle.discard();
        }
        prepare(zombie, floor);
        if (event == FloorEvent.BLOOD_MOON) {
            zombie.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, MobEffectInstance.INFINITE_DURATION, 0, false, true));
            zombie.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, MobEffectInstance.INFINITE_DURATION, 0, false, true));
        }
        if (event == FloorEvent.TREASURE) {
            zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_HELMET));
            zombie.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0.0F);
        }
        if (!players.isEmpty()) zombie.setTarget(players.get(random.nextInt(players.size())));
        level.addFreshEntity(zombie);
        team.wave.add(zombie.getUUID());
        com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 12, 0.3D, 0.5D, 0.3D, 0.02D);
        return zombie;
    }

    // ------------------------------------------------------------------ jefes

    private static int spawnBoss(ServerLevel level, GrietaProgress team, com.zombicity.entity.boss.BossKind kind, int floor, List<ServerPlayer> players) {
        EntityType<? extends com.zombicity.entity.boss.GrietaBoss> type = switch (kind) {
            case PHARAOH -> ModEntities.PHARAOH_BOSS.get();
            case ARCHNECRO -> ModEntities.ARCHNECRO_BOSS.get();
            case COLOSSUS -> ModEntities.COLOSSUS_BOSS.get();
            case SHADE -> ModEntities.SHADE_BOSS.get();
        };
        com.zombicity.entity.boss.GrietaBoss boss = type.create(level);
        if (boss == null) return 0;
        double y = TowerLayout.floorBaseY(floor) + 1;
        boss.moveTo(team.originX() + 0.5D, y, -6.5D, 0.0F, 0.0F);
        boss.setupForTeam(floor, Math.max(1, players.size()), team.corruption);
        level.addFreshEntity(boss);
        team.wave.add(boss.getUUID());
        com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION_EMITTER, boss.getX(), y + 1, boss.getZ(), 1, 0, 0, 0, 0);
        com.zombicity.fx.Particles.send(level, ParticleTypes.SOUL, boss.getX(), y + 1, boss.getZ(), 80, 1.5D, 2.0D, 1.5D, 0.05D);
        net.minecraft.world.entity.LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(boss.getX(), y, boss.getZ());
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        boss.laugh(true);
        if (!players.isEmpty()) boss.setTarget(players.get(0));
        return 1;
    }

    private static void bossDefeated(ServerLevel level, GrietaProgress team, int floor, List<ServerPlayer> players) {
        com.zombicity.entity.boss.BossKind kind = com.zombicity.entity.boss.BossKind.forFloor(floor);
        if (kind == null) return;
        for (ServerPlayer p : players) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(kind == com.zombicity.entity.boss.BossKind.SHADE
                    ? "zombicity.boss.victory" : "zombicity.boss.defeated").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(kind.translationKey()).withStyle(ChatFormatting.GRAY)));
            level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
            com.zombicity.ModAdvancements.award(p, "boss_" + kind.id.replace("_boss", ""));
        }
        if (kind != com.zombicity.entity.boss.BossKind.SHADE) return;
        // ¡Victoria! Fuegos artificiales y la Grieta se corrompe: Nueva partida+
        for (ServerPlayer p : players) {
            for (int i = 0; i < 4; i++) {
                net.minecraft.world.item.ItemStack rocket = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET);
                net.minecraft.nbt.CompoundTag fw = rocket.getOrCreateTagElement("Fireworks");
                net.minecraft.nbt.ListTag explosions = new net.minecraft.nbt.ListTag();
                net.minecraft.nbt.CompoundTag ex = new net.minecraft.nbt.CompoundTag();
                ex.putByte("Type", (byte) (i % 2 == 0 ? 1 : 4));
                ex.putIntArray("Colors", new int[]{0xE01020, 0xFFC21F, 0x9B4DFF});
                ex.putBoolean("Flicker", true);
                explosions.add(ex);
                fw.put("Explosions", explosions);
                fw.putByte("Flight", (byte) 1);
                double a = i * Math.PI / 2;
                level.addFreshEntity(new net.minecraft.world.entity.projectile.FireworkRocketEntity(level,
                        p.getX() + Math.cos(a) * 3, p.getY() + 1, p.getZ() + Math.sin(a) * 3, rocket));
            }
            com.zombicity.ModAdvancements.award(p, "victory");
        }
        // Completo la Grieta Corrupta: las mejoras se pueden subir al doble (cuando las tenga todas al maximo)
        if (team.corruption >= 1) {
            for (ServerPlayer p : players) {
                if (com.zombicity.stats.PlayerStats.ascended(p)) continue;
                com.zombicity.stats.PlayerStats.setAscended(p, true);
                p.displayClientMessage(Component.translatable(com.zombicity.stats.PlayerStats.allBaseMaxed(p)
                        ? "zombicity.stat.ascended" : "zombicity.stat.ascended_pending").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
            }
        }
        team.corruption++;
        team.maxCleared = 0;
        team.setDirty();
        CorruptDecor.corruptFloor(level, team, floor);
        syncAll(level, team);
        RiftWarps.ensure(level, team); // los atajos se apagan: la Grieta Corrupta se sube desde abajo
        Component ng = Component.translatable("zombicity.ngplus.start", team.corruption).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
        for (ServerPlayer p : players) {
            p.displayClientMessage(ng, false);
            if (team.corruption >= 1) com.zombicity.ModAdvancements.award(p, "ngplus");
        }
    }

    /** Evento del piso actual (solo cuenta para los zombis de ese piso). */
    public static FloorEvent eventFor(Entity zombie) {
        if (zombie.level().getServer() == null) return FloorEvent.NONE;
        GrietaProgress team = GrietaProgress.at(zombie);
        if (zombie.getPersistentData().getInt(TAG_FLOOR) != team.floor) return FloorEvent.NONE;
        return FloorEvent.byId(team.event);
    }

    /** De 1 a 3 efectos distintos al azar, para siempre. */
    public static void empower(Zombie zombie, RandomSource random) {
        List<MobEffect> effects = new ArrayList<>(EFFECTS);
        Collections.shuffle(effects, new java.util.Random(random.nextLong()));
        int n = 1 + random.nextInt(3);
        // Marcar antes: los no-muertos rechazan la Regeneracion salvo si estan potenciados (ver TowerEvents)
        zombie.getPersistentData().putBoolean(TAG_EMPOWERED, true);
        // Brillan (contorno morado) para que se vean entre los demas
        zombie.setGlowingTag(true);
        if (zombie.level() instanceof ServerLevel server) {
            server.getScoreboard().addPlayerToTeam(zombie.getStringUUID(), empoweredTeam(server));
        }
        for (int i = 0; i < n; i++) {
            zombie.addEffect(new MobEffectInstance(effects.get(i), MobEffectInstance.INFINITE_DURATION, 0, false, true));
        }
    }

    public static final String EMPOWERED_TEAM = "zombicity_empowered";

    /** Equipo del marcador solo para dar color morado al brillo de los potenciados. */
    static net.minecraft.world.scores.PlayerTeam empoweredTeam(ServerLevel level) {
        net.minecraft.world.scores.Scoreboard board = level.getScoreboard();
        net.minecraft.world.scores.PlayerTeam team = board.getPlayerTeam(EMPOWERED_TEAM);
        if (team == null) {
            team = board.addPlayerTeam(EMPOWERED_TEAM);
            team.setColor(ChatFormatting.LIGHT_PURPLE);
            team.setSeeFriendlyInvisibles(false);
        }
        return team;
    }

    /** Saca al zombi del equipo (al morir o al borrarse), para no llenar el marcador. */
    public static void leaveEmpoweredTeam(Entity entity) {
        if (!entity.getPersistentData().getBoolean(TAG_EMPOWERED) || !(entity.level() instanceof ServerLevel level)) return;
        net.minecraft.world.scores.Scoreboard board = level.getScoreboard();
        net.minecraft.world.scores.PlayerTeam team = board.getPlayersTeam(entity.getStringUUID());
        if (team != null && (team.getName().equals(EMPOWERED_TEAM) || team.getName().equals(Objectives.ELITE_TEAM))) {
            board.removePlayerFromTeam(entity.getStringUUID(), team);
        }
    }

    public static void prepare(Zombie zombie, int floor) {
        zombie.getPersistentData().putBoolean(TAG_WAVE, true);
        zombie.getPersistentData().putInt(TAG_FLOOR, floor);
        zombie.setPersistenceRequired();
        zombie.setCanPickUpLoot(false);
        AttributeInstance reinforce = zombie.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (reinforce != null) reinforce.setBaseValue(0.0D);
        AttributeInstance follow = zombie.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) follow.setBaseValue(48.0D);
        // Mas arriba, mas fuertes
        // Vida: +4.5% por piso, y segun la dificultad (x0.8 facil, x1.3 dificil)
        AttributeInstance health = zombie.getAttribute(Attributes.MAX_HEALTH);
        double diff = difficultyHealth(zombie.level().getDifficulty());
        GrietaProgress owner = GrietaProgress.at(zombie);
        int corruption = owner.corruption;
        double team = ModWorldGen.isGrieta(zombie.level()) ? teamHealth(floor, owner.teamSize) : 1.0D;
        double hpBonus = (1.0D + (floor - 1) * hpPerFloor()) * diff * team
                * corruptionHealth(corruption) - 1.0D;
        if (health != null && Math.abs(hpBonus) > 1.0E-4) {
            health.addPermanentModifier(new AttributeModifier(HEALTH_ID, "Grieta floor health", hpBonus, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        // Dano: +3% por piso (y la corrupcion, que tambien cuenta en el piso 1)
        double dmgBonus = (floor - 1) * ModConfigs.d(ModConfigs.DAMAGE_PER_FLOOR) + corruption * ModConfigs.d(ModConfigs.CORRUPTION_DAMAGE);
        AttributeInstance damage = zombie.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && dmgBonus > 0) {
            damage.addPermanentModifier(new AttributeModifier(DAMAGE_ID, "Grieta floor damage", dmgBonus, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        // Armadura (+1 cada 8 pisos) y aguante a los empujones (hasta 40%)
        AttributeInstance armor = zombie.getAttribute(Attributes.ARMOR);
        if (armor != null && floor >= 8) {
            armor.addPermanentModifier(new AttributeModifier(ARMOR_ID, "Grieta floor armor", floor / 8, AttributeModifier.Operation.ADDITION));
        }
        AttributeInstance knock = zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knock != null && floor > 1) {
            knock.addPermanentModifier(new AttributeModifier(KNOCK_ID, "Grieta floor knockback", Math.min(0.4D, floor * 0.004D), AttributeModifier.Operation.ADDITION));
        }
        CorruptionRules.applySpeed(zombie, corruption);
        zombie.setHealth(zombie.getMaxHealth());
    }

    /**
     * Un zombi invocado por un nigromante de la subida tambien es del piso: se refuerza como los demas
     * y hay que matarlo para despejar (la barra crece).
     */
    public static void addSummonToWave(ServerLevel level, Zombie summoner, Zombie summon) {
        if (!isWaveEntity(summoner)) return;
        int floor = summoner.getPersistentData().getInt(TAG_FLOOR);
        prepare(summon, floor);
        GrietaProgress team = GrietaProgress.at(summoner);
        if (team.spawned && !team.cleared && team.floor == floor) {
            team.wave.add(summon.getUUID());
            team.waveSize++;
            com.zombicity.combo.ComboTracker.addToPar(team.slot, summon.getMaxHealth());
            team.setDirty();
        }
    }

    @Nullable
    static BlockPos findSpawn(ServerLevel level, List<ServerPlayer> players, int originX, int y, RandomSource random) {
        for (int attempt = 0; attempt < 40; attempt++) {
            int x = random.nextInt(33) - 16, z = random.nextInt(33) - 16;
            if (x * x + z * z > 16 * 16) continue;
            x += originX;
            BlockPos pos = new BlockPos(x, y, z);
            boolean tooClose = false;
            for (ServerPlayer p : players) {
                if (p.distanceToSqr(x + 0.5D, y, z + 0.5D) < 36.0D) { tooClose = true; break; }
            }
            if (tooClose) continue;
            if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) continue;
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            return pos;
        }
        return null;
    }

    public static boolean isWaveEntity(Entity entity) {
        return entity.getPersistentData().getBoolean(TAG_WAVE);
    }

    static int countAlive(ServerLevel level, GrietaProgress team) {
        int alive = 0;
        for (UUID id : team.wave) {
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) alive++;
        }
        return alive;
    }

    /** Quita los zombis y exploradores de la subida. */
    private static void removeWaveEntities(MinecraftServer server, GrietaProgress team) {
        ServerLevel level = server.getLevel(ModWorldGen.LA_GRIETA);
        if (level == null) return;
        List<Entity> toRemove = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (team.owns(e.getX()) && (isWaveEntity(e) || e instanceof com.zombicity.entity.SealKeeper)) toRemove.add(e);
        }
        toRemove.forEach(e -> {
            leaveEmpoweredTeam(e);
            e.discard();
        });
    }

    /**
     * Restos de una subida que ya termino, guardados en una parte de la torre que no estaba cargada cuando se limpio:
     * al cargarse se borran (si no, un zombi viejo se quedaba en un piso que ya nadie cuenta).
     */
    public static boolean isLeftover(Entity e) {
        boolean keeper = e instanceof com.zombicity.entity.SealKeeper;
        if (!keeper && !isWaveEntity(e)) return false;
        GrietaProgress team = GrietaProgress.at(e);
        if (!team.owns(e.getX())) return false;
        if (keeper) return team.cleared || !e.getUUID().equals(team.objEntity);
        if (e.getPersistentData().getInt(TAG_FLOOR) != team.floor) return true;
        return !(e instanceof ExplorerEntity) && team.cleared;
    }

    private static void removeExplorers(ServerLevel level, GrietaProgress team) {
        List<Entity> toRemove = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (team.owns(e.getX()) && ((e instanceof ExplorerEntity && isWaveEntity(e)) || e instanceof com.zombicity.entity.SealKeeper)) toRemove.add(e);
        }
        toRemove.forEach(Entity::discard);
    }

    // ------------------------------------------------------------------ tienda

    private static void spawnExplorer(ServerLevel level, GrietaProgress team, int floor, boolean open, List<ServerPlayer> players) {
        ExplorerEntity explorer = ModEntities.EXPLORER.get().create(level);
        if (explorer == null) return;
        Vec3 pos = team.shopkeeper(floor);
        explorer.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        ShopType type = ShopType.forFloor(floor);
        int tier = com.zombicity.menu.ShopCatalog.tierForFloor(floor);
        explorer.setup(type, open, tier);
        explorer.setStockSeed(level.random.nextInt());
        // A veces trae espadas de La Grieta: una tirada por jugador, cada quien con su suerte (la de uno no se la lleva otro)
        explorer.setRollsPerPlayer(true);
        for (ServerPlayer p : players) explorer.rollFor(p);
        explorer.getPersistentData().putBoolean(TAG_WAVE, true);
        explorer.getPersistentData().putInt(TAG_FLOOR, floor);
        level.addFreshEntity(explorer);
        com.zombicity.fx.Particles.send(level, ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y + 1.0D, pos.z, 20, 0.4D, 0.8D, 0.4D, 0.0D);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.WANDERING_TRADER_REAPPEARED, SoundSource.NEUTRAL, 1.0F, 1.0F);
        Component msg = Component.translatable(open ? "zombicity.shop.arrived" : "zombicity.shop.arrived_closed",
                explorer.shopName()).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : players) p.displayClientMessage(msg, false);
        boolean any = false;
        for (ServerPlayer p : players) {
            com.zombicity.menu.SwordRoll.Special special = explorer.getSpecial(p.getUUID());
            if (!special.present()) continue;
            any = true;
            p.displayClientMessage(Component.translatable(players.size() > 1 ? "zombicity.shop.sword_rumor_you" : "zombicity.shop.sword_rumor",
                    special.type().stack().getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC), false);
        }
        if (any) {
            level.playSound(null, BlockPos.containing(pos), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 0.5F);
        }
    }

    // ------------------------------------------------------------------ barra

    private static void updateBar(ServerLevel level, GrietaProgress team, int alive) {
        if (team.bar == null) {
            team.bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        }
        ServerBossEvent bar = team.bar;
        for (ServerPlayer p : level.players()) {
            if (GrietaProgress.of(p) == team && !bar.getPlayers().contains(p)) bar.addPlayer(p);
        }
        int total = Math.max(team.waveSize, alive);
        FloorObjective objective = FloorObjective.byId(team.objective);
        if (objective != FloorObjective.KILL_ALL) {
            bar.setName(Objectives.barName(level, team, alive));
            bar.setProgress(Objectives.barProgress(level, team, alive));
            bar.setColor(objective.barColor);
            return;
        }
        bar.setColor(BossEvent.BossBarColor.RED);
        bar.setName(Component.translatable("zombicity.tower.bar", team.floor, alive, total));
        bar.setProgress(Math.min(1.0F, alive / (float) Math.max(1, total)));
    }
}
