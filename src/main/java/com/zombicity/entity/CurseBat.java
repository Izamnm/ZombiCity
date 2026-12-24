package com.zombicity.entity;

import com.zombicity.tower.TowerManager;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Murcielago maldito de la momia: persigue al jugador, lo muerde y se aleja dando vueltas antes de volver.
 * Dura 15 segundos y se deshace si su momia muere. No suelta nada.
 */
public class CurseBat extends Bat implements net.minecraft.world.entity.monster.Enemy {
    public static final int LIFETIME = 300;
    private static final DustParticleOptions SAND = new DustParticleOptions(new Vector3f(0.85F, 0.7F, 0.45F), 0.8F);

    @Nullable private UUID owner;
    private int attackCooldown = 20;
    private float damage = 2.0F;

    public CurseBat(EntityType<? extends Bat> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createCurseAttributes() {
        return Bat.createAttributes().add(Attributes.MAX_HEALTH, 4.0D).add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    public void setup(@Nullable LivingEntity mummy, @Nullable LivingEntity target) {
        if (mummy != null) {
            owner = mummy.getUUID();
            int floor = mummy.getPersistentData().getInt(TowerManager.TAG_FLOOR);
            damage = 2.0F + floor * 0.03F;
        }
        if (target != null) setTarget(target);
    }

    public float getBiteDamage() {
        return damage;
    }

    @Nullable
    public UUID getOwnerId() {
        return owner;
    }

    @Override
    public boolean isResting() {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        ServerLevel level = (ServerLevel) level();
        if (tickCount > LIFETIME) {
            poof();
            return;
        }
        if (owner != null && tickCount % 10 == 0) {
            Entity mummy = level.getEntity(owner);
            if (mummy == null || !mummy.isAlive()) {
                poof();
                return;
            }
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || (target instanceof Player p && (p.isCreative() || p.isSpectator())) || distanceToSqr(target) > 32 * 32) {
            target = level.getNearestPlayer(getX(), getY(), getZ(), 20.0D, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
            setTarget(target);
        }
        if (attackCooldown > 0) attackCooldown--;
        Vec3 aim;
        if (target == null) {
            aim = position().add(Mth.sin(tickCount * 0.2F) * 2, Mth.sin(tickCount * 0.1F) * 0.5D, Mth.cos(tickCount * 0.2F) * 2);
        } else if (attackCooldown > 0) {
            // Da vueltas alrededor esperando su turno
            float a = tickCount * 0.25F + getId();
            aim = target.position().add(Mth.cos(a) * 2.2D, target.getBbHeight() + 0.6D + Mth.sin(tickCount * 0.3F) * 0.4D, Mth.sin(a) * 2.2D);
        } else {
            aim = target.getEyePosition().add(0, -0.3D, 0);
            if (getBoundingBox().inflate(0.35D).intersects(target.getBoundingBox())) {
                if (target.hurt(damageSources().mobAttack(this), damage)) {
                    playSound(SoundEvents.BAT_HURT, 0.8F, 0.6F);
                    com.zombicity.fx.Particles.send(level, SAND, target.getX(), target.getY(0.7D), target.getZ(), 6, 0.2D, 0.2D, 0.2D, 0.0D);
                }
                attackCooldown = 30 + random.nextInt(20);
            }
        }
        Vec3 to = aim.subtract(position());
        Vec3 dir = to.lengthSqr() > 1.0E-4 ? to.normalize() : Vec3.ZERO;
        double speed = attackCooldown > 0 ? 0.35D : 0.5D;
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.add((dir.x * speed - v.x) * 0.2D, (dir.y * speed - v.y) * 0.2D, (dir.z * speed - v.z) * 0.2D));
        Vec3 nv = getDeltaMovement();
        float yaw = (float) (Mth.atan2(nv.z, nv.x) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(getYRot() + Mth.wrapDegrees(yaw - getYRot()));
        zza = 0.5F;
        if (tickCount % 4 == 0) com.zombicity.fx.Particles.send(level, SAND, getX(), getY(0.5D), getZ(), 1, 0.1D, 0.1D, 0.1D, 0.0D);
    }

    private void poof() {
        if (level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.POOF, getX(), getY(0.5D), getZ(), 6, 0.15D, 0.15D, 0.15D, 0.02D);
            com.zombicity.fx.Particles.send(server, SAND, getX(), getY(0.5D), getZ(), 10, 0.2D, 0.2D, 0.2D, 0.0D);
        }
        discard();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Mummy", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Mummy")) owner = tag.getUUID("Mummy");
    }
}
