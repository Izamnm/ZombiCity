package com.zombicity.entity;

import com.zombicity.tower.Strikes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * Minijefes de los pisos 10, 20, 30, 40, 60, 70, 80 y 90: un zombi grande con UN ataque propio, avisado en el piso.
 * - Verdugo (10, 60): salta y cae con un golpe que levanta a todos en un circulo grande.
 * - Acechadora (20, 70): marca una linea hacia ti y la cruza de un tiron dejando sombras que cortan.
 * - Piromano (30, 80): lluvia de fuego, varios circulos alrededor de cada jugador que queman.
 * - Gelido (40, 90): ondas de hielo que salen de el una tras otra y te congelan.
 */
public class MiniBoss extends Zombie {
    public static final float SCALE = 1.55F;
    public static final String TAG = "zombicity_miniboss";
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(MiniBoss.class, EntityDataSerializers.INT);

    public enum Variant {
        EXECUTIONER("executioner", 0xC8202A, BossEvent.BossBarColor.RED),
        STALKER("stalker", 0x9B4DFF, BossEvent.BossBarColor.PURPLE),
        PYRO("pyro", 0xFF7A1A, BossEvent.BossBarColor.YELLOW),
        FROST("frost", 0x7FD8FF, BossEvent.BossBarColor.BLUE);

        public final String id;
        public final int color;
        public final BossEvent.BossBarColor bar;

        Variant(String id, int color, BossEvent.BossBarColor bar) {
            this.id = id;
            this.color = color;
            this.bar = bar;
        }

        public String key() {
            return "entity.zombicity.miniboss." + id;
        }

        public static Variant byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : EXECUTIONER;
        }

        /** 10 y 60 Verdugo, 20 y 70 Acechadora, 30 y 80 Piromano, 40 y 90 Gelido. */
        public static Variant forFloor(int floor) {
            return values()[((floor / 10) - 1) % 5 % 4];
        }
    }

    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
    private int attackCooldown = 80;
    private int casting;
    private Vec3 dashTarget;
    /** En la Grieta Corrupta (nivel 3+) ataca mas seguido. */
    private boolean enraged;

    public MiniBoss(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        xpReward = 40;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 120.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.ATTACK_DAMAGE, 7.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(VARIANT, 0);
    }

    public Variant variant() {
        return Variant.byId(entityData.get(VARIANT));
    }

    public void setVariant(Variant v) {
        entityData.set(VARIANT, v.ordinal());
        getPersistentData().putBoolean(TAG, true);
        setCustomName(Component.translatable(v.key()).withStyle(s -> s.withColor(v.color).withBold(true)));
        setCustomNameVisible(false);
        bar.setName(Component.translatable(v.key()));
        bar.setColor(v.bar);
    }

    public void setEnraged(boolean enraged) {
        this.enraged = enraged;
    }

    public void scaleHealth(double mult) {
        var hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(hp.getBaseValue() * mult);
        setHealth(getMaxHealth());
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
    public boolean isBaby() {
        return false;
    }

    @Override
    public void setBaby(boolean baby) {
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Zombie && !(source.getEntity() instanceof Ally)) return false;
        return super.hurt(source, amount);
    }

    // ------------------------------------------------------------------ barra

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    // ------------------------------------------------------------------ ataques

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        ServerLevel level = (ServerLevel) level();
        Variant v = variant();
        if (tickCount % 3 == 0) {
            int c = v.color;
            com.zombicity.fx.Particles.send(level, new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F), 1.4F),
                    getX(), getY(0.6D), getZ(), 2, 0.5D, 0.7D, 0.5D, 0.0D);
        }
        if (casting > 0) {
            casting--;
            tickCast(level, v);
            return;
        }
        if (attackCooldown > 0) {
            attackCooldown--;
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || distanceToSqr(target) > 30 * 30) return;
        startCast(level, v, target);
        attackCooldown = (enraged ? 70 : 120) + random.nextInt(40);
    }

    private float strikeDamage() {
        return (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.9D);
    }

    private List<Player> targets() {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(30, 10, 30), p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
    }

    private void startCast(ServerLevel level, Variant v, LivingEntity target) {
        switch (v) {
            case EXECUTIONER -> {
                // Salta hacia el objetivo; donde va a caer sale el circulo
                Vec3 land = target.position();
                Strikes.add(level, land, 4.5F, 24, strikeDamage() * 1.3F, v.color, Strikes.Style.SLAM, this, p -> {
                    p.setDeltaMovement(p.getDeltaMovement().add(0, 0.9D, 0));
                    p.hurtMarked = true;
                });
                Vec3 d = land.subtract(position());
                setDeltaMovement(d.x * 0.09D, 0.95D, d.z * 0.09D);
                hasImpulse = true;
                level.playSound(null, blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.2F, 0.7F);
                casting = 24;
            }
            case STALKER -> {
                // Marca la linea y la cruza de un tiron
                Vec3 from = position();
                Vec3 dir = target.position().subtract(from).multiply(1, 0, 1);
                double len = Math.min(16.0D, dir.length() + 4.0D);
                dir = dir.normalize();
                for (int i = 1; i <= (int) (len / 1.8D); i++) {
                    Vec3 p = from.add(dir.scale(i * 1.8D));
                    Strikes.add(level, p, 1.4F, 20 + i, strikeDamage(), v.color, Strikes.Style.SHADOW, this,
                            pl -> com.zombicity.fx.Particles.darkness(pl, 40, false));
                }
                dashTarget = from.add(dir.scale(len));
                level.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 0.8F, 1.6F);
                casting = 22;
            }
            case PYRO -> {
                for (Player p : targets()) {
                    Vec3 c = p.position();
                    Strikes.add(level, c, 1.8F, 26, strikeDamage(), v.color, Strikes.Style.FIRE, this, pl -> pl.setSecondsOnFire(4));
                    for (int i = 0; i < 4; i++) {
                        double a = i * Math.PI / 2 + random.nextDouble();
                        Vec3 q = c.add(Math.cos(a) * 3.2D, 0, Math.sin(a) * 3.2D);
                        Strikes.add(level, q, 1.6F, 32 + i * 4, strikeDamage(), v.color, Strikes.Style.FIRE, this, pl -> pl.setSecondsOnFire(4));
                    }
                }
                level.playSound(null, blockPosition(), SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 1.2F, 0.6F);
                casting = 30;
            }
            case FROST -> {
                // Tres ondas de hielo que salen de el, cada una mas lejos
                Vec3 c = position();
                for (int ring = 0; ring < 3; ring++) {
                    double r = 3.0D + ring * 3.0D;
                    int n = (int) Math.round(r * 1.6D);
                    // un solo anillo dibujado por onda
                    RuneCircle.spawnRing(level, c.x, c.y, c.z, (float) r, 3.0F, v.color, 18 + ring * 10 + 6, 0.0F, 0.0F);
                    for (int i = 0; i < n; i++) {
                        double a = Math.PI * 2 * i / n + ring * 0.4D;
                        Vec3 q = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                        Strikes.add(level, q, 1.5F, 18 + ring * 10, strikeDamage() * 0.8F, v.color, Strikes.Style.FROST, this, false,
                                pl -> {
                                    pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                                    pl.setTicksFrozen(Math.max(pl.getTicksFrozen(), 160));
                                });
                    }
                }
                level.playSound(null, blockPosition(), SoundEvents.POWDER_SNOW_STEP, SoundSource.HOSTILE, 1.5F, 0.5F);
                casting = 30;
            }
        }
    }

    private void tickCast(ServerLevel level, Variant v) {
        getNavigation().stop();
        if (v == Variant.STALKER && casting == 2 && dashTarget != null) {
            Vec3 from = position();
            teleportTo(dashTarget.x, getY(), dashTarget.z);
            if (!level.noCollision(this)) teleportTo(from.x, from.y, from.z);
            com.zombicity.fx.Particles.send(level, ParticleTypes.REVERSE_PORTAL, getX(), getY(0.5D), getZ(), 20, 0.5D, 0.8D, 0.5D, 0.1D);
            level.playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.6F);
            dashTarget = null;
        }
        if (v == Variant.PYRO && casting % 5 == 0) {
            com.zombicity.fx.Particles.send(level, ParticleTypes.FLAME, getX(), getY(1.2D), getZ(), 6, 0.4D, 0.4D, 0.4D, 0.05D);
        }
        if (v == Variant.FROST && casting % 5 == 0) {
            com.zombicity.fx.Particles.send(level, ParticleTypes.SNOWFLAKE, getX(), getY(1.0D), getZ(), 8, 0.6D, 0.6D, 0.6D, 0.05D);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", entityData.get(VARIANT));
        tag.putBoolean("Enraged", enraged);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(Variant.byId(tag.getInt("Variant")));
        enraged = tag.getBoolean("Enraged");
        if (hasCustomName()) bar.setName(getCustomName().copy().withStyle(ChatFormatting.RESET));
    }
}
