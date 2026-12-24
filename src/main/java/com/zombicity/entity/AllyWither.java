package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Wither aliado (Espada del Wither): un wither chiquito que dura 20 segundos, sigue a quien lo invoco
 * y le dispara calaveras a los monstruos. No rompe bloques, no explota, no tiene barra de jefe,
 * no suelta estrella del Nether y los jugadores no lo pueden lastimar.
 */
public class AllyWither extends WitherBoss {
    public static final int LIFETIME = 400;
    private static final int[] HEAD_COOLDOWN = {0, 26, 34};

    @Nullable private UUID owner;
    private final int[] nextShot = new int[3];

    public AllyWither(EntityType<? extends AllyWither> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAllyAttributes() {
        return WitherBoss.createAttributes().add(Attributes.MAX_HEALTH, 60.0D).add(Attributes.FOLLOW_RANGE, 24.0D).add(Attributes.ARMOR, 6.0D);
    }

    public static void summon(Level level, Player player, int index) {
        AllyWither wither = ModEntities.ALLY_WITHER.get().create(level);
        if (wither == null) return;
        float yaw = player.getYRot() + (index == 0 ? -60 : 60);
        Vec3 off = Vec3.directionFromRotation(0, yaw).scale(2.2D);
        wither.moveTo(player.getX() + off.x, player.getY() + 1.2D, player.getZ() + off.z, player.getYRot(), 0);
        wither.owner = player.getUUID();
        wither.setHealth(wither.getMaxHealth());
        level.addFreshEntity(wither);
        if (level instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, wither.getX(), wither.getY() + 0.8D, wither.getZ(), 20, 0.3D, 0.5D, 0.3D, 0.03D);
            com.zombicity.fx.Particles.send(server, ParticleTypes.LARGE_SMOKE, wither.getX(), wither.getY() + 0.5D, wither.getZ(), 8, 0.3D, 0.4D, 0.3D, 0.01D);
        }
    }

    @Nullable
    public Player getOwner() {
        return owner == null ? null : level().getPlayerByUUID(owner);
    }

    public boolean isOwnedBy(Entity e) {
        return owner != null && e != null && owner.equals(e.getUUID());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0D, 30, 20.0F));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 0, false, false,
                e -> RiftSwordItem.isFoe(e, getOwner())));
    }

    @Override
    protected void customServerAiStep() {
        if (tickCount >= LIFETIME || owner == null) {
            vanish();
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && !RiftSwordItem.isFoe(target, getOwner())) {
            setTarget(null);
            target = null;
        }
        Player ownerPlayer = getOwner();
        // La cabeza del centro mira al objetivo (y el wither vuela hacia el); si no hay, sigue al dueno
        setAlternativeTarget(0, target != null ? target.getId() : ownerPlayer != null ? ownerPlayer.getId() : 0);
        // El wither normal flota 5 bloques arriba de su objetivo: estos vuelan bajito, a la altura de la pelea
        Entity followed = target != null ? target : ownerPlayer;
        if (followed != null) {
            double over = getY() - (followed.getY() + followed.getBbHeight() + 0.6D);
            Vec3 v = getDeltaMovement();
            if (over > 0.3D) setDeltaMovement(v.x, Math.min(v.y, -0.12D - over * 0.05D), v.z);
        }
        if (ownerPlayer != null && distanceToSqr(ownerPlayer) > 40 * 40) {
            moveTo(ownerPlayer.getX(), ownerPlayer.getY() + 2, ownerPlayer.getZ(), getYRot(), getXRot());
        }
        // Las cabezas de los lados buscan sus propios monstruos
        List<Mob> foes = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(16.0D, 8.0D, 16.0D),
                e -> RiftSwordItem.isFoe(e, ownerPlayer) && hasLineOfSight(e));
        for (int head = 1; head < 3; head++) {
            if (foes.isEmpty()) {
                setAlternativeTarget(head, 0);
                continue;
            }
            Mob foe = foes.get((head - 1) % foes.size());
            setAlternativeTarget(head, foe.getId());
            if (tickCount >= nextShot[head]) {
                shoot(head, foe);
                nextShot[head] = tickCount + HEAD_COOLDOWN[head] + random.nextInt(10);
            }
        }
        if (tickCount % 10 == 0 && level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.SMOKE, getX(), getY() + 1.0D, getZ(), 2, 0.2D, 0.3D, 0.2D, 0.0D);
        }
    }

    private void vanish() {
        if (level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, getX(), getY() + 0.8D, getZ(), 20, 0.4D, 0.6D, 0.4D, 0.05D);
            com.zombicity.fx.Particles.send(server, ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8D, getZ(), 15, 0.3D, 0.5D, 0.3D, 0.02D);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_HURT, SoundSource.NEUTRAL, 0.5F, 1.8F);
        }
        discard();
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        shoot(0, target);
    }

    /** Dispara una calavera aliada desde una cabeza (0 centro, 1 y 2 a los lados). Es un wither a escala 1/2. */
    private void shoot(int head, LivingEntity target) {
        double side = head == 0 ? 0 : (head == 1 ? -0.65D : 0.65D);
        float rot = (yBodyRot + 180.0F) * Mth.DEG_TO_RAD;
        double hx = getX() + Mth.cos(rot) * side;
        double hy = getY() + (head == 0 ? 1.5D : 1.1D);
        double hz = getZ() + Mth.sin(rot) * side;
        AllySkull skull = ModEntities.ALLY_SKULL.get().create(level());
        if (skull == null) return;
        skull.setup(this, hx, hy, hz, target.getX() - hx, target.getY(0.5D) - hy, target.getZ() - hz);
        level().addFreshEntity(skull);
        if (!isSilent()) level().levelEvent(null, 1024, blockPosition(), 0);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker instanceof Player || attacker instanceof AllyWither || isOwnedBy(attacker)) return false;
        return super.hurt(source, amount);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {}

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {}

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {}

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("AllyOwner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // No se guardan con el mundo (noSave): esto solo sirve para /summon con datos
        if (tag.hasUUID("AllyOwner")) owner = tag.getUUID("AllyOwner");
    }
}
