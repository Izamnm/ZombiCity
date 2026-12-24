package com.zombicity.entity.boss;

import com.zombicity.ModEntities;
import com.zombicity.entity.LifeOrb;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * El Archinigromante (piso 50): cuatro cristales de almas lo protegen (casi no le entra el dano) hasta que
 * los rompes. Levanta oleadas de zombis, hace erupciones de almas bajo tus pies, te roba vida y se
 * teletransporta si te le acercas. En la fase 2 vuelven a salir los cristales.
 */
public class ArchNecroBoss extends GrietaBoss {
    public static final float SCALE = 1.5F;
    public static final int SUMMON = 0, BARRAGE = 1, DRAIN = 2, BLINK = 3;
    public static final int PYLONS = 4;
    public static final int CHAINS = 5;
    public static final int CHAIN_TICKS = 40;
    private static final EntityDataAccessor<Boolean> SHIELDED = SynchedEntityData.defineId(ArchNecroBoss.class, EntityDataSerializers.BOOLEAN);
    private final List<UUID> pylons = new ArrayList<>();
    private boolean pylonsPlaced;

    public ArchNecroBoss(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 420.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9D)
                .add(Attributes.MOVEMENT_SPEED, 0.22D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SHIELDED, false);
    }

    @Override
    public BossKind kind() {
        return BossKind.ARCHNECRO;
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
        return dims.height * 0.88F;
    }

    public boolean isShielded() {
        return entityData.get(SHIELDED);
    }

    public int livingPylons() {
        if (!(level() instanceof ServerLevel server)) return 0;
        pylons.removeIf(id -> server.getEntity(id) == null || !server.getEntity(id).isAlive());
        return pylons.size();
    }

    /** Pone los 4 cristales alrededor del centro de la arena. */
    public void placePylons() {
        if (!(level() instanceof ServerLevel server)) return;
        pylonsPlaced = true;
        // Los que sigan en pie se cambian por los nuevos (si no, en la fase 2 quedaban dos en el mismo sitio)
        for (UUID id : pylons) {
            if (server.getEntity(id) != null) server.getEntity(id).discard();
        }
        pylons.clear();
        Vec3 c = arenaCenter();
        for (int i = 0; i < PYLONS; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            SoulPylon pylon = ModEntities.SOUL_PYLON.get().create(server);
            if (pylon == null) continue;
            pylon.moveTo(c.x + Math.cos(a) * 10, c.y + 2.2D, Math.sin(a) * 10 + 0.5D, 0, 0);
            pylon.setBoss(this);
            server.addFreshEntity(pylon);
            pylons.add(pylon.getUUID());
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, pylon.getX(), pylon.getY(), pylon.getZ(), 20, 0.3D, 0.5D, 0.3D, 0.05D);
        }
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0F, 0.5F);
    }

    @Override
    protected float reduceDamage(DamageSource source, float amount) {
        if (isShielded() && !source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) {
            playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1.0F, 0.5F);
            return amount * 0.15F;
        }
        return amount;
    }

    @Override
    protected void customServerAiStep() {
        if (!pylonsPlaced && tickCount > 20) placePylons();
        if (tickCount % 10 == 0) entityData.set(SHIELDED, livingPylons() > 0);
        super.customServerAiStep();
    }

    @Override
    protected void onPhaseTwo() {
        placePylons();
        summon(ModEntities.NECROMANCER_ZOMBIE.get(), 1, 8, 6.0D);
    }

    @Override
    protected int baseCooldown() {
        return 60;
    }

    @Override
    protected int startAttack(List<Player> targets) {
        boolean close = targets.stream().anyMatch(p -> p.distanceToSqr(this) < 4.5D * 4.5D);
        if (close && random.nextInt(3) > 0) attack = BLINK;
        else attack = random.nextInt(4) == 3 ? CHAINS : random.nextInt(3);
        if (attack == SUMMON && livingMinions() >= 6) attack = BARRAGE;
        return switch (attack) {
            case SUMMON -> 30;
            case BARRAGE -> 26;
            case DRAIN -> 30;
            case CHAINS -> CHAIN_TICKS;
            default -> 6;
        };
    }

    @Override
    protected void castTick(int attack, int left, List<Player> targets) {
        if (targets.isEmpty()) return;
        ServerLevel level = (ServerLevel) level();
        switch (attack) {
            case SUMMON -> {
                if (left == 0) {
                    List<EntityType<? extends Zombie>> pool = List.of(EntityType.ZOMBIE, EntityType.HUSK, ModEntities.RUNNER_ZOMBIE.get(), ModEntities.SNOWY_ZOMBIE.get());
                    for (int i = 0; i < (getPhase() == 2 ? 4 : 3); i++) summon(pool.get(random.nextInt(pool.size())), 1, 8, 9.0D);
                }
            }
            case BARRAGE -> {
                if (left == 25) {
                    for (Player p : targets) {
                        strike(p.position(), 1.6F, 22, 6.0F, kind().color, null);
                        for (int i = 0; i < 3; i++) {
                            double a = random.nextDouble() * Math.PI * 2, r = 2.5D + random.nextDouble() * 2;
                            strike(p.position().add(Math.cos(a) * r, 0, Math.sin(a) * r), 1.6F, 22 + i * 4, 6.0F, kind().color, null);
                        }
                    }
                }
            }
            case DRAIN -> {
                if (left == 0) {
                    for (Player p : targets) {
                        if (p.distanceToSqr(this) > 20 * 20) continue;
                        p.invulnerableTime = 0;
                        p.hurt(damageSources().indirectMagic(this, this), 3.0F);
                        LifeOrb.spawn(level, p, this, 6.0F);
                    }
                }
            }
            case CHAINS -> {
                // Cadenas de almas: te amarra y te jala hacia el; si al final sigues cerca, las almas explotan
                if (left == CHAIN_TICKS - 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 2.0F, 0.5F);
                Vec3 from = position().add(0, getBbHeight() * 0.6D, 0);
                for (Player p : targets) {
                    if (p.distanceToSqr(this) > 24 * 24) continue;
                    Vec3 to = p.position().add(0, p.getBbHeight() * 0.5D, 0);
                    if (left % 2 == 0) {
                        double len = from.distanceTo(to);
                        for (double t = 0; t < len; t += 0.7D) {
                            Vec3 at = from.lerp(to, t / len);
                            com.zombicity.fx.Particles.send(level, t % 1.4D < 0.7D ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SCULK_SOUL, at.x, at.y, at.z, 1, 0.02D, 0.02D, 0.02D, 0.0D);
                        }
                    }
                    if (left > 0) {
                        Vec3 pull = position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(getPhase() == 2 ? 0.09D : 0.07D);
                        p.push(pull.x, 0, pull.z);
                        p.hurtMarked = true;
                        if (left % 10 == 0) p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 20, 0));
                    } else if (p.distanceToSqr(this) < 7 * 7) {
                        p.invulnerableTime = 0;
                        p.hurt(damageSources().indirectMagic(this, this), 9.0F);
                        p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER, 80, 1));
                        com.zombicity.fx.Particles.send(level, ParticleTypes.SOUL, p.getX(), p.getY(0.5D), p.getZ(), 30, 0.5D, 0.8D, 0.5D, 0.08D);
                    }
                }
                if (left == 0) {
                    com.zombicity.fx.Particles.send(level, ParticleTypes.SCULK_SOUL, getX(), getY(0.5D), getZ(), 60, 3.5D, 0.6D, 3.5D, 0.05D);
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 2.0F, 0.6F);
                }
            }
            case BLINK -> {
                if (left == 0) {
                    Vec3 c = arenaCenter();
                    for (int tries = 0; tries < 10; tries++) {
                        double a = random.nextDouble() * Math.PI * 2, r = 8 + random.nextDouble() * 7;
                        double x = c.x + Math.cos(a) * r, z = Math.sin(a) * r + 0.5D;
                        if (!level.getBlockState(net.minecraft.core.BlockPos.containing(x, c.y, z)).isAir()
                                || !level.getBlockState(net.minecraft.core.BlockPos.containing(x, c.y + 1, z)).isAir()) continue;
                        com.zombicity.fx.Particles.send(level, ParticleTypes.SOUL, getX(), getY(0.5D), getZ(), 30, 0.5D, 1.0D, 0.5D, 0.05D);
                        teleportTo(x, c.y, z);
                        com.zombicity.fx.Particles.send(level, ParticleTypes.SOUL, getX(), getY(0.5D), getZ(), 30, 0.5D, 1.0D, 0.5D, 0.05D);
                        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5F, 0.6F);
                        break;
                    }
                }
            }
            default -> {}
        }
    }
}
