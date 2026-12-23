package com.zombicity.entity.boss;

import com.zombicity.ModEntities;
import com.zombicity.entity.CurseBat;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * El Faraon de la Grieta (piso 25): una momia gigante. Suelta nubes de murcielagos, levanta tormentas de arena
 * que te jalan hacia el, maldice el piso bajo tus pies y, herido, se encierra en su sarcofago a curarse
 * mientras sus momias pelean por el.
 */
public class PharaohBoss extends GrietaBoss {
    public static final float SCALE = 1.7F;
    public static final int BATS = 0, SANDSTORM = 1, CURSE = 2;
    public static final int SARCOPHAGUS_MAX = 240;
    private int sarcophagus;
    private boolean secondSarcophagus;

    public PharaohBoss(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 320.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.ATTACK_DAMAGE, 8.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    public BossKind kind() {
        return BossKind.PHARAOH;
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
        return dims.height * 0.88F;
    }

    public boolean inSarcophagus() {
        return sarcophagus > 0;
    }

    @Override
    public boolean isCasting() {
        return super.isCasting() || sarcophagus > 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (sarcophagus > 0) {
            if (!level().isClientSide && source.getEntity() instanceof Player) playSound(SoundEvents.STONE_HIT, 1.0F, 0.6F);
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
            living.addEffect(new MobEffectInstance(MobEffects.HUNGER, 100, 1));
        }
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        if (sarcophagus > 0) {
            ServerLevel level = (ServerLevel) level();
            sarcophagus--;
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (tickCount % 10 == 0) heal(getMaxHealth() * 0.008F);
            if (tickCount % 3 == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                        getX(), getY() + getBbHeight(), getZ(), 12, 0.8D, 0.2D, 0.8D, 0);
                level.sendParticles(ParticleTypes.WAX_ON, getX(), getY(0.5D), getZ(), 4, 0.7D, 1.4D, 0.7D, 0);
            }
            if (sarcophagus == 0 || (tickCount % 20 == 0 && livingMinions() == 0 && sarcophagus < SARCOPHAGUS_MAX - 40)) {
                sarcophagus = 0;
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()),
                        getX(), getY(0.5D), getZ(), 80, 0.8D, 1.4D, 0.8D, 0.2D);
                laugh(true);
            }
            super.customServerAiStep();
            return;
        }
        if (getPhase() == 2 && !secondSarcophagus && getHealth() < getMaxHealth() * 0.25F) {
            secondSarcophagus = true;
            enterSarcophagus();
        }
        super.customServerAiStep();
    }

    private void enterSarcophagus() {
        sarcophagus = SARCOPHAGUS_MAX;
        summon(ModEntities.MUMMY_ZOMBIE.get(), 3, 6, 7.0D);
        playSound(SoundEvents.STONE_PLACE, 2.0F, 0.5F);
    }

    @Override
    protected void onPhaseTwo() {
        enterSarcophagus();
    }

    @Override
    protected int startAttack(List<Player> targets) {
        attack = random.nextInt(3);
        if (attack == BATS && level().getEntitiesOfClass(CurseBat.class, getBoundingBox().inflate(32)).size() > 6) attack = CURSE;
        return switch (attack) {
            case BATS -> 20;
            case SANDSTORM -> 70;
            default -> 25;
        };
    }

    @Override
    protected void castTick(int attack, int left, List<Player> targets) {
        if (targets.isEmpty()) return;
        ServerLevel level = (ServerLevel) level();
        switch (attack) {
            case BATS -> {
                if (left == 0) {
                    int n = getPhase() == 2 ? 6 : 4;
                    for (int i = 0; i < n; i++) {
                        CurseBat bat = ModEntities.CURSE_BAT.get().create(level);
                        if (bat == null) continue;
                        bat.moveTo(getX(), getY() + getBbHeight(), getZ(), 0, 0);
                        bat.setup(this, targets.get(random.nextInt(targets.size())));
                        level.addFreshEntity(bat);
                    }
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.HOSTILE, 2.0F, 0.5F);
                }
            }
            case SANDSTORM -> {
                for (int i = 0; i < 3; i++) {
                    double a = (left * 0.35D) + i * 2.1D, r = 2 + (left % 9);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                            getX() + Math.cos(a) * r, getY() + 0.5D + (i * 0.8D), getZ() + Math.sin(a) * r, 6, 0.4D, 0.4D, 0.4D, 0);
                }
                if (left % 15 == 0) level.playSound(null, getX(), getY(), getZ(), SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.5F, 0.5F);
                for (Player p : targets) {
                    if (p.distanceToSqr(this) > 10 * 10) continue;
                    Vec3 pull = position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.07D);
                    p.push(pull.x, 0, pull.z);
                    p.hurtMarked = true;
                    if (left % 15 == 0) {
                        p.hurt(damageSources().indirectMagic(this, this), 2.0F);
                        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
                    }
                }
            }
            case CURSE -> {
                if (left == 24) {
                    for (Player p : targets) {
                        strike(p.position(), 1.8F, 25, 7.0F, kind().color, pl -> {
                            pl.addEffect(new MobEffectInstance(MobEffects.HUNGER, 120, 2));
                            pl.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
                        });
                    }
                }
            }
            default -> {}
        }
    }

    @Override
    protected void onStrike(ServerLevel level, Strike s) {
        Vec3 p = s.pos();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), p.x, p.y + 0.3D, p.z, 50, 0.8D, 0.6D, 0.8D, 0.2D);
        level.sendParticles(ParticleTypes.SOUL, p.x, p.y + 0.3D, p.z, 10, 0.6D, 0.6D, 0.6D, 0.04D);
        level.playSound(null, p.x, p.y, p.z, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("SecondSarcophagus", secondSarcophagus);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        secondSarcophagus = tag.getBoolean("SecondSarcophagus");
    }
}
