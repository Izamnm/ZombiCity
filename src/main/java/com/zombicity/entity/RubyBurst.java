package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Explosion de rubi: solo se dibuja (esquirlas de rubi que salen volando y un anillo que se abre).
 * El dano se hace de una vez en {@link #explode}: solo a monstruos, nunca a jugadores ni bloques.
 */
public class RubyBurst extends Entity {
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(RubyBurst.class, EntityDataSerializers.FLOAT);
    public static final int LIFE = 16;
    public static final float DAMAGE = 12.0F;
    public static final double RADIUS = 3.5D;
    private static final DustParticleOptions RUBY = new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.2F), 2.0F);

    public RubyBurst(EntityType<? extends RubyBurst> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Solo la explosion que se ve (la usa el jefe; el dano lo pone el). */
    public static void visual(ServerLevel level, Vec3 c, float size) {
        RubyBurst burst = ModEntities.RUBY_BURST.get().create(level);
        if (burst == null) return;
        burst.moveTo(c.x, c.y, c.z, 0, 0);
        burst.entityData.set(SIZE, size);
        level.addFreshEntity(burst);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6F, 0.6F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.9F, 1.4F);
        com.zombicity.fx.Particles.send(level, RUBY, c.x, c.y, c.z, 60, 1.2D, 1.0D, 1.2D, 0.0D);
    }

    public static void explode(ServerLevel level, LivingEntity center, Player player) {
        Vec3 c = center.position().add(0, center.getBbHeight() / 2, 0);
        RubyBurst burst = ModEntities.RUBY_BURST.get().create(level);
        if (burst != null) {
            burst.moveTo(c.x, c.y, c.z, 0, 0);
            burst.entityData.set(SIZE, Math.max(1.0F, center.getBbHeight() / 1.95F));
            level.addFreshEntity(burst);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(RADIUS), e -> RiftSwordItem.isFoe(e, player))) {
            double d = e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(c);
            if (d > RADIUS + e.getBbWidth()) continue;
            float dmg = e == center ? DAMAGE : DAMAGE * (float) Math.max(0.5D, 1.0D - d / (RADIUS * 2));
            e.invulnerableTime = 0;
            e.hurt(level.damageSources().explosion(burst != null ? burst : player, player), dmg);
            Vec3 push = e.position().subtract(c).normalize().scale(0.7D);
            e.push(push.x, 0.35D, push.z);
        }
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.6F, 0.6F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.9F, 1.4F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5F, 0.7F);
        com.zombicity.fx.Particles.send(level, RUBY, c.x, c.y, c.z, 60, 1.2D, 1.0D, 1.2D, 0.0D);
        com.zombicity.fx.Particles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                c.x, c.y, c.z, 50, 0.8D, 0.8D, 0.8D, 0.3D);
        com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
    }

    public float getSize() {
        return entityData.get(SIZE);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(SIZE, 1.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > LIFE) discard();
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
