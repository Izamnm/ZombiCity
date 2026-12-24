package com.zombicity.fx;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Todas las particulas del mod pasan por aqui (en vez de ServerLevel.sendParticles):
 * - A quien tiene "menos particulas" en su configuracion le llega un cuarto (y como maximo 12 por efecto).
 * - A todos, nunca mas de 80 por efecto (algunos jefes pedian 150).
 * Solo se mandan a los jugadores a menos de 64 bloques, igual que en vanilla.
 */
public final class Particles {
    public static final int MAX_PER_CALL = 80;
    public static final int MAX_REDUCED = 12;
    private static final Set<UUID> REDUCED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> SOFT_DARK = ConcurrentHashMap.newKeySet();

    private Particles() {}

    public static void setReduced(UUID player, boolean reduced) {
        if (reduced) REDUCED.add(player);
        else REDUCED.remove(player);
    }

    public static boolean reduced(ServerPlayer player) {
        return REDUCED.contains(player.getUUID());
    }

    public static void forget(UUID player) {
        REDUCED.remove(player);
        SOFT_DARK.remove(player);
    }

    /** Lo que el cliente pidio en su configuracion de accesibilidad. */
    public static void setPrefs(UUID player, boolean reduced, boolean softDarkness) {
        setReduced(player, reduced);
        if (softDarkness) SOFT_DARK.add(player);
        else SOFT_DARK.remove(player);
    }

    public static boolean softDarkness(net.minecraft.world.entity.Entity player) {
        return SOFT_DARK.contains(player.getUUID());
    }

    /**
     * Oscuridad: la normal late (se oscurece y aclara). Con "oscuridad suave" se usa una ceguera quieta que el cliente
     * deja ver un poco mas lejos.
     */
    public static void darkness(net.minecraft.world.entity.LivingEntity target, int ticks, boolean ambient) {
        net.minecraft.world.effect.MobEffect effect = softDarkness(target)
                ? net.minecraft.world.effect.MobEffects.BLINDNESS : net.minecraft.world.effect.MobEffects.DARKNESS;
        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect, ticks, 0, ambient, !ambient));
    }

    /** Cuantas le llegan a un jugador de un efecto de {@code count}. */
    public static int countFor(boolean reduced, int count) {
        if (count <= 0) return count; // 0 = una sola con direccion/velocidad
        int c = Math.min(count, MAX_PER_CALL);
        if (!reduced) return c;
        return Math.max(1, Math.min(MAX_REDUCED, Math.round(c * 0.25F)));
    }

    public static <T extends ParticleOptions> int send(ServerLevel level, T type, double x, double y, double z, int count,
                                                       double dx, double dy, double dz, double speed) {
        int sent = 0;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(x, y, z) > 64 * 64) continue;
            int n = countFor(reduced(p), count);
            if (level.sendParticles(p, type, false, x, y, z, n, dx, dy, dz, speed)) sent++;
        }
        return sent;
    }
}
