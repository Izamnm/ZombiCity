package com.zombicity.entity;

import com.zombicity.entity.boss.GrietaBoss;
import com.zombicity.entity.boss.SoulPylon;
import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Necrofago de la Sombra: lo invoca el Filo de la Sombra. Corre hacia los monstruos y los mata al tocarlos,
 * pero se deshace a los 12 segundos o despues de matar a 3. A los jefes y cristales solo les pega 15.
 */
public class ShadeGhoul extends Zombie implements Ally {
    public static final int LIFETIME = 240;
    public static final int MAX_KILLS = 3;
    public static final float BOSS_DAMAGE = 15.0F;
    private static final DustParticleOptions SHADOW = new DustParticleOptions(new Vector3f(0.6F, 0.0F, 0.9F), 1.0F);
    @Nullable
    private UUID owner;
    private int kills;
    private int touchCooldown;

    public ShadeGhoul(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 20.0D).add(Attributes.MOVEMENT_SPEED, 0.38D)
                .add(Attributes.FOLLOW_RANGE, 32.0D).add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0D);
    }

    public void setOwner(Player player) {
        owner = player.getUUID();
    }

    @Nullable
    public Player getOwner() {
        return owner == null ? null : level().getPlayerByUUID(owner);
    }

    public int getKills() {
        return kills;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2D, true));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 5, false, false, e -> RiftSwordItem.isFoe(e, getOwner())));
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    public void setBaby(boolean baby) {}

    @Override
    public boolean doHurtTarget(Entity target) {
        return touch(target);
    }

    /** Toca a un enemigo: lo mata (o 15 de dano si es un jefe o un cristal). */
    private boolean touch(Entity target) {
        if (!(target instanceof LivingEntity foe) || touchCooldown > 0 || !(level() instanceof ServerLevel server)) return false;
        Player p = getOwner();
        if (!RiftSwordItem.isFoe(foe, p) && !(foe instanceof SoulPylon)) return false;
        touchCooldown = 20;
        DamageSource src = p != null ? damageSources().indirectMagic(this, p) : damageSources().mobAttack(this);
        foe.invulnerableTime = 0;
        boolean big = foe instanceof GrietaBoss || foe instanceof MiniBoss || foe instanceof SoulPylon;
        foe.hurt(src, big ? BOSS_DAMAGE : Math.max(1000.0F, foe.getMaxHealth() * 4));
        com.zombicity.fx.Particles.send(server, SHADOW, foe.getX(), foe.getY(0.5D), foe.getZ(), 30, 0.4D, 0.6D, 0.4D, 0);
        com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, foe.getX(), foe.getY(0.5D), foe.getZ(), 8, 0.3D, 0.5D, 0.3D, 0.05D);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.PLAYERS, 1.0F, 1.4F);
        if (!foe.isAlive() && ++kills >= MAX_KILLS) vanish();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (random.nextInt(2) == 0) level().addParticle(SHADOW, getRandomX(0.5D), getRandomY(), getRandomZ(0.5D), 0, 0.02D, 0);
            return;
        }
        if (touchCooldown > 0) touchCooldown--;
        Player p = getOwner();
        if (tickCount > LIFETIME || p == null || !p.isAlive()) {
            vanish();
            return;
        }
        // Mata con solo tocar: cualquier enemigo que choque con el
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3D),
                e -> RiftSwordItem.isFoe(e, p) || e instanceof SoulPylon)) {
            if (touch(e)) break;
        }
        // Si no hay nadie a quien perseguir, sigue a su dueno
        if (getTarget() == null && distanceToSqr(p) > 16) getNavigation().moveTo(p, 1.2D);
        if (distanceToSqr(p) > 40 * 40) teleportTo(p.getX(), p.getY(), p.getZ());
    }

    public void vanish() {
        if (level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, SHADOW, getX(), getY(0.5D), getZ(), 25, 0.3D, 0.6D, 0.3D, 0);
            com.zombicity.fx.Particles.send(server, ParticleTypes.LARGE_SMOKE, getX(), getY(0.5D), getZ(), 10, 0.3D, 0.6D, 0.3D, 0.02D);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.5F, 0.8F);
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Los jugadores no le pegan
        if (source.getEntity() instanceof Player) return false;
        return super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }
}
