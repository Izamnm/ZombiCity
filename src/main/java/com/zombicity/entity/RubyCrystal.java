package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.magic.Freeze;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import javax.annotation.Nullable;

/**
 * Cristal de rubi que encierra a un enemigo (Espada de Rubi). El enemigo queda congelado mientras dure.
 * El cristal sigue a su presa (el cliente lo dibuja con su tamano). Si nadie le pega, se rompe solo.
 */
public class RubyCrystal extends Entity {
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(RubyCrystal.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(RubyCrystal.class, EntityDataSerializers.INT);
    public static final String TAG_CRYSTAL = "zombicity_ruby_crystal";

    public RubyCrystal(EntityType<? extends RubyCrystal> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void encase(ServerLevel level, LivingEntity target, int ticks) {
        RubyCrystal old = on(target);
        if (old != null) old.discard();
        RubyCrystal crystal = ModEntities.RUBY_CRYSTAL.get().create(level);
        if (crystal == null) return;
        crystal.moveTo(target.getX(), target.getY(), target.getZ(), target.getYRot(), 0);
        crystal.entityData.set(TARGET, target.getId());
        crystal.entityData.set(LIFE, ticks);
        level.addFreshEntity(crystal);
        target.getPersistentData().putInt(TAG_CRYSTAL, crystal.getId());
        Freeze.apply(target, ticks);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 0.6F);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.0F, 0.5F);
        com.zombicity.fx.Particles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                target.getX(), target.getY(0.5D), target.getZ(), 30, 0.4D, 0.6D, 0.4D, 0.1D);
    }

    /** El cristal que encierra a {@code target}, si hay uno vivo. */
    @Nullable
    public static RubyCrystal on(LivingEntity target) {
        CompoundTag data = target.getPersistentData();
        if (!data.contains(TAG_CRYSTAL)) return null;
        Entity e = target.level().getEntity(data.getInt(TAG_CRYSTAL));
        if (e instanceof RubyCrystal c && c.isAlive() && c.getTargetId() == target.getId()) return c;
        data.remove(TAG_CRYSTAL);
        return null;
    }

    public int getTargetId() {
        return entityData.get(TARGET);
    }

    /** Ticks totales que dura (para la animacion). */
    public int getLife() {
        return entityData.get(LIFE);
    }

    @Nullable
    public LivingEntity getTarget() {
        return level().getEntity(getTargetId()) instanceof LivingEntity l ? l : null;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(TARGET, -1);
        entityData.define(LIFE, 60);
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity target = getTarget();
        if (target != null) setPos(target.getX(), target.getY(), target.getZ());
        if (level() instanceof ServerLevel server) {
            if (target == null || !target.isAlive() || tickCount >= getLife()) {
                server.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.2F);
                com.zombicity.fx.Particles.send(server, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                        getX(), getY() + 1, getZ(), 25, 0.4D, 0.6D, 0.4D, 0.1D);
                if (target != null) target.getPersistentData().remove(TAG_CRYSTAL);
                discard();
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        LivingEntity target = getTarget();
        if (target != null && target.getPersistentData().getInt(TAG_CRYSTAL) == getId()) {
            target.getPersistentData().remove(TAG_CRYSTAL);
            // Al romperse el cristal se acaba el congelamiento
            target.getPersistentData().putLong(Freeze.TAG_UNTIL, Math.min(target.getPersistentData().getLong(Freeze.TAG_UNTIL),
                    target.level().getGameTime() + 1));
        }
        super.remove(reason);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 80 * 80;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
