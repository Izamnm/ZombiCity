package com.zombicity.entity;

import com.zombicity.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Orbe de vida de la Espada Vampirica: sale del enemigo, vuela en curva hacia quien lo golpeo y lo cura al llegar.
 * El cliente conoce al dueno (dato sincronizado) y calcula el mismo vuelo, por eso se ve suave.
 */
public class LifeOrb extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(LifeOrb.class, EntityDataSerializers.INT);
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.85F, 0.05F, 0.25F), 1.0F);
    public static final int MAX_LIFE = 80;

    private float heal;

    public LifeOrb(EntityType<? extends LifeOrb> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void spawn(Level level, LivingEntity from, LivingEntity owner, float heal) {
        LifeOrb orb = ModEntities.LIFE_ORB.get().create(level);
        if (orb == null) return;
        orb.moveTo(from.getX(), from.getY(0.6D), from.getZ(), 0, 0);
        orb.entityData.set(OWNER, owner.getId());
        orb.heal = heal;
        // Sale disparado hacia arriba y hacia afuera antes de volver
        Vec3 away = from.position().subtract(owner.position()).normalize();
        orb.setDeltaMovement(away.x * 0.25D, 0.35D, away.z * 0.25D);
        level.addFreshEntity(orb);
        if (level instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, BLOOD, from.getX(), from.getY(0.6D), from.getZ(), 20, 0.3D, 0.4D, 0.3D, 0.0D);
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(OWNER, -1);
    }

    @Override
    public void tick() {
        super.tick();
        Entity owner = level().getEntity(entityData.get(OWNER));
        if (owner == null || !owner.isAlive()) {
            if (!level().isClientSide && tickCount > 2) discard();
            return;
        }
        Vec3 target = owner.position().add(0, owner.getBbHeight() * 0.55D, 0);
        Vec3 to = target.subtract(position());
        double dist = to.length();
        // Persigue al dueno cada vez con mas fuerza
        double pull = Math.min(0.12D + tickCount * 0.012D, 0.5D);
        Vec3 vel = getDeltaMovement().scale(0.82D).add(to.normalize().scale(pull));
        if (vel.length() > 1.2D) vel = vel.normalize().scale(1.2D);
        setDeltaMovement(vel);
        setPos(getX() + vel.x, getY() + vel.y, getZ() + vel.z);
        if (level().isClientSide) {
            level().addParticle(BLOOD, getX(), getY(), getZ(), 0, 0, 0);
            return;
        }
        if (dist < 0.9D || tickCount > MAX_LIFE) {
            if (owner instanceof LivingEntity living) {
                living.heal(heal);
                ServerLevel server = (ServerLevel) level();
                com.zombicity.fx.Particles.send(server, ParticleTypes.HEART, owner.getX(), owner.getY(1.0D), owner.getZ(), 4, 0.4D, 0.3D, 0.4D, 0.0D);
                com.zombicity.fx.Particles.send(server, BLOOD, owner.getX(), owner.getY(0.6D), owner.getZ(), 16, 0.35D, 0.5D, 0.35D, 0.0D);
                server.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.6F);
            }
            discard();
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
