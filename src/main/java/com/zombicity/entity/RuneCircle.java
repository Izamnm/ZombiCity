package com.zombicity.entity;

import com.zombicity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Circulo magico en el piso (solo se dibuja): dos anillos de runas que giran al reves y un velo de luz que sube.
 * Lo usan el nigromante (morado, donde van a salir sus zombis) y la momia (arena, a sus pies).
 */
public class RuneCircle extends Entity {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(RuneCircle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(RuneCircle.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(RuneCircle.class, EntityDataSerializers.INT);

    public RuneCircle(EntityType<? extends RuneCircle> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void spawn(ServerLevel level, double x, double y, double z, float radius, int color, int life) {
        RuneCircle c = ModEntities.RUNE_CIRCLE.get().create(level);
        if (c == null) return;
        c.moveTo(x, y + 0.02D, z, level.random.nextFloat() * 360.0F, 0);
        c.entityData.set(COLOR, color);
        c.entityData.set(RADIUS, radius);
        c.entityData.set(LIFE, life);
        level.addFreshEntity(c);
    }

    public int getColor() {
        return entityData.get(COLOR);
    }

    public float getRadius() {
        return entityData.get(RADIUS);
    }

    public int getLife() {
        return entityData.get(LIFE);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(COLOR, 0xFFFFFF);
        entityData.define(RADIUS, 1.0F);
        entityData.define(LIFE, 40);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > getLife()) discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 64 * 64;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
