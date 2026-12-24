package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Tajo Carmesi de la Katana Carmesi: una media luna roja que vuela recta (sigue la mirada, tambien hacia arriba
 * o abajo), atraviesa a todos y corta a cada uno una vez. Se mueve igual en cliente y servidor.
 */
public class CrescentSlash extends Entity {
    public static final int LIFE = 16;
    public static final double SPEED = 1.0D;
    private static final EntityDataAccessor<Boolean> BIG = SynchedEntityData.defineId(CrescentSlash.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.9F, 0.05F, 0.1F), 1.2F);
    @Nullable private UUID owner;
    private float damage = 10.0F;
    private final Set<Integer> hit = new HashSet<>();

    public CrescentSlash(EntityType<? extends CrescentSlash> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void launch(Level level, Player player, float yawOffset, float damage, boolean big) {
        CrescentSlash s = ModEntities.CRESCENT_SLASH.get().create(level);
        if (s == null) return;
        float yaw = player.getYRot() + yawOffset, pitch = player.getXRot();
        Vec3 look = Vec3.directionFromRotation(pitch, yaw);
        s.moveTo(player.getX() + look.x, player.getEyeY() - 0.4D + look.y, player.getZ() + look.z, yaw, pitch);
        s.owner = player.getUUID();
        s.damage = damage;
        s.entityData.set(BIG, big);
        level.addFreshEntity(s);
    }

    public boolean isBig() {
        return entityData.get(BIG);
    }

    public float halfWidth() {
        return isBig() ? 2.2F : 1.6F;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(BIG, false);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 dir = Vec3.directionFromRotation(getXRot(), getYRot());
        setPos(getX() + dir.x * SPEED, getY() + dir.y * SPEED, getZ() + dir.z * SPEED);
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount > LIFE) {
            discard();
            return;
        }
        float w = halfWidth();
        com.zombicity.fx.Particles.send(server, RED, getX(), getY(), getZ(), 3, w * 0.5D, 0.3D, w * 0.5D, 0);
        Entity ownerEntity = owner == null ? null : server.getEntity(owner);
        for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(w, 1.4D, w),
                e -> RiftSwordItem.isFoe(e, ownerEntity))) {
            if (!hit.add(e.getId())) continue;
            e.invulnerableTime = 0;
            e.hurt(ownerEntity instanceof Player p ? damageSources().playerAttack(p) : damageSources().magic(), damage);
            if (isBig()) e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
            com.zombicity.fx.Particles.send(server, RED, e.getX(), e.getY(0.6D), e.getZ(), 15, 0.3D, 0.4D, 0.3D, 0);
        }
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
