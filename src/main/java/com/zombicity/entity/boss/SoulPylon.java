package com.zombicity.entity.boss;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** Cristal de almas que flota y protege al Archinigromante con un rayo. Hay que romperlos para poder pegarle. */
public class SoulPylon extends Monster {
    private static final EntityDataAccessor<Integer> BOSS = SynchedEntityData.defineId(SoulPylon.class, EntityDataSerializers.INT);

    public SoulPylon(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(BOSS, -1);
    }

    public void setBoss(Entity boss) {
        entityData.set(BOSS, boss.getId());
    }

    @Nullable
    public Entity getBoss() {
        return level().getEntity(entityData.get(BOSS));
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            Entity boss = getBoss();
            if (boss == null || !boss.isAlive()) {
                if (tickCount > 5) discard();
                return;
            }
            if (tickCount % 6 == 0) com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(0.5D), getZ(), 2, 0.3D, 0.4D, 0.3D, 0.01D);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(source.getEntity() instanceof Player) && !source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt) playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1.5F, 0.6F);
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, getX(), getY(0.5D), getZ(), 30, 0.4D, 0.6D, 0.4D, 0.08D);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
        }
    }

    @Override
    protected void tickDeath() {
        remove(RemovalReason.KILLED);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }
}
