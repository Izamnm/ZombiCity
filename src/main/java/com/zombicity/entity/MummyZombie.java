package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.tower.TowerManager;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Zombi momia: lenta y dura. Cuando te ve levanta los brazos, se arma un circulo de arena a sus pies
 * y salen murcielagos malditos de sus vendas que te persiguen y te muerden ({@link CurseBat}).
 * Su golpe te debilita. Si muere, sus murcielagos se deshacen.
 */
public class MummyZombie extends Zombie implements Caster {
    private static final EntityDataAccessor<Boolean> CASTING = SynchedEntityData.defineId(MummyZombie.class, EntityDataSerializers.BOOLEAN);
    public static final int CAST_TICKS = 24;
    public static final int MAX_BATS = 6;
    public static final int COLOR = 0xE8C27A;

    private final List<UUID> bats = new ArrayList<>();
    private int nextCastTick = 30;

    public MummyZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 28.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.2D)
                .add(Attributes.ATTACK_DAMAGE, 3.5D)
                .add(Attributes.ARMOR, 3.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CASTING, false);
    }

    @Override
    public boolean isCasting() {
        return entityData.get(CASTING);
    }

    @Override
    public int spellColor() {
        return COLOR;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new BatGoal());
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0), this);
        }
        return hit;
    }

    public int livingBats() {
        if (!(level() instanceof ServerLevel server)) return 0;
        bats.removeIf(id -> {
            Entity e = server.getEntity(id);
            return e == null || !e.isAlive();
        });
        return bats.size();
    }

    /** 3 murcielagos por hechizo (4 desde el piso 40). */
    public int batsPerCast() {
        return getPersistentData().getInt(TowerManager.TAG_FLOOR) >= 40 ? 4 : 3;
    }

    /** Suelta los murcielagos ya mismo (lo usa el hechizo; tambien las pruebas). */
    public int releaseBats() {
        if (!(level() instanceof ServerLevel server)) return 0;
        int n = Math.min(batsPerCast(), MAX_BATS - livingBats());
        for (int i = 0; i < n; i++) {
            CurseBat bat = ModEntities.CURSE_BAT.get().create(server);
            if (bat == null) continue;
            float a = random.nextFloat() * Mth.TWO_PI;
            bat.moveTo(getX() + Mth.cos(a) * 0.5D, getY() + 1.3D + random.nextDouble() * 0.4D, getZ() + Mth.sin(a) * 0.5D, a * Mth.RAD_TO_DEG, 0);
            bat.setDeltaMovement(Mth.cos(a) * 0.4D, 0.25D, Mth.sin(a) * 0.4D);
            bat.setup(this, getTarget());
            server.addFreshEntity(bat);
            bats.add(bat.getUUID());
        }
        if (n > 0) {
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.HOSTILE, 1.2F, 0.6F);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.HUSK_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.5F);
            com.zombicity.fx.Particles.send(server, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()),
                    getX(), getY(1.0D), getZ(), 30, 0.4D, 0.4D, 0.4D, 0.1D);
            com.zombicity.fx.Particles.send(server, ParticleTypes.LARGE_SMOKE, getX(), getY(1.0D), getZ(), 8, 0.3D, 0.3D, 0.3D, 0.01D);
        }
        return n;
    }

    public void dispelBats() {
        if (!(level() instanceof ServerLevel server)) return;
        for (UUID id : bats) {
            Entity e = server.getEntity(id);
            if (e instanceof CurseBat bat && bat.isAlive()) {
                com.zombicity.fx.Particles.send(server, ParticleTypes.POOF, e.getX(), e.getY(0.5D), e.getZ(), 6, 0.15D, 0.15D, 0.15D, 0.02D);
                bat.discard();
            }
        }
        bats.clear();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            // Arena que se le cae de las vendas
            if (random.nextInt(isCasting() ? 1 : 8) == 0) {
                level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                        getRandomX(0.5D), getY() + random.nextDouble() * 1.8D, getRandomZ(0.5D), 0, 0, 0);
            }
        }
    }

    /** Se para, levanta los brazos sobre un circulo de arena y suelta los murcielagos. */
    class BatGoal extends Goal {
        private int castLeft;

        BatGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && tickCount >= nextCastTick
                    && distanceToSqr(target) < 20.0D * 20.0D && hasLineOfSight(target) && livingBats() < MAX_BATS;
        }

        @Override
        public boolean canContinueToUse() {
            return castLeft > 0 && isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            castLeft = CAST_TICKS;
            getNavigation().stop();
            entityData.set(CASTING, true);
            playSound(SoundEvents.HUSK_AMBIENT, 1.2F, 0.4F);
            if (level() instanceof ServerLevel server) RuneCircle.spawn(server, getX(), getY(), getZ(), 1.4F, COLOR, CAST_TICKS + 8);
        }

        @Override
        public void tick() {
            castLeft--;
            LivingEntity target = getTarget();
            if (target != null) getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (castLeft == 0) releaseBats();
        }

        @Override
        public void stop() {
            entityData.set(CASTING, false);
            nextCastTick = tickCount + 160 + random.nextInt(60);
        }
    }
}
