package com.zombicity.magic;

import com.zombicity.entity.SummonRise;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Congelado por el hielo: el mob no se mueve ni ataca durante unos ticks, y tiembla escarchado. */
public final class Freeze {
    public static final String TAG_UNTIL = "zombicity_frozen_until";
    private static final String TAG_SET_NOAI = "zombicity_frozen_noai";

    private Freeze() {}

    public static void apply(LivingEntity target, int ticks) {
        if (!(target instanceof Mob) || !target.isAlive()) return;
        long until = target.level().getGameTime() + ticks;
        CompoundTag data = target.getPersistentData();
        data.putLong(TAG_UNTIL, Math.max(until, data.getLong(TAG_UNTIL)));
    }

    public static boolean isFrozen(LivingEntity entity) {
        return entity.getPersistentData().getLong(TAG_UNTIL) > entity.level().getGameTime();
    }

    /** Se llama al inicio de cada tick del mob (servidor). */
    public static void tick(ServerLevel level, Mob mob) {
        CompoundTag data = mob.getPersistentData();
        long until = data.getLong(TAG_UNTIL);
        if (until == 0) return;
        if (level.getGameTime() < until && mob.isAlive()) {
            if (!SummonRise.isRising(mob) && !mob.isNoAi()) {
                mob.setNoAi(true);
                data.putBoolean(TAG_SET_NOAI, true);
            }
            mob.setDeltaMovement(0.0D, Math.min(0.0D, mob.getDeltaMovement().y), 0.0D);
            mob.setTicksFrozen(mob.getTicksRequiredToFreeze() + 4);
            if (mob.tickCount % 3 == 0) {
                com.zombicity.fx.Particles.send(level, ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY(0.6D), mob.getZ(), 3, 0.3D, 0.5D, 0.3D, 0.0D);
            }
        } else {
            if (data.getBoolean(TAG_SET_NOAI)) mob.setNoAi(false);
            data.remove(TAG_UNTIL);
            data.remove(TAG_SET_NOAI);
            mob.setTicksFrozen(0);
        }
    }
}
