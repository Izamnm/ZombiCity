package com.zombicity.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Entrar y salir de La Grieta. */
public final class GrietaTravel {
    /** Activo mientras el mod mueve a alguien fuera de La Grieta de forma legitima. */
    private static boolean allowingExit = false;

    private GrietaTravel() {}

    public static boolean isAllowingExit() {
        return allowingExit;
    }

    /** Cruza ahora mismo (el portal usa {@link Arrivals#request}, que espera a que la torre este lista). */
    public static void enter(Entity entity) {
        if (!(entity.level() instanceof ServerLevel from)) return;
        MinecraftServer server = from.getServer();
        ServerLevel grieta = server.getLevel(ModWorldGen.LA_GRIETA);
        if (grieta == null || from == grieta) return;

        // Cada equipo llega a su propia isla
        com.zombicity.tower.GrietaProgress team = teamFor(server, entity);
        Vec3 target = team.spawn();
        Entity moved = entity.changeDimension(grieta, new GrietaTeleporter(target, TowerLayout.SPAWN_YAW));
        if (moved instanceof ServerPlayer player) {
            com.zombicity.tower.RiftWarps.ensure(grieta, com.zombicity.tower.GrietaProgress.of(player));
            grieta.playSound(null, player.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.AMBIENT, 0.6F, 0.6F);
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            player.connection.send(new ClientboundSetTitleTextPacket(
                    Component.translatable("zombicity.grieta.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
            player.connection.send(new ClientboundSetSubtitleTextPacket(
                    Component.translatable("zombicity.grieta.subtitle").withStyle(ChatFormatting.RED)));
        }
    }

    /** Un jugador, a su torre; una mascota, a la de su duenno; lo demas (objetos tirados...), a la del jugador mas cercano. */
    static com.zombicity.tower.GrietaProgress teamFor(MinecraftServer server, Entity entity) {
        Entity who = entity;
        if (entity instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwner() != null) who = pet.getOwner();
        else if (entity instanceof net.minecraft.world.entity.projectile.Projectile shot && shot.getOwner() != null) who = shot.getOwner();
        else if (!(entity instanceof Player)) who = entity.level().getNearestPlayer(entity, 16.0D);
        return who instanceof ServerPlayer p ? com.zombicity.tower.GrietaProgress.of(p) : com.zombicity.tower.GrietaProgress.get(server);
    }

    public static final int EXIT_FIRE_RESISTANCE_TICKS = 200;

    /** Saca al jugador de La Grieta: a su cama/ancla si tiene, si no al spawn del mundo. */
    public static void exit(ServerPlayer player) {
        MinecraftServer server = player.server;
        ServerLevel dest = server.overworld();
        Vec3 target = null;
        float yaw = player.getYRot();

        BlockPos respawn = player.getRespawnPosition();
        if (respawn != null && player.getRespawnDimension() != ModWorldGen.LA_GRIETA) {
            ServerLevel respawnLevel = server.getLevel(player.getRespawnDimension());
            if (respawnLevel != null) {
                Optional<Vec3> found = Player.findRespawnPositionAndUseSpawnBlock(respawnLevel, respawn,
                        player.getRespawnAngle(), player.isRespawnForced(), true);
                if (found.isPresent()) {
                    dest = respawnLevel;
                    target = found.get();
                    yaw = player.getRespawnAngle();
                }
            }
        }
        if (target == null) {
            BlockPos spawn = dest.getSharedSpawnPos();
            BlockPos top = dest.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn);
            target = Vec3.atBottomCenterOf(top);
        }

        allowingExit = true;
        try {
            Entity moved = player.changeDimension(dest, new GrietaTeleporter(target, yaw));
            if (moved instanceof ServerPlayer p) {
                // 10 segundos de resistencia al fuego para no quemarse con la lava del portal
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, EXIT_FIRE_RESISTANCE_TICKS, 0));
                p.level().playSound(null, p.blockPosition(), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.4F, 1.4F);
                p.displayClientMessage(Component.translatable("zombicity.grieta.escaped").withStyle(ChatFormatting.GOLD), false);
            }
        } finally {
            allowingExit = false;
        }
    }

    public static boolean isGrieta(Level level) {
        return ModWorldGen.isGrieta(level);
    }
}
