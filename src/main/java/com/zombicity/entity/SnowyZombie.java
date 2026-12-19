package com.zombicity.entity;

import com.zombicity.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Zombi nevado: va dejando nieve por donde camina. La nieve se derrite en 5 s y frena al jugador. */
public class SnowyZombie extends Zombie {
    private BlockPos lastSnow = BlockPos.ZERO;

    public SnowyZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 22.0D);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        Level level = level();
        if (level.isClientSide) {
            if (random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.6D), getRandomY(), getRandomZ(0.6D), 0.0D, -0.02D, 0.0D);
            }
            return;
        }
        if (!onGround() || !net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(level, this) && !isInGrieta()) return;
        BlockPos pos = blockPosition();
        if (pos.equals(lastSnow)) return;
        lastSnow = pos;
        BlockState snow = ModBlocks.GRIETA_SNOW.get().defaultBlockState();
        if (level.getBlockState(pos).isAir() && snow.canSurvive(level, pos)) {
            level.setBlockAndUpdate(pos, snow);
        }
    }

    private boolean isInGrieta() {
        return com.zombicity.world.ModWorldGen.isGrieta(level());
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
    public boolean canFreeze() {
        return false;
    }
}
