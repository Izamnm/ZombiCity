package com.zombicity.entity.boss;

import com.zombicity.ModEntities;
import com.zombicity.entity.RuneCircle;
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
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Bloque celeste que lanza un jefe: primero gira sobre su cabeza (cargando), despues vuela en arco
 * hasta donde estabas. Un circulo en el piso avisa donde va a caer.
 * - LAVA: quema y deja un charco de lava que sigue quemando un rato.
 * - PIEDRA: golpe fuerte y te avienta lejos.
 * - LUNA: magia fria: te frena y te hace flotar un momento.
 * - SOL: explosion de fuego enorme.
 */
public class CelestialBlock extends Entity {
    public enum Kind {
        LAVA(0xFF6A00, 2.6F, 7.0F, 0.75F, 4.0F),
        STONE(0xA0A0A0, 2.2F, 10.0F, 0.95F, 5.0F),
        MOON(0xBFD8FF, 3.2F, 7.0F, 0.6F, 8.0F),
        SUN(0xFFC21F, 4.2F, 9.0F, 0.5F, 9.0F);

        public final int color;
        public final float radius, damage, speed, arc;

        Kind(int color, float radius, float damage, float speed, float arc) {
            this.color = color;
            this.radius = radius;
            this.damage = damage;
            this.speed = speed;
            this.arc = arc;
        }
    }

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(CelestialBlock.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(CelestialBlock.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(CelestialBlock.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> STATE_AGE = SynchedEntityData.defineId(CelestialBlock.class, EntityDataSerializers.INT);
    public static final int CHARGE = 0, FLY = 1, POOL = 2;
    public static final int POOL_TICKS = 90;

    @Nullable
    private LivingEntity owner;
    private Vec3 target = Vec3.ZERO, start = Vec3.ZERO;
    private int charge, index, count, flyTicks, stateAge;
    private float scale = 1.0F;

    public CelestialBlock(EntityType<? extends CelestialBlock> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /**
     * {@code charge}: ticks que gira sobre el lanzador antes de salir; {@code index}/{@code count}: lugar en el circulo.
     */
    public static CelestialBlock launch(ServerLevel level, LivingEntity owner, Kind kind, Vec3 target, int charge, int index, int count, float size) {
        CelestialBlock b = ModEntities.CELESTIAL_BLOCK.get().create(level);
        if (b == null) return null;
        b.owner = owner;
        b.target = target;
        b.charge = charge;
        b.index = index;
        b.count = Math.max(1, count);
        b.scale = size;
        b.entityData.set(KIND, kind.ordinal());
        b.entityData.set(SIZE, size);
        Vec3 p = b.orbitPos(0);
        b.moveTo(p.x, p.y, p.z, 0, 0);
        level.addFreshEntity(b);
        level.playSound(null, p.x, p.y, p.z, kind == Kind.SUN ? SoundEvents.BLAZE_SHOOT : kind == Kind.MOON
                ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.STONE_PLACE, SoundSource.HOSTILE, 1.2F, 0.6F);
        return b;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(KIND, 0);
        entityData.define(STATE, CHARGE);
        entityData.define(SIZE, 1.0F);
        entityData.define(STATE_AGE, 0);
    }

    public Kind getKind() {
        return Kind.values()[Mth.clamp(entityData.get(KIND), 0, Kind.values().length - 1)];
    }

    public int getState() {
        return entityData.get(STATE);
    }

    public float getSize() {
        return entityData.get(SIZE);
    }

    /** Edad del estado actual (para que el charco se desvanezca en el cliente). */
    public int getStateAge() {
        return entityData.get(STATE_AGE);
    }

    private Vec3 orbitPos(float t) {
        if (owner == null) return position();
        double a = index * Math.PI * 2 / count + t * 0.09D;
        double r = 1.6D + count * 0.25D;
        return new Vec3(owner.getX() + Math.cos(a) * r, owner.getY() + owner.getBbHeight() + 1.4D + Math.sin(t * 0.2D + index) * 0.3D,
                owner.getZ() + Math.sin(a) * r);
    }

    private int travelTicks() {
        double d = start.distanceTo(target);
        return Math.max(12, (int) (d / getKind().speed));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientParticles();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        int state = getState();
        stateAge++;
        if (stateAge % 5 == 0) entityData.set(STATE_AGE, stateAge);
        if (state == CHARGE) {
            if (owner == null || !owner.isAlive()) {
                discard();
                return;
            }
            Vec3 p = orbitPos(tickCount);
            setPos(p.x, p.y, p.z);
            if (tickCount >= charge) {
                start = position();
                flyTicks = 0;
                setState(FLY);
                RuneCircle.spawn(level, target.x, target.y + 0.03D, target.z, getKind().radius * scale, getKind().color, travelTicks() + 4);
            }
        } else if (state == FLY) {
            int total = travelTicks();
            flyTicks++;
            float t = Math.min(1.0F, flyTicks / (float) total);
            Vec3 p = start.lerp(target, t).add(0, getKind().arc * 4 * t * (1 - t), 0);
            setPos(p.x, p.y, p.z);
            boolean hitPlayer = !level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.4D * scale), CelestialBlock::targetable).isEmpty();
            if (t >= 1.0F || (hitPlayer && t > 0.3F)) impact(level);
        } else if (state == POOL) {
            if (stateAge % 10 == 0) {
                for (Player p : near(level, 2.2D * scale)) {
                    if (p.getY() - getY() > 1.2D) continue;
                    p.hurt(damageSources().lava(), 2.0F);
                    p.setSecondsOnFire(4);
                }
            }
            if (stateAge % 3 == 0) {
                com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, getX(), getY() + 0.1D, getZ(), 1, scale, 0.05D, scale, 0.0D);
            }
            if (stateAge > POOL_TICKS) discard();
        }
    }

    private void setState(int s) {
        entityData.set(STATE, s);
        stateAge = 0;
        entityData.set(STATE_AGE, 0);
    }

    private static boolean targetable(Player p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    private List<Player> near(ServerLevel level, double r) {
        return level.getEntitiesOfClass(Player.class, new AABB(position(), position()).inflate(r, 2.5D, r),
                p -> targetable(p) && p.distanceToSqr(getX(), p.getY(), getZ()) <= r * r);
    }

    private void impact(ServerLevel level) {
        Kind kind = getKind();
        Vec3 c = position();
        float r = kind.radius * scale;
        for (Player p : near(level, r)) {
            double d = Math.sqrt(p.distanceToSqr(c.x, p.getY(), c.z));
            float dmg = kind.damage * (float) Math.max(0.5D, 1.0D - d / (r * 2)) * (0.6F + 0.4F * scale);
            p.invulnerableTime = 0;
            p.hurt(source(kind), dmg);
            Vec3 push = p.position().subtract(c).multiply(1, 0, 1).normalize();
            switch (kind) {
                case LAVA -> p.setSecondsOnFire(6);
                case STONE -> p.push(push.x * 1.4D, 0.6D, push.z * 1.4D);
                case MOON -> {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1));
                    p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 18, 1));
                }
                case SUN -> {
                    p.setSecondsOnFire(8);
                    p.push(push.x * 0.8D, 0.45D, push.z * 0.8D);
                }
            }
            p.hurtMarked = true;
        }
        switch (kind) {
            case LAVA -> {
                com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, c.x, c.y + 0.3D, c.z, 30, r * 0.4D, 0.3D, r * 0.4D, 0.0D);
                com.zombicity.fx.Particles.send(level, ParticleTypes.FLAME, c.x, c.y + 0.3D, c.z, 40, r * 0.4D, 0.4D, r * 0.4D, 0.05D);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 1.5F, 0.6F);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.8F, 1.2F);
                setPos(c.x, Math.floor(c.y) + 0.02D, c.z);
                setState(POOL);
                return;
            }
            case STONE -> {
                com.zombicity.fx.Particles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), c.x, c.y + 0.5D, c.z, 80, r * 0.4D, 0.4D, r * 0.4D, 0.2D);
                com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION, c.x, c.y + 0.5D, c.z, 2, 0.5D, 0.2D, 0.5D, 0);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.0F, 0.6F);
            }
            case MOON -> {
                com.zombicity.fx.Particles.send(level, ParticleTypes.END_ROD, c.x, c.y + 0.5D, c.z, 60, r * 0.3D, 0.5D, r * 0.3D, 0.15D);
                com.zombicity.fx.Particles.send(level, new DustParticleOptions(new Vector3f(0.75F, 0.85F, 1.0F), 2.5F), c.x, c.y + 0.4D, c.z, 60, r * 0.45D, 0.3D, r * 0.45D, 0);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2.0F, 1.5F);
            }
            case SUN -> {
                com.zombicity.fx.Particles.send(level, ParticleTypes.FLASH, c.x, c.y + 1.0D, c.z, 1, 0, 0, 0, 0);
                com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5D, c.z, 1, 0, 0, 0, 0);
                com.zombicity.fx.Particles.send(level, ParticleTypes.FLAME, c.x, c.y + 0.5D, c.z, 120, r * 0.4D, 0.6D, r * 0.4D, 0.2D);
                com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, c.x, c.y + 0.5D, c.z, 25, r * 0.3D, 0.3D, r * 0.3D, 0);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.5F, 0.5F);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 2.0F, 0.5F);
            }
        }
        discard();
    }

    private DamageSource source(Kind kind) {
        LivingEntity o = owner;
        return switch (kind) {
            case LAVA -> damageSources().lava();
            case STONE -> o != null ? damageSources().mobProjectile(this, o) : damageSources().fallingBlock(this);
            case MOON -> damageSources().indirectMagic(this, o);
            case SUN -> damageSources().explosion(this, o);
        };
    }

    private void clientParticles() {
        int state = getState();
        if (state == POOL) {
            if (random.nextInt(4) == 0) level().addParticle(ParticleTypes.LAVA, getX() + (random.nextDouble() - 0.5D) * 3, getY(), getZ() + (random.nextDouble() - 0.5D) * 3, 0, 0, 0);
            return;
        }
        if (state != FLY) return;
        switch (getKind()) {
            case LAVA -> {
                level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
                level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 0, 0.02D, 0);
            }
            case STONE -> level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY(), getZ(), 0, 0.01D, 0);
            case MOON -> level().addParticle(ParticleTypes.END_ROD, getX() + (random.nextDouble() - 0.5D), getY(), getZ() + (random.nextDouble() - 0.5D), 0, 0, 0);
            case SUN -> {
                for (int i = 0; i < 2; i++) level().addParticle(ParticleTypes.FLAME, getX() + (random.nextDouble() - 0.5D) * 2, getY() + (random.nextDouble() - 0.5D) * 2, getZ() + (random.nextDouble() - 0.5D) * 2, 0, 0, 0);
            }
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 128 * 128;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
