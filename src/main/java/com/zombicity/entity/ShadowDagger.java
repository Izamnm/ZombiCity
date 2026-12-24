package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Daga de sombra de la Rafaga de Dagas: vuela recta, puede atravesar enemigos y hacerlos sangrar. */
public class ShadowDagger extends ThrowableProjectile {
    private static final int MAX_AGE = 30;
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.3F, 0.65F, 1.0F), 0.8F);
    private float damage = 4.0F;
    private int pierce;
    private boolean bleed;
    private final Set<UUID> hit = new HashSet<>();

    public ShadowDagger(EntityType<? extends ShadowDagger> type, Level level) {
        super(type, level);
    }

    public ShadowDagger(Level level, LivingEntity owner, float damage, int pierce, boolean bleed) {
        super(ModEntities.SHADOW_DAGGER.get(), owner, level);
        this.damage = damage;
        this.pierce = pierce;
        this.bleed = bleed;
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected float getGravity() {
        return 0.0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(DUST, getX(), getY(), getZ(), 0, 0, 0);
        } else if (tickCount > MAX_AGE) {
            discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && RiftSwordItem.isFoe(entity, getOwner()) && !hit.contains(entity.getUUID());
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!(level() instanceof ServerLevel server) || !(result.getEntity() instanceof LivingEntity target)) return;
        hit.add(target.getUUID());
        target.invulnerableTime = 0;
        target.hurt(damageSources().thrown(this, getOwner()), damage);
        if (bleed) target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
        com.zombicity.fx.Particles.send(server, DUST, target.getX(), target.getY(0.6D), target.getZ(), 10, 0.25D, 0.3D, 0.25D, 0);
        com.zombicity.fx.Particles.send(server, ParticleTypes.CRIT, target.getX(), target.getY(0.6D), target.getZ(), 6, 0.2D, 0.3D, 0.2D, 0.2D);
        server.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.7F, 1.5F);
        if (pierce-- <= 0) discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, DUST, getX(), getY(), getZ(), 6, 0.1D, 0.1D, 0.1D, 0);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.5F, 1.6F);
            discard();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloat("Damage");
    }
}
