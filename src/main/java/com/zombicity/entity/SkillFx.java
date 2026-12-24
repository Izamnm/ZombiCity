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
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Efecto 3D de las runas legendarias (solo se dibuja; la logica la hacen las runas):
 * estela de sombra, tajo circular, cupula, columna de energia y daga voladora.
 * Puede llevar una accion por tick en el servidor (la cupula del Dominio la usa para dar sus efectos).
 */
public class SkillFx extends Entity {
    public static final int TRAIL = 0, SLASH = 1, DOME = 2, PILLAR = 3, CROSS = 4, VORTEX = 5, SPHERE = 6, SPIKE = 7, METEOR = 8;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SkillFx.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(SkillFx.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(SkillFx.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(SkillFx.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DX = SynchedEntityData.defineId(SkillFx.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DY = SynchedEntityData.defineId(SkillFx.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DZ = SynchedEntityData.defineId(SkillFx.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> FOLLOW = SynchedEntityData.defineId(SkillFx.class, EntityDataSerializers.INT);
    private Consumer<SkillFx> onTick;

    public SkillFx(EntityType<? extends SkillFx> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static SkillFx spawn(ServerLevel level, int kind, double x, double y, double z, float radius, int color, int life) {
        SkillFx fx = ModEntities.SKILL_FX.get().create(level);
        if (fx == null) return null;
        fx.moveTo(x, y, z, level.random.nextFloat() * 360.0F, 0);
        fx.entityData.set(KIND, kind);
        fx.entityData.set(COLOR, color);
        fx.entityData.set(RADIUS, radius);
        fx.entityData.set(LIFE, life);
        level.addFreshEntity(fx);
        return fx;
    }

    /** Estela de sombra de {@code from} a {@code to}. */
    public static SkillFx trail(ServerLevel level, Vec3 from, Vec3 to, int color, int life) {
        SkillFx fx = ModEntities.SKILL_FX.get().create(level);
        if (fx == null) return null;
        fx.moveTo(from.x, from.y, from.z, 0, 0);
        fx.entityData.set(KIND, TRAIL);
        fx.entityData.set(COLOR, color);
        fx.entityData.set(RADIUS, 0.6F);
        fx.entityData.set(LIFE, life);
        fx.entityData.set(DX, (float) (to.x - from.x));
        fx.entityData.set(DY, (float) (to.y - from.y));
        fx.entityData.set(DZ, (float) (to.z - from.z));
        level.addFreshEntity(fx);
        return fx;
    }

    /** Se dibuja pegado a esa entidad (la burbuja de la Barrera sigue al jugador sin retraso). */
    public SkillFx follow(Entity e) {
        entityData.set(FOLLOW, e.getId());
        return this;
    }

    public int getFollow() { return entityData.get(FOLLOW); }

    /** Desplazamiento guardado (inicio de la caida del meteoro, por ejemplo). */
    public SkillFx delta(Vec3 d) {
        entityData.set(DX, (float) d.x);
        entityData.set(DY, (float) d.y);
        entityData.set(DZ, (float) d.z);
        return this;
    }

    public SkillFx onServerTick(Consumer<SkillFx> action) {
        this.onTick = action;
        return this;
    }

    public SkillFx facing(float yaw) {
        setYRot(yaw);
        return this;
    }

    public int getKind() { return entityData.get(KIND); }
    public int getColor() { return entityData.get(COLOR); }
    public float getRadius() { return entityData.get(RADIUS); }
    public int getLife() { return entityData.get(LIFE); }
    public Vec3 getDelta() { return new Vec3(entityData.get(DX), entityData.get(DY), entityData.get(DZ)); }

    @Override
    protected void defineSynchedData() {
        entityData.define(KIND, SLASH);
        entityData.define(COLOR, 0xFFFFFF);
        entityData.define(RADIUS, 1.0F);
        entityData.define(LIFE, 20);
        entityData.define(DX, 0.0F);
        entityData.define(DY, 0.0F);
        entityData.define(DZ, 0.0F);
        entityData.define(FOLLOW, -1);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (onTick != null) onTick.accept(this);
        if (tickCount > getLife()) discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 96 * 96;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
