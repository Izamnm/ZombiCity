package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.UUID;

/**
 * Espada espectral de la Hoja Soberana: primero gira alrededor de su dueno y luego sale disparada
 * hacia el enemigo mas cercano (lo persigue). Se ve como la misma espada, brillando.
 */
public class SpectralBlade extends Entity {
    public static final int ORBIT = 16, MAX_AGE = 70;
    private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(SpectralBlade.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ANGLE = SynchedEntityData.defineId(SpectralBlade.class, EntityDataSerializers.FLOAT);
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.3F), 0.9F);
    @Nullable private UUID owner;
    @Nullable private LivingEntity target;
    private float damage = 7.0F;
    private int launchAt = ORBIT;

    public SpectralBlade(EntityType<? extends SpectralBlade> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void summon(ServerLevel level, Player player, int count, float damage) {
        for (int i = 0; i < count; i++) {
            SpectralBlade b = ModEntities.SPECTRAL_BLADE.get().create(level);
            if (b == null) continue;
            float angle = 360.0F * i / count;
            b.owner = player.getUUID();
            b.damage = damage;
            b.launchAt = ORBIT + i * 2;
            b.entityData.set(OWNER_ID, player.getId());
            b.entityData.set(ANGLE, angle);
            b.setPos(b.orbitPos(player, 0));
            level.addFreshEntity(b);
        }
    }

    public int ownerId() {
        return entityData.get(OWNER_ID);
    }

    public boolean orbiting() {
        return tickCount < launchAt && target == null && getDeltaMovement().lengthSqr() < 1.0E-4;
    }

    Vec3 orbitPos(Entity owner, float age) {
        float a = (entityData.get(ANGLE) + age * 18.0F) * Mth.DEG_TO_RAD;
        return owner.position().add(Mth.cos(a) * 1.7D, 1.4D + 0.15D * Mth.sin(age * 0.4F + a), Mth.sin(a) * 1.7D);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(OWNER_ID, -1);
        entityData.define(ANGLE, 0.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        Entity ownerEntity = owner == null ? null : server.getEntity(owner);
        if (ownerEntity == null || tickCount > MAX_AGE) {
            discard();
            return;
        }
        if (tickCount < launchAt) {
            Vec3 p = orbitPos(ownerEntity, tickCount);
            Vec3 tangent = p.subtract(position());
            setPos(p);
            face(tangent);
            return;
        }
        if (tickCount == launchAt) {
            target = server.getEntitiesOfClass(LivingEntity.class, ownerEntity.getBoundingBox().inflate(16),
                    e -> RiftSwordItem.isFoe(e, ownerEntity)).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).orElse(null);
            Vec3 dir = target != null ? target.getBoundingBox().getCenter().subtract(position()).normalize()
                    : ownerEntity.getLookAngle();
            setDeltaMovement(dir.scale(1.3D));
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.6F, 1.8F);
        }
        if (target != null && target.isAlive()) {
            // persigue al objetivo girando poco a poco
            Vec3 want = target.getBoundingBox().getCenter().subtract(position()).normalize().scale(1.3D);
            setDeltaMovement(getDeltaMovement().scale(0.6D).add(want.scale(0.4D)));
        }
        Vec3 v = getDeltaMovement();
        setPos(position().add(v));
        face(v);
        com.zombicity.fx.Particles.send(server, GOLD, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4D), e -> RiftSwordItem.isFoe(e, ownerEntity))) {
            e.invulnerableTime = 0;
            e.hurt(ownerEntity instanceof Player p ? damageSources().playerAttack(p) : damageSources().magic(), damage);
            com.zombicity.fx.Particles.send(server, GOLD, e.getX(), e.getY(0.6D), e.getZ(), 14, 0.3D, 0.4D, 0.3D, 0);
            com.zombicity.fx.Particles.send(server, ParticleTypes.CRIT, e.getX(), e.getY(0.6D), e.getZ(), 8, 0.3D, 0.4D, 0.3D, 0.2D);
            server.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.7F, 1.3F);
            discard();
            return;
        }
        if (!level().getBlockState(blockPosition()).getCollisionShape(level(), blockPosition()).isEmpty()) {
            com.zombicity.fx.Particles.send(server, GOLD, getX(), getY(), getZ(), 8, 0.1D, 0.1D, 0.1D, 0);
            discard();
        }
    }

    private void face(Vec3 v) {
        if (v.lengthSqr() < 1.0E-6) return;
        setYRot((float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG));
        setXRot((float) (Mth.atan2(v.y, v.horizontalDistance()) * Mth.RAD_TO_DEG));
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
