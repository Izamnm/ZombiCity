package com.zombicity.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

/** Zombi corredor: mucho mas rapido que un zombi normal, pero con menos vida y menos dano. */
public class RunnerZombie extends Zombie {
    public RunnerZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.ATTACK_DAMAGE, 1.5D)
                .add(Attributes.MAX_HEALTH, 14.0D);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // Polvo a los pies cuando va corriendo
        if (level().isClientSide && onGround() && getDeltaMovement().horizontalDistanceSqr() > 0.01D && random.nextInt(3) == 0) {
            level().addParticle(ParticleTypes.POOF, getRandomX(0.4D), getY() + 0.1D, getRandomZ(0.4D), 0.0D, 0.02D, 0.0D);
        }
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }
}
