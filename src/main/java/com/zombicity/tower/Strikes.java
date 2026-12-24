package com.zombicity.tower;

import com.zombicity.entity.RuneCircle;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Golpes avisados en el piso, para cualquiera que no sea un jefe (trampas de lava, minijefes, explosiones de la
 * Grieta Corrupta): primero sale un circulo de runas y a los {@code delay} ticks pega a los jugadores que sigan adentro.
 */
public final class Strikes {
    public enum Style { FIRE, FROST, SHADOW, SLAM, BLAST }

    private record Strike(ServerLevel level, Vec3 pos, float radius, float damage, int color, Style style,
                          @Nullable Entity owner, @Nullable Consumer<Player> extra, int[] left) {}

    private static final List<Strike> PENDING = new ArrayList<>();

    private Strikes() {}

    public static void add(ServerLevel level, Vec3 pos, float radius, int delay, float damage, int color, Style style,
                           @Nullable Entity owner, @Nullable Consumer<Player> extra) {
        add(level, pos, radius, delay, damage, color, style, owner, true, extra);
    }

    /** {@code telegraph}: false si el aviso lo dibuja otro (un anillo entero, por ejemplo). */
    public static void add(ServerLevel level, Vec3 pos, float radius, int delay, float damage, int color, Style style,
                           @Nullable Entity owner, boolean telegraph, @Nullable Consumer<Player> extra) {
        if (telegraph) RuneCircle.spawn(level, pos.x, pos.y + 0.02D, pos.z, radius, color, delay + 6);
        PENDING.add(new Strike(level, pos, radius, damage, color, style, owner, extra, new int[]{delay}));
    }

    public static int pending() {
        return PENDING.size();
    }

    public static void clear() {
        PENDING.clear();
    }

    /** Cada tick de cada mundo del servidor. */
    public static void tick(ServerLevel level) {
        Iterator<Strike> it = PENDING.iterator();
        List<Strike> fire = new ArrayList<>();
        while (it.hasNext()) {
            Strike s = it.next();
            if (s.level() != level) continue;
            if (--s.left()[0] > 0) continue;
            it.remove();
            fire.add(s);
        }
        for (Strike s : fire) hit(level, s);
    }

    private static void hit(ServerLevel level, Strike s) {
        Vec3 p = s.pos();
        float r = s.radius();
        int c = s.color();
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255.0F, ((c >> 8) & 255) / 255.0F, (c & 255) / 255.0F), 1.6F);
        com.zombicity.fx.Particles.send(level, dust, p.x, p.y + 0.4D, p.z, 12, r * 0.45D, 0.3D, r * 0.45D, 0.0D);
        switch (s.style()) {
            case FIRE -> {
                com.zombicity.fx.Particles.send(level, ParticleTypes.FLAME, p.x, p.y + 0.3D, p.z, 14, r * 0.4D, 0.4D, r * 0.4D, 0.03D);
                com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, p.x, p.y + 0.3D, p.z, 3, r * 0.3D, 0.1D, r * 0.3D, 0.0D);
                level.playSound(null, p.x, p.y, p.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 0.7F, 0.8F);
            }
            case FROST -> {
                com.zombicity.fx.Particles.send(level, ParticleTypes.SNOWFLAKE, p.x, p.y + 0.4D, p.z, 16, r * 0.45D, 0.4D, r * 0.45D, 0.02D);
                level.playSound(null, p.x, p.y, p.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.6F, 1.4F);
            }
            case SHADOW -> {
                com.zombicity.fx.Particles.send(level, ParticleTypes.REVERSE_PORTAL, p.x, p.y + 0.4D, p.z, 14, r * 0.4D, 0.4D, r * 0.4D, 0.05D);
                level.playSound(null, p.x, p.y, p.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.5F, 0.6F);
            }
            case SLAM -> {
                com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION, p.x, p.y + 0.3D, p.z, 2, r * 0.3D, 0.0D, r * 0.3D, 0.0D);
                com.zombicity.fx.Particles.send(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y + 0.2D, p.z, 6, r * 0.4D, 0.0D, r * 0.4D, 0.01D);
                level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.8F, 0.7F);
            }
            case BLAST -> {
                com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION, p.x, p.y + 0.5D, p.z, 1, 0, 0, 0, 0);
                com.zombicity.fx.Particles.send(level, ParticleTypes.WITCH, p.x, p.y + 0.5D, p.z, 10, r * 0.4D, 0.3D, r * 0.4D, 0.02D);
                level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.6F, 1.3F);
            }
        }
        AABB box = new AABB(p, p).inflate(r + 0.5D, 2.5D, r + 0.5D);
        for (Player pl : level.getEntitiesOfClass(Player.class, box, pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator())) {
            double dx = pl.getX() - p.x, dz = pl.getZ() - p.z;
            if (dx * dx + dz * dz > (r + 0.3D) * (r + 0.3D)) continue;
            DamageSource src = s.owner() != null && s.owner().isAlive()
                    ? level.damageSources().indirectMagic(s.owner(), s.owner()) : level.damageSources().magic();
            pl.invulnerableTime = 0;
            if (s.damage() > 0) pl.hurt(src, s.damage());
            if (s.extra() != null) s.extra().accept(pl);
        }
    }
}
