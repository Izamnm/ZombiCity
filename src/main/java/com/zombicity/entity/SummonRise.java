package com.zombicity.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Zombis invocados que salen del piso: empiezan enterrados y suben poco a poco entre circulos
 * de fuego de almas y pedazos del suelo. Mientras suben no se mueven ni se les puede danar.
 */
public final class SummonRise {
    /** UUID del nigromante que lo invoco. */
    public static final String TAG_SUMMONER = "zombicity_summoner";
    /** Ticks que le faltan para salir del todo. */
    public static final String TAG_RISE = "zombicity_rise";
    /** Altura del piso donde termina. */
    public static final String TAG_RISE_Y = "zombicity_rise_y";
    public static final int RISE_TICKS = 30;
    private static final double DEPTH = 1.9D;

    private SummonRise() {}

    public static boolean isSummon(Entity entity) {
        return entity.getPersistentData().hasUUID(TAG_SUMMONER);
    }

    public static boolean isRising(Entity entity) {
        return entity.getPersistentData().getInt(TAG_RISE) > 0;
    }

    /** Lo deja enterrado, listo para subir. Llamar antes de agregarlo al mundo. */
    public static void start(Mob mob, double groundY) {
        CompoundTag data = mob.getPersistentData();
        data.putInt(TAG_RISE, RISE_TICKS);
        data.putDouble(TAG_RISE_Y, groundY);
        mob.setPos(mob.getX(), groundY - DEPTH, mob.getZ());
        freeze(mob, true);
    }

    private static void freeze(Mob mob, boolean frozen) {
        mob.setNoAi(frozen);
        mob.setInvulnerable(frozen);
        mob.setNoGravity(frozen);
        mob.noPhysics = frozen;
        mob.setDeltaMovement(0.0D, 0.0D, 0.0D);
    }

    /** Un tick de la subida (servidor). */
    public static void tick(ServerLevel level, Mob mob) {
        CompoundTag data = mob.getPersistentData();
        int left = data.getInt(TAG_RISE) - 1;
        double groundY = data.getDouble(TAG_RISE_Y);
        mob.noPhysics = true;
        double y = groundY - DEPTH * left / RISE_TICKS;
        mob.setPos(mob.getX(), y, mob.getZ());
        mob.setDeltaMovement(0.0D, 0.0D, 0.0D);

        BlockPos below = BlockPos.containing(mob.getX(), groundY - 0.5D, mob.getZ());
        BlockState ground = level.getBlockState(below);
        if (!ground.isAir()) {
            com.zombicity.fx.Particles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    mob.getX(), groundY + 0.1D, mob.getZ(), 6, 0.35D, 0.05D, 0.35D, 0.1D);
            if (left % 6 == 0) {
                level.playSound(null, mob.getX(), groundY, mob.getZ(), ground.getSoundType(level, below, mob).getBreakSound(),
                        SoundSource.HOSTILE, 0.6F, 0.6F);
            }
        }
        if (left % 2 == 0) circle(level, mob.getX(), groundY + 0.05D, mob.getZ(), 0.8D, true);
        if (left == RISE_TICKS - 1) {
            level.playSound(null, mob.getX(), groundY, mob.getZ(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.6F);
        }

        if (left <= 0) {
            data.remove(TAG_RISE);
            data.remove(TAG_RISE_Y);
            mob.setPos(mob.getX(), groundY, mob.getZ());
            freeze(mob, false);
            com.zombicity.fx.Particles.send(level, ParticleTypes.SOUL, mob.getX(), groundY + 1.0D, mob.getZ(), 10, 0.3D, 0.5D, 0.3D, 0.02D);
            level.playSound(null, mob.getX(), groundY, mob.getZ(), SoundEvents.ZOMBIE_INFECT, SoundSource.HOSTILE, 0.8F, 0.8F);
            if (data.hasUUID(TAG_SUMMONER) && level.getEntity(data.getUUID(TAG_SUMMONER)) instanceof Mob summoner
                    && summoner.getTarget() != null) {
                mob.setTarget(summoner.getTarget());
            }
        } else {
            data.putInt(TAG_RISE, left);
        }
    }

    /** Circulo magico en el piso. */
    public static void circle(ServerLevel level, double x, double y, double z, double radius, boolean dense) {
        int points = dense ? 14 : 10;
        double spin = level.getGameTime() * 0.15D;
        for (int i = 0; i < points; i++) {
            double a = spin + i * Math.PI * 2 / points;
            com.zombicity.fx.Particles.send(level, ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        com.zombicity.fx.Particles.send(level, ParticleTypes.WITCH, x, y + 0.2D, z, dense ? 3 : 1, 0.25D, 0.1D, 0.25D, 0.0D);
    }
}
