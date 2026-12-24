package com.zombicity.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Lobo fantasma de la Runa de los Lobos: un lobo azul domado que pelea a tu lado y se desvanece a los 20 s.
 * Ataca a los monstruos que veas, a quien te pegue y a quien tu le pegues. No se puede sentar, criar ni lastimar.
 */
public class SpectralWolf extends Wolf {
    public static final int LIFETIME = 400;
    public static final double HEALTH = 30.0D, DAMAGE = 6.0D;

    public SpectralWolf(EntityType<? extends Wolf> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.ATTACK_DAMAGE, DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, 0.4D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    public static SpectralWolf summon(ServerLevel level, Player owner, double x, double y, double z) {
        SpectralWolf wolf = com.zombicity.ModEntities.SPECTRAL_WOLF.get().create(level);
        if (wolf == null) return null;
        wolf.moveTo(x, y, z, owner.getYRot(), 0);
        // En un pasillo estrecho no cabe al lado: aparece donde esta el jugador (y no se ahoga en la pared)
        if (!level.noCollision(wolf) || level.getBlockState(wolf.blockPosition().below()).isAir()) {
            wolf.moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), 0);
        }
        // (sin tame(): eso daria el logro de domar un animal)
        wolf.setTame(true);
        wolf.setOwnerUUID(owner.getUUID());
        wolf.setOrderedToSit(false);
        wolf.setHealth(wolf.getMaxHealth());
        level.addFreshEntity(wolf);
        com.zombicity.fx.Particles.send(level, ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.4D, z, 20, 0.3D, 0.3D, 0.3D, 0.05D);
        com.zombicity.fx.Particles.send(level, ParticleTypes.SCULK_SOUL, x, y + 0.4D, z, 6, 0.3D, 0.2D, 0.3D, 0.02D);
        return wolf;
    }

    /** Al domarlo, el lobo normal se pone 20 de vida y 4 de dano: el fantasma se queda con los suyos. */
    @Override
    public void setTame(boolean tame) {
        super.setTame(tame);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(DAMAGE);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // Ademas de defender a su dueno, va solo por los monstruos cercanos
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                e -> e instanceof Enemy && com.zombicity.item.sword.RiftSwordItem.isFoe(e, getOwner())
                        // los neutrales tranquilos (piglins zombi, endermans) no: se enojaria toda la horda
                        && !(e instanceof net.minecraft.world.entity.NeutralMob n && !n.isAngry())));
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return !(target instanceof Player) && !(target instanceof Wolf w && w.isTame()) && super.wantsToAttack(target, owner);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount % 3 == 0) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL_FIRE_FLAME, getRandomX(0.5D), getY() + random.nextDouble() * 0.6D, getRandomZ(0.5D), 1, 0, 0.02D, 0, 0.0D);
        }
        LivingEntity owner = getOwner();
        if (tickCount > LIFETIME || owner == null || !owner.isAlive() || owner.level() != level()) vanish(server);
    }

    public void vanish(ServerLevel server) {
        com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, getX(), getY(0.5D), getZ(), 14, 0.3D, 0.3D, 0.3D, 0.04D);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.WOLF_WHINE, SoundSource.NEUTRAL, 0.6F, 1.5F);
        discard();
    }

    /** Los jugadores no le hacen dano (ni por accidente con la espada o un rayo de area). */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) return false;
        return super.hurt(source, amount);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY(0.5D), target.getZ(), 6, 0.2D, 0.3D, 0.2D, 0.02D);
        }
        return hit;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean canBreed() {
        return false;
    }

    @Nullable
    @Override
    public Wolf getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
