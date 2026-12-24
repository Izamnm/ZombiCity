package com.zombicity.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * Explorador del sello: en los pisos "Protege al explorador" se queda en el centro abriendo el sello mientras
 * los zombis van por el. Los jugadores (y sus aliados) no lo pueden lastimar. Si muere, el sello se rompe.
 */
public class SealKeeper extends PathfinderMob {
    public static final String TAG = "zombicity_keeper";

    public SealKeeper(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.ARMOR, 8.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    /** Ultimo golpe que recibio (para que se cure solo si lo dejan en paz). */
    private int lastHurtTick;

    /** Vida segun el piso y el equipo: 80 + 3 por piso, +50% por jugador de mas. Los zombis le hacen la mitad. */
    public void setup(int floor, int players) {
        getPersistentData().putBoolean(TAG, true);
        AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue((80.0D + floor * 3.0D) * (1.0D + 0.5D * Math.max(0, players - 1)));
        setHealth(getMaxHealth());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 12.0F, 1.0F));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker instanceof Player || attacker instanceof Ally || attacker instanceof AllyWither) return false;
        if (source.getDirectEntity() instanceof Projectile p && p.getOwner() instanceof Player) return false;
        // el sello lo protege: los zombis y los ataques le hacen la mitad
        boolean hurt = super.hurt(source, amount * 0.5F);
        if (hurt) lastHurtTick = tickCount;
        if (hurt && level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.DAMAGE_INDICATOR, getX(), getY(1.0D), getZ(), 3, 0.2D, 0.2D, 0.2D, 0.1D);
        }
        return hurt;
    }

    @Override
    public void tick() {
        super.tick();
        // si nadie lo toca 4 s, se cura 2% por segundo
        if (!level().isClientSide && isAlive() && tickCount - lastHurtTick > 80 && tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
            heal(getMaxHealth() * 0.02F);
        }
        if (level() instanceof ServerLevel server && isAlive() && tickCount % 4 == 0) {
            // Columna de luz: se ve desde todo el piso a quien hay que cuidar
            com.zombicity.fx.Particles.send(server, ParticleTypes.END_ROD, getX(), getY() + 2.4D + (tickCount % 20) * 0.15D, getZ(), 1, 0.05D, 0.1D, 0.05D, 0.0D);
            com.zombicity.fx.Particles.send(server, ParticleTypes.ENCHANT, getX(), getY(1.1D), getZ(), 4, 0.5D, 0.6D, 0.5D, 0.4D);
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_WORK_LIBRARIAN;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WANDERING_TRADER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WANDERING_TRADER_DEATH;
    }
}
