package com.zombicity.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

/**
 * Zombi explosivo: cuando te tiene cerca se hincha, parpadea en blanco y explota (no rompe bloques).
 * Si lo matas antes, no explota y suelta sus pedazos. ¡Matalo de lejos!
 */
public class ExplosiveZombie extends Zombie {
    private static final EntityDataAccessor<Integer> FUSE = SynchedEntityData.defineId(ExplosiveZombie.class, EntityDataSerializers.INT);
    public static final int FUSE_TICKS = 30;
    public static final float POWER = 2.6F;
    private int oldFuse;

    public ExplosiveZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 18.0D).add(Attributes.MOVEMENT_SPEED, 0.25D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FUSE, 0);
    }

    public int getFuse() {
        return entityData.get(FUSE);
    }

    /** 0..1 cuanto le falta para explotar (para el render). */
    public float getSwell(float partialTick) {
        return Mth.lerp(partialTick, oldFuse, getFuse()) / (float) FUSE_TICKS;
    }

    @Override
    public void tick() {
        oldFuse = getFuse();
        super.tick();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        int fuse = getFuse();
        LivingEntity target = getTarget();
        boolean close = target != null && target.isAlive() && distanceToSqr(target) < 2.8D * 2.8D;
        if (close || fuse > 0) {
            if (fuse == 0) playSound(SoundEvents.CREEPER_PRIMED, 1.0F, 0.6F);
            fuse++;
            getNavigation().stop();
            if (fuse >= FUSE_TICKS) {
                explode();
                return;
            }
        }
        entityData.set(FUSE, fuse);
    }

    private void explode() {
        ServerLevel level = (ServerLevel) level();
        dead = true;
        level.explode(this, getX(), getY(), getZ(), POWER, Level.ExplosionInteraction.NONE);
        com.zombicity.fx.Particles.send(level, ParticleTypes.ITEM_SLIME, getX(), getY(1), getZ(), 40, 0.6D, 0.6D, 0.6D, 0.2D);
        discard();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(4) == 0) {
            level().addParticle(ParticleTypes.ITEM_SLIME, getRandomX(0.5D), getRandomY(), getRandomZ(0.5D), 0, 0, 0);
        }
    }
}
