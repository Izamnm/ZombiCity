package com.zombicity.entity.boss;

import com.zombicity.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * El Coloso (piso 75): un bruto gigante con martillo. Golpea el piso (ondas de choque que hay que saltar),
 * salta encima de ti, te avienta piedras enormes y embiste. En la fase 2 se enfurece.
 */
public class ColossusBoss extends GrietaBoss {
    public static final float SCALE = 2.4F;
    public static final int SLAM = 0, LEAP = 1, BOULDER = 2, CHARGE = 3, ERUPTION = 4;
    public static final int LAVA = 0xFF6A1A;
    private static final UUID RAGE = UUID.fromString("5b9b7a40-1c0e-4c9e-b1a2-0c7f3e2a9d12");
    private Vec3 chargeDir = Vec3.ZERO;
    private final Set<Integer> charged = new HashSet<>();

    public ColossusBoss(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.ZOMBIE_HAMMER.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 650.0D)
                .add(Attributes.ARMOR, 14.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.2D)
                .add(Attributes.ATTACK_DAMAGE, 16.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 2.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    public BossKind kind() {
        return BossKind.COLOSSUS;
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
        return dims.height * 0.88F;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(SoundEvents.RAVAGER_STEP, 1.0F, 0.5F);
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    @Override
    protected int baseCooldown() {
        return 60;
    }

    @Override
    protected int startAttack(List<Player> targets) {
        Player t = targets.get(0);
        double d = t.distanceTo(this);
        if (d > 12) attack = random.nextBoolean() ? BOULDER : LEAP;
        else if (d > 6) attack = random.nextInt(3) == 0 ? CHARGE : random.nextBoolean() ? LEAP : SLAM;
        else attack = random.nextBoolean() ? SLAM : CHARGE;
        if (random.nextInt(4) == 0) attack = ERUPTION;
        return switch (attack) {
            case SLAM -> 30;
            case LEAP -> 30;
            case BOULDER -> 22;
            case ERUPTION -> 44;
            default -> 32;
        };
    }

    @Override
    protected void castTick(int attack, int left, List<Player> targets) {
        if (targets.isEmpty()) return;
        ServerLevel level = (ServerLevel) level();
        Player target = targets.get(0);
        boolean p2 = getPhase() == 2;
        switch (attack) {
            case SLAM -> {
                if (left > 6 && left % 4 == 0) com.zombicity.fx.Particles.send(level, ParticleTypes.CRIT, getX(), getY() + getBbHeight(), getZ(), 8, 0.6D, 0.3D, 0.6D, 0.1D);
                if (left == 0) {
                    Shockwave.spawn(level, this, position(), 16.0F, 10.0F, kind().color, 0);
                    if (p2) Shockwave.spawn(level, this, position(), 16.0F, 10.0F, kind().color, 12);
                    level.playSound(null, getX(), getY(), getZ(), com.zombicity.ModSounds.HAMMER_SMASH.get(), SoundSource.HOSTILE, 2.5F, 0.5F);
                    com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 4, 1.5D, 0.1D, 1.5D, 0);
                }
            }
            case LEAP -> {
                if (left == 26) {
                    Vec3 to = target.position().subtract(position());
                    double dist = Math.min(14, to.horizontalDistance());
                    Vec3 dir = to.multiply(1, 0, 1).normalize().scale(dist / 14.0D * 1.3D);
                    setDeltaMovement(dir.x, 1.05D, dir.z);
                    hasImpulse = true;
                    playSound(SoundEvents.RAVAGER_ROAR, 2.0F, 0.6F);
                }
                if (left < 26 && left > 0) {
                    // sigue volando: no lo frenes
                    Vec3 v = getDeltaMovement();
                    setDeltaMovement(v.x * 5.0D, v.y, v.z * 5.0D);
                }
                if (left == 0) {
                    Shockwave.spawn(level, this, position(), 8.0F, 8.0F, kind().color, 0);
                    for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3.0D), p -> !p.isCreative() && !p.isSpectator())) {
                        p.hurt(damageSources().mobAttack(this), 12.0F);
                        p.push(0, 0.8D, 0);
                        p.hurtMarked = true;
                    }
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.0F, 0.6F);
                }
            }
            case BOULDER -> {
                if (left == 21) playSound(SoundEvents.STONE_BREAK, 2.0F, 0.5F);
                if (left == 0) {
                    int n = p2 ? 2 : 1;
                    for (int i = 0; i < n; i++) {
                        Player t = targets.get(random.nextInt(targets.size()));
                        Vec3 at = t.position().add((random.nextDouble() - 0.5D) * 2, 0, (random.nextDouble() - 0.5D) * 2);
                        CelestialBlock.launch(level, this, CelestialBlock.Kind.STONE, new Vec3(at.x, Math.floor(t.getY()), at.z), 6 + i * 8, i, n, 1.7F);
                    }
                }
            }
            case ERUPTION -> {
                // Erupcion: golpea el piso y se abren grietas de lava en estrella que avanzan hacia afuera
                if (left > 30 && left % 3 == 0) com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, getX(), getY() + 0.3D, getZ(), 4, 1.0D, 0.1D, 1.0D, 0);
                if (left == 30) {
                    level.playSound(null, getX(), getY(), getZ(), com.zombicity.ModSounds.HAMMER_SMASH.get(), SoundSource.HOSTILE, 2.5F, 0.4F);
                    int lines = p2 ? 8 : 6;
                    double off = random.nextDouble() * Math.PI;
                    for (int l = 0; l < lines; l++) {
                        double a = off + (Math.PI * 2 * l) / lines;
                        for (int i = 1; i <= 8; i++) {
                            Vec3 at = position().add(Math.cos(a) * i * 2.0D, 0, Math.sin(a) * i * 2.0D);
                            // un circulo de aviso por cada dos golpes (la mitad de entidades)
                            if (i % 2 == 1) {
                                Vec3 mid = position().add(Math.cos(a) * (i + 0.5D) * 2.0D, 0, Math.sin(a) * (i + 0.5D) * 2.0D);
                                com.zombicity.entity.RuneCircle.spawn(level, mid.x, mid.y + 0.02D, mid.z, 2.3F, LAVA, 8 + (i + 1) * 3 + 6);
                            }
                            strike(at, 1.3F, 8 + i * 3, 9.0F, LAVA, pl -> pl.setSecondsOnFire(4), false);
                        }
                    }
                }
            }
            case CHARGE -> {
                if (left == 31) {
                    chargeDir = target.position().subtract(position()).multiply(1, 0, 1).normalize();
                    charged.clear();
                    playSound(SoundEvents.RAVAGER_ROAR, 2.0F, 0.7F);
                }
                if (left < 22) {
                    double speed = p2 ? 0.75D : 0.6D;
                    setDeltaMovement(chargeDir.x * speed, getDeltaMovement().y, chargeDir.z * speed);
                    setYRot((float) (Mth.atan2(chargeDir.z, chargeDir.x) * Mth.RAD_TO_DEG) - 90.0F);
                    yBodyRot = getYRot();
                    AABB box = getBoundingBox().inflate(0.8D);
                    for (Player p : level.getEntitiesOfClass(Player.class, box, p -> !p.isCreative() && !p.isSpectator())) {
                        if (!charged.add(p.getId())) continue;
                        p.hurt(damageSources().mobAttack(this), 11.0F);
                        p.push(chargeDir.x * 1.8D, 0.6D, chargeDir.z * 1.8D);
                        p.hurtMarked = true;
                    }
                    if (left % 2 == 0) com.zombicity.fx.Particles.send(level, ParticleTypes.CLOUD, getX(), getY() + 0.2D, getZ(), 4, 0.6D, 0.1D, 0.6D, 0.02D);
                }
            }
            default -> {}
        }
    }

    @Override
    protected void onStrike(ServerLevel level, Strike s) {
        Vec3 p = s.pos();
        com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, p.x, p.y + 0.2D, p.z, 4, 0.4D, 0.1D, 0.4D, 0.0D);
        com.zombicity.fx.Particles.send(level, ParticleTypes.FLAME, p.x, p.y + 0.3D, p.z, 14, 0.4D, 0.9D, 0.4D, 0.04D);
        com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, p.x, p.y + 0.8D, p.z, 4, 0.3D, 0.6D, 0.3D, 0.02D);
        level.playSound(null, p.x, p.y, p.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 0.8F, 0.5F);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && getPhase() == 2 && random.nextInt(2) == 0) {
            level().addParticle(ParticleTypes.FLAME, getRandomX(0.6D), getRandomY(), getRandomZ(0.6D), 0, 0.03D, 0);
        }
    }

    @Override
    protected void onPhaseTwo() {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(RAGE) == null) {
            speed.addPermanentModifier(new AttributeModifier(RAGE, "Colossus rage", 0.4D, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        if (level() instanceof ServerLevel level) Shockwave.spawn(level, this, position(), 18.0F, 8.0F, kind().color, 0);
    }
}
