package com.zombicity.entity;

import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * Soldado de sombra de la runa "Levantate": sale del piso y pelea por su dueno hasta que se le acaba el tiempo.
 * El caballero (nivel 10) es mas grande, con armadura y espada de netherita.
 */
public class ShadowSoldier extends Zombie implements Ally {
    private static final EntityDataAccessor<Boolean> KNIGHT = SynchedEntityData.defineId(ShadowSoldier.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions SHADOW = new DustParticleOptions(new Vector3f(0.2F, 0.3F, 1.0F), 1.0F);
    @Nullable
    private UUID owner;
    private int lifetime = 400;

    public ShadowSoldier(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 20.0D).add(Attributes.MOVEMENT_SPEED, 0.33D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D).add(Attributes.FOLLOW_RANGE, 32.0D).add(Attributes.ARMOR, 4.0D)
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0D);
    }

    public void setup(Player player, float health, float damage, int lifetime, boolean knight) {
        owner = player.getUUID();
        this.lifetime = lifetime;
        entityData.set(KNIGHT, knight);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(knight ? health * 2 : health);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(knight ? damage * 1.6F : damage);
        setHealth(getMaxHealth());
        var sword = new net.minecraft.world.item.ItemStack(knight ? net.minecraft.world.item.Items.NETHERITE_SWORD : net.minecraft.world.item.Items.IRON_SWORD);
        setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, sword);
        if (knight) {
            setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_HELMET));
            setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE));
        }
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) setDropChance(slot, 0.0F);
    }

    public boolean isKnight() {
        return entityData.get(KNIGHT);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(KNIGHT, false);
    }

    @Override
    @Nullable
    public Player getOwner() {
        return owner == null ? null : level().getPlayerByUUID(owner);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2D, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class, Ally.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, false, false,
                e -> RiftSwordItem.isFoe(e, getOwner()) && !(e instanceof net.minecraft.world.entity.NeutralMob n && !n.isAngry())));
    }

    @Override
    protected void populateDefaultEquipmentSlots(net.minecraft.util.RandomSource random, DifficultyInstance difficulty) {}

    @Override
    public boolean canPickUpLoot() {
        return false;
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
    public void setTarget(@Nullable LivingEntity target) {
        if (target instanceof Player || target instanceof Ally) return;
        super.setTarget(target);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (random.nextInt(2) == 0) level().addParticle(SHADOW, getRandomX(0.5D), getRandomY(), getRandomZ(0.5D), 0, 0.02D, 0);
            return;
        }
        Player p = getOwner();
        if (tickCount > lifetime || p == null || !p.isAlive() || p.level() != level()) {
            vanish();
            return;
        }
        if (getTarget() == null && distanceToSqr(p) > 16) getNavigation().moveTo(p, 1.2D);
        if (distanceToSqr(p) > 40 * 40) teleportTo(p.getX(), p.getY(), p.getZ());
    }

    public void vanish() {
        if (level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, SHADOW, getX(), getY(0.5D), getZ(), 25, 0.3D, 0.6D, 0.3D, 0);
            com.zombicity.fx.Particles.send(server, ParticleTypes.LARGE_SMOKE, getX(), getY(0.5D), getZ(), 8, 0.3D, 0.6D, 0.3D, 0.02D);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.0F, 0.7F);
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player || source.getEntity() instanceof Ally) return false;
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        boolean ok = super.doHurtTarget(target);
        if (ok && level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, SHADOW, target.getX(), target.getY(0.5D), target.getZ(), 8, 0.2D, 0.3D, 0.2D, 0);
        }
        return ok;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
