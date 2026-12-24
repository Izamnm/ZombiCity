package com.zombicity.entity;

import com.zombicity.tower.TowerManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Zombi nigromante. Cuando ve a un jugador se detiene, levanta los brazos y, tras un momento,
 * invoca zombis que salen del piso como por magia (ver {@link SummonRise}).
 * Si muere, sus invocados se deshacen con el.
 */
public class NecromancerZombie extends Zombie implements Caster {
    public static final int COLOR = 0x9B4DFF;
    private static final EntityDataAccessor<Boolean> CASTING = SynchedEntityData.defineId(NecromancerZombie.class, EntityDataSerializers.BOOLEAN);
    /** Ticks que tarda en invocar (se ve venir: circulos en el piso). */
    public static final int CAST_TICKS = 30;
    /** Invocados vivos como maximo a la vez. */
    public static final int MAX_SUMMONS = 4;

    private final List<UUID> summons = new ArrayList<>();
    private int nextSummonTick = 40;

    public NecromancerZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 24.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.21D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D);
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

    void setCasting(boolean casting) {
        entityData.set(CASTING, casting);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new SummonGoal());
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    // ------------------------------------------------------------------ invocados

    public List<UUID> getSummons() {
        return summons;
    }

    public int livingSummons() {
        if (!(level() instanceof ServerLevel server)) return 0;
        summons.removeIf(id -> {
            Entity e = server.getEntity(id);
            return e == null || !e.isAlive();
        });
        return summons.size();
    }

    /** Cuantos invoca de una vez: 2, o 3 en lo alto de la torre. */
    public int summonsPerCast() {
        int floor = getPersistentData().getInt(TowerManager.TAG_FLOOR);
        return floor >= 40 ? 3 : 2;
    }

    /** Elige donde van a salir: alrededor del objetivo (o de el mismo), en piso firme y libre. */
    public List<BlockPos> pickSpots(int count) {
        List<BlockPos> spots = new ArrayList<>();
        LivingEntity target = getTarget();
        Entity center = target != null ? target : this;
        RandomSource random = getRandom();
        for (int attempt = 0; attempt < count * 12 && spots.size() < count; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 2.0D + random.nextDouble() * 2.5D;
            int x = Mth.floor(center.getX() + Math.cos(angle) * dist);
            int z = Mth.floor(center.getZ() + Math.sin(angle) * dist);
            BlockPos spot = findGround(new BlockPos(x, center.getBlockY(), z));
            if (spot != null && !spots.contains(spot)) spots.add(spot);
        }
        return spots;
    }

    private BlockPos findGround(BlockPos start) {
        Level level = level();
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos pos = start.above(dy);
            BlockPos below = pos.below();
            if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return pos;
        }
        return null;
    }

    /** Invoca ya mismo (lo usa el hechizo al terminar; tambien las pruebas). Devuelve cuantos salieron. */
    public int performSummon() {
        int room = MAX_SUMMONS - livingSummons();
        return summonAt(pickSpots(Math.min(room, summonsPerCast())));
    }

    int summonAt(List<BlockPos> spots) {
        if (!(level() instanceof ServerLevel server)) return 0;
        int room = MAX_SUMMONS - livingSummons();
        int made = 0;
        for (BlockPos spot : spots) {
            if (made >= room) break;
            Zombie zombie = (random.nextInt(4) == 0 ? EntityType.HUSK : EntityType.ZOMBIE).create(server);
            if (zombie == null) continue;
            zombie.moveTo(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
            zombie.finalizeSpawn(server, server.getCurrentDifficultyAt(spot), MobSpawnType.MOB_SUMMONED, null, null);
            if (zombie.isBaby()) zombie.setBaby(false);
            if (zombie.getVehicle() != null) {
                Entity vehicle = zombie.getVehicle();
                zombie.stopRiding();
                vehicle.discard();
            }
            zombie.setCanPickUpLoot(false);
            AttributeInstance reinforce = zombie.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
            if (reinforce != null) reinforce.setBaseValue(0.0D);
            zombie.getPersistentData().putUUID(SummonRise.TAG_SUMMONER, getUUID());
            TowerManager.addSummonToWave(server, this, zombie);
            SummonRise.start(zombie, spot.getY());
            server.addFreshEntity(zombie);
            summons.add(zombie.getUUID());
            made++;
        }
        if (made > 0) {
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.0F, 0.7F);
        }
        return made;
    }

    /** Cuando muere el nigromante, sus invocados se deshacen. */
    public void dispelSummons() {
        if (!(level() instanceof ServerLevel server)) return;
        for (UUID id : summons) {
            Entity e = server.getEntity(id);
            if (e instanceof LivingEntity living && living.isAlive()) {
                com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, e.getX(), e.getY(0.5D), e.getZ(), 15, 0.3D, 0.6D, 0.3D, 0.03D);
                com.zombicity.fx.Particles.send(server, ParticleTypes.LARGE_SMOKE, e.getX(), e.getY(0.5D), e.getZ(), 10, 0.3D, 0.6D, 0.3D, 0.02D);
                living.kill();
            }
        }
        summons.clear();
    }

    // ------------------------------------------------------------------ guardar

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag list = new ListTag();
        for (UUID id : summons) list.add(NbtUtils.createUUID(id));
        tag.put("Summons", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        summons.clear();
        for (Tag t : tag.getList("Summons", Tag.TAG_INT_ARRAY)) summons.add(NbtUtils.loadUUID(t));
    }

    // ------------------------------------------------------------------ particulas del hechizo (cliente)

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && isCasting()) {
            float body = yBodyRot * Mth.DEG_TO_RAD + Mth.cos(tickCount * 0.6662F) * 0.25F;
            float cos = Mth.cos(body), sin = Mth.sin(body);
            for (int side = -1; side <= 1; side += 2) {
                level().addParticle(ParticleTypes.ENTITY_EFFECT,
                        getX() + cos * 0.6D * side, getY() + 2.2D, getZ() + sin * 0.6D * side, 0.35D, 0.1D, 0.55D);
            }
            if (random.nextInt(3) == 0) {
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getRandomX(0.6D), getY() + random.nextDouble() * 2.0D, getRandomZ(0.6D), 0.0D, 0.03D, 0.0D);
            }
        }
    }

    // ------------------------------------------------------------------ IA

    /** Se para, levanta los brazos, marca el piso con circulos y al final salen los zombis. */
    class SummonGoal extends Goal {
        private int castLeft;
        private List<BlockPos> spots = List.of();

        SummonGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && tickCount >= nextSummonTick
                    && distanceToSqr(target) < 24.0D * 24.0D && hasLineOfSight(target)
                    && livingSummons() < MAX_SUMMONS;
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
            spots = pickSpots(Math.min(MAX_SUMMONS - livingSummons(), summonsPerCast()));
            getNavigation().stop();
            setCasting(true);
            playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.0F, 0.8F);
            if (level() instanceof ServerLevel server) {
                // Circulos magicos en 3D: uno a sus pies y uno donde va a salir cada zombi
                RuneCircle.spawn(server, getX(), getY(), getZ(), 1.3F, COLOR, CAST_TICKS + 6);
                for (BlockPos spot : spots) RuneCircle.spawn(server, spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, 0.9F, COLOR, CAST_TICKS + 12);
            }
        }

        @Override
        public void tick() {
            castLeft--;
            LivingEntity target = getTarget();
            if (target != null) getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (level() instanceof ServerLevel server && castLeft % 3 == 0) {
                for (BlockPos spot : spots) SummonRise.circle(server, spot.getX() + 0.5D, spot.getY() + 0.05D, spot.getZ() + 0.5D, 0.9D, false);
            }
            if (castLeft == 0) summonAt(spots);
        }

        @Override
        public void stop() {
            setCasting(false);
            spots = List.of();
            // Siguiente hechizo en 10-13 segundos
            nextSummonTick = tickCount + 200 + random.nextInt(60);
        }
    }
}
