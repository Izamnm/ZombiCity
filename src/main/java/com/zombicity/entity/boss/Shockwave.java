package com.zombicity.entity.boss;

import com.zombicity.ModEntities;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

/** Onda de choque: un anillo que se abre desde donde golpeo el jefe. Pega a los que esten en el piso: ¡salta! */
public class Shockwave extends Entity {
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(Shockwave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> MAX = SynchedEntityData.defineId(Shockwave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(Shockwave.class, EntityDataSerializers.INT);
    public static final float SPEED = 0.55F;

    @Nullable
    private LivingEntity owner;
    private float damage = 8.0F;
    private int delay;
    private final Set<Integer> hit = new HashSet<>();

    public Shockwave(EntityType<? extends Shockwave> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void spawn(ServerLevel level, LivingEntity owner, Vec3 pos, float maxRadius, float damage, int color, int delay) {
        Shockwave w = ModEntities.SHOCKWAVE.get().create(level);
        if (w == null) return;
        w.owner = owner;
        w.damage = damage;
        w.delay = delay;
        w.entityData.set(MAX, maxRadius);
        w.entityData.set(COLOR, color);
        w.entityData.set(RADIUS, delay > 0 ? -1.0F : 0.5F);
        w.moveTo(pos.x, Math.floor(pos.y) + 0.02D, pos.z, 0, 0);
        level.addFreshEntity(w);
    }

    /** Anillo de adorno: no lastima ni empuja a los jugadores. */
    public static void visual(ServerLevel level, Vec3 pos, float maxRadius, int color, int delay) {
        spawn(level, null, pos, maxRadius, 0.0F, color, delay);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(RADIUS, 0.5F);
        entityData.define(MAX, 12.0F);
        entityData.define(COLOR, 0xFF6A1A);
    }

    public float getRadius() {
        return entityData.get(RADIUS);
    }

    public float getMax() {
        return entityData.get(MAX);
    }

    public int getColor() {
        return entityData.get(COLOR);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (delay > 0) {
            if (--delay == 0) {
                entityData.set(RADIUS, 0.5F);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.2F, 0.5F);
            }
            return;
        }
        float r = getRadius() + SPEED;
        if (r > getMax()) {
            discard();
            return;
        }
        entityData.set(RADIUS, r);
        BlockState ground = level.getBlockState(blockPosition().below());
        for (int i = 0; i < 6; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            com.zombicity.fx.Particles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? net.minecraft.world.level.block.Blocks.BLACKSTONE.defaultBlockState() : ground),
                    getX() + Math.cos(a) * r, getY() + 0.2D, getZ() + Math.sin(a) * r, 2, 0.1D, 0.1D, 0.1D, 0.15D);
        }
        if (damage <= 0) return; // solo de adorno (runas de los jugadores)
        AABB box = new AABB(position(), position()).inflate(r + 1, 2, r + 1);
        for (Player p : level.getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            double d = Math.sqrt(p.distanceToSqr(getX(), p.getY(), getZ()));
            // Solo si esta pisando (saltar lo esquiva) y justo donde pasa el anillo
            if (Math.abs(d - r) > 0.9D || p.getY() - getY() > 0.7D || p.getY() < getY() - 1.5D) continue;
            if (!hit.add(p.getId())) continue;
            p.invulnerableTime = 0;
            p.hurt(owner != null ? damageSources().mobAttack(owner) : damageSources().generic(), damage);
            Vec3 push = p.position().subtract(position()).multiply(1, 0, 1).normalize();
            p.push(push.x * 0.9D, 0.55D, push.z * 0.9D);
            p.hurtMarked = true;
        }
    }

    /** Opacidad segun lo que le falta por abrirse. */
    public float alpha(float partialTick) {
        float r = getRadius();
        return r < 0 ? 0 : Mth.clamp(1.0F - r / getMax(), 0.0F, 1.0F);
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
