package com.zombicity.entity.boss;

import com.zombicity.ModEntities;
import com.zombicity.entity.CurseBat;
import com.zombicity.entity.LifeOrb;
import com.zombicity.entity.RubyBurst;
import com.zombicity.entity.RubyCrystal;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * La Sombra Sonriente: el jefe final, en la azotea. Tiene los poderes de todo lo que hay en la torre
 * (y de las espadas) y uno propio: lanza bloques de lava, piedra, lunas y soles.
 */
public class ShadeBoss extends GrietaBoss {
    public static final float SCALE = 1.8F;
    public static final int CELESTIAL = 0, FLAME = 1, DRAIN = 2, RUBY = 3, WITHER = 4, SUMMON = 5, BATS = 6, SLAM = 7,
            FROST = 8, BLINK = 9, RAIN = 10;
    private static final UUID PHASE_SPEED = UUID.fromString("5b9b7a40-1c0e-4c9e-b1a2-0c7f3e2a9d11");
    private static final DustParticleOptions SHADOW = new DustParticleOptions(new Vector3f(0.05F, 0.0F, 0.0F), 2.0F);
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.9F, 0.05F, 0.1F), 1.2F);
    private int lastAttack = -1;

    public ShadeBoss(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 900.0D)
                .add(Attributes.ARMOR, 12.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    public BossKind kind() {
        return BossKind.SHADE;
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
        return dims.height * 0.88F;
    }

    @Override
    protected int baseCooldown() {
        return 55;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(2) == 0) {
            level().addParticle(SHADOW, getRandomX(0.8D), getRandomY(), getRandomZ(0.8D), 0, 0.02D, 0);
            if (random.nextInt(3) == 0) level().addParticle(BLOOD, getRandomX(0.6D), getY(0.85D), getRandomZ(0.6D), 0, -0.02D, 0);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
            if (living instanceof Player && living.getHealth() <= 0) laugh(true);
        }
        return hit;
    }

    // ------------------------------------------------------------------ ataques

    private int pick() {
        boolean p2 = getPhase() == 2;
        int[] weights = new int[11];
        weights[CELESTIAL] = 5;
        weights[FLAME] = 2;
        weights[DRAIN] = 2;
        weights[RUBY] = 2;
        weights[WITHER] = 2;
        weights[SUMMON] = livingMinions() < 4 ? 2 : 0;
        weights[BATS] = 1;
        weights[SLAM] = 2;
        weights[FROST] = 2;
        weights[BLINK] = 1;
        weights[RAIN] = p2 ? 3 : 0;
        if (lastAttack >= 0) weights[lastAttack] = 0;  // nunca dos veces seguidas el mismo
        int total = 0;
        for (int w : weights) total += w;
        int r = random.nextInt(Math.max(1, total));
        for (int i = 0; i < weights.length; i++) {
            if ((r -= weights[i]) < 0) return i;
        }
        return CELESTIAL;
    }

    @Override
    protected int startAttack(List<Player> targets) {
        attack = pick();
        lastAttack = attack;
        return switch (attack) {
            case CELESTIAL -> 40;
            case RAIN -> 50;
            case FLAME, WITHER, BATS -> 20;
            case DRAIN, SUMMON, SLAM -> 30;
            case RUBY -> 15;
            case FROST -> 25;
            default -> 10;
        };
    }

    /** Jugador al azar entre los objetivos. */
    private Player any(List<Player> targets) {
        return targets.get(random.nextInt(targets.size()));
    }

    private CelestialBlock.Kind randomKind() {
        CelestialBlock.Kind[] k = CelestialBlock.Kind.values();
        return k[random.nextInt(k.length)];
    }

    /** Donde va a estar el jugador en un rato, mas o menos (para que haya que moverse). */
    private Vec3 lead(Player p, double spread) {
        Vec3 v = p.getDeltaMovement().multiply(1, 0, 1).scale(12);
        double y = Math.floor(p.getY());
        return new Vec3(p.getX() + v.x + (random.nextDouble() - 0.5D) * spread, y, p.getZ() + v.z + (random.nextDouble() - 0.5D) * spread);
    }

    @Override
    protected void castTick(int attack, int left, List<Player> targets) {
        if (targets.isEmpty()) return;
        ServerLevel level = (ServerLevel) level();
        Player target = targets.get(0);
        boolean p2 = getPhase() == 2;
        switch (attack) {
            case CELESTIAL -> {
                if (left == 39) {
                    int n = p2 ? 5 : 3;
                    for (int i = 0; i < n; i++) {
                        Player t = any(targets);
                        CelestialBlock.launch(level, this, randomKind(), lead(t, 2.0D), 25 + i * 6, i, n, 1.0F);
                    }
                    laugh(false);
                }
                if (left % 4 == 0) com.zombicity.fx.Particles.send(level, BLOOD, getX(), getY() + getBbHeight() + 1, getZ(), 8, 1.2D, 0.4D, 1.2D, 0);
            }
            case RAIN -> {
                if (left == 49) {
                    for (int i = 0; i < 8; i++) {
                        Player t = any(targets);
                        CelestialBlock.launch(level, this, randomKind(), lead(t, 9.0D), 20 + i * 4, i, 8, i == 0 ? 1.6F : 1.0F);
                    }
                    laugh(true);
                }
            }
            case FLAME -> {
                if (left == 0) {
                    float base = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
                    int n = p2 ? 5 : 3;
                    for (int i = 0; i < n; i++) {
                        com.zombicity.entity.FlameWave.launchHostile(level, this, base + (i - (n - 1) / 2.0F) * 25.0F);
                    }
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.0F, 0.6F);
                }
            }
            case DRAIN -> {
                if (left % 5 == 0) com.zombicity.fx.Particles.send(level, BLOOD, getX(), getY(0.6D), getZ(), 10, 2.0D, 1.0D, 2.0D, 0);
                if (left == 0) {
                    for (Player p : targets) {
                        if (p.distanceToSqr(this) > 18 * 18) continue;
                        p.invulnerableTime = 0;
                        p.hurt(damageSources().indirectMagic(this, this), 4.0F);
                        LifeOrb.spawn(level, p, this, 8.0F);
                    }
                }
            }
            case RUBY -> {
                if (left == 0) {
                    Player t = any(targets);
                    RubyCrystal.encase(level, t, 40);
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 4));
                    strike(t.position(), 2.8F, 40, 10.0F, 0xFF1030, p -> p.push(0, 0.6D, 0));
                }
            }
            case WITHER -> {
                if (left == 12 || left == 6 || left == 0 || (p2 && (left == 9 || left == 3))) {
                    Player t = any(targets);
                    Vec3 from = new Vec3(getX(), getEyeY() + 0.5D, getZ());
                    Vec3 d = t.getEyePosition().subtract(from);
                    WitherSkull skull = new WitherSkull(level, this, d.x, d.y, d.z);
                    skull.setPos(from.x, from.y, from.z);
                    if (p2 && random.nextInt(3) == 0) skull.setDangerous(true);
                    level.addFreshEntity(skull);
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1.5F, 0.7F);
                }
            }
            case SUMMON -> {
                if (left == 0) {
                    List<EntityType<? extends Zombie>> pool = new ArrayList<>(List.of(EntityType.ZOMBIE, EntityType.HUSK,
                            ModEntities.RUNNER_ZOMBIE.get(), ModEntities.HAMMER_ZOMBIE.get(), ModEntities.SNOWY_ZOMBIE.get()));
                    if (p2) pool.add(ModEntities.BRUTE_ZOMBIE.get());
                    for (int i = 0; i < 3; i++) summon(pool.get(random.nextInt(pool.size())), 1, 6, 8.0D);
                }
            }
            case BATS -> {
                if (left == 0) {
                    for (int i = 0; i < (p2 ? 6 : 4); i++) {
                        CurseBat bat = ModEntities.CURSE_BAT.get().create(level);
                        if (bat == null) continue;
                        bat.moveTo(getX() + (random.nextDouble() - 0.5D) * 2, getY() + getBbHeight(), getZ() + (random.nextDouble() - 0.5D) * 2, 0, 0);
                        bat.setup(this, any(targets));
                        level.addFreshEntity(bat);
                    }
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.HOSTILE, 2.0F, 0.6F);
                }
            }
            case SLAM -> {
                if (left == 29) {
                    setDeltaMovement(0, 1.0D, 0);
                    hasImpulse = true;
                }
                if (left == 0) {
                    Shockwave.spawn(level, this, position(), 18.0F, 9.0F, 0xE01020, 0);
                    if (p2) Shockwave.spawn(level, this, position(), 18.0F, 9.0F, 0xE01020, 14);
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.0F, 0.5F);
                    com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 3, 1.0D, 0.1D, 1.0D, 0);
                }
            }
            case FROST -> {
                if (left % 3 == 0) {
                    double a = left * 0.6D;
                    com.zombicity.fx.Particles.send(level, ParticleTypes.SNOWFLAKE, getX() + Math.cos(a) * 3, getY() + 1, getZ() + Math.sin(a) * 3, 6, 0.2D, 0.6D, 0.2D, 0.02D);
                }
                if (left == 0) {
                    for (Player p : targets) {
                        if (p.distanceToSqr(this) > 12 * 12) continue;
                        p.invulnerableTime = 0;
                        p.hurt(damageSources().freeze(), 5.0F);
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                        p.setTicksFrozen(Math.max(p.getTicksFrozen(), 200));
                    }
                    com.zombicity.fx.Particles.send(level, ParticleTypes.SNOWFLAKE, getX(), getY() + 1, getZ(), 150, 6.0D, 0.6D, 6.0D, 0.05D);
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.POWDER_SNOW_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
                }
            }
            case BLINK -> {
                if (left == 0) {
                    Player t = any(targets);
                    Vec3 back = t.getLookAngle().multiply(1, 0, 1).normalize().scale(-3.0D);
                    Vec3 to = t.position().add(back);
                    double lx = to.x - originX();
                    // (dentro de SU azotea y donde quepa: no dentro de un muro ni de una columna)
                    if (lx * lx + to.z * to.z < 17 * 17 && level.noCollision(this, getDimensions(getPose()).makeBoundingBox(to.x, t.getY() + 0.1D, to.z).deflate(0.2D))) {
                        com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, getX(), getY(0.5D), getZ(), 40, 0.6D, 1.2D, 0.6D, 0.05D);
                        teleportTo(to.x, t.getY(), to.z);
                        com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, getX(), getY(0.5D), getZ(), 40, 0.6D, 1.2D, 0.6D, 0.05D);
                        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5F, 0.5F);
                        setTarget(t);
                        laugh(false);
                    }
                }
            }
            default -> {}
        }
    }

    @Override
    protected void onStrike(ServerLevel level, Strike s) {
        if (s.color() == 0xFF1030) {
            RubyBurst.visual(level, s.pos().add(0, 1.0D, 0), 1.3F);
            return;
        }
        super.onStrike(level, s);
    }

    /** Botin legendario (sin exagerar): la Espada de la Sombra y la Corona, ademas de lo normal. */
    @Override
    public List<net.minecraft.world.item.ItemStack> bossLoot(int corruption) {
        List<net.minecraft.world.item.ItemStack> loot = super.bossLoot(corruption);
        loot.add(new net.minecraft.world.item.ItemStack(com.zombicity.ModItems.SHADOW_SWORD.get()));
        loot.add(new net.minecraft.world.item.ItemStack(com.zombicity.ModItems.RIFT_CROWN.get()));
        return loot;
    }

    @Override
    protected void onPhaseTwo() {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(PHASE_SPEED) == null) {
            speed.addPermanentModifier(new AttributeModifier(PHASE_SPEED, "Shade rage", 0.3D, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        if (level() instanceof ServerLevel level) {
            for (Player p : targets()) com.zombicity.fx.Particles.darkness(p, 80, false);
            Shockwave.spawn(level, this, position(), 20.0F, 6.0F, 0xE01020, 0);
            summon(ModEntities.BRUTE_ZOMBIE.get(), 2, 6, 6.0D);
        }
        cooldown = 10;
    }
}
