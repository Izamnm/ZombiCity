package com.zombicity.entity;

import com.zombicity.ModItems;
import com.zombicity.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Zombi con martillo. Base 1 de dano + 6 del martillo = 7, lo mismo que una espada de diamante.
 * Cada golpe suena como un yunque y levanta polvo del suelo.
 */
public class HammerZombie extends Zombie {
    public HammerZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.ATTACK_DAMAGE, 1.0D)
                .add(Attributes.MAX_HEALTH, 26.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3D);
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.ZOMBIE_HAMMER.get()));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (getMainHandItem().isEmpty()) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.ZOMBIE_HAMMER.get()));
        boolean hit = super.doHurtTarget(target);
        if (hit && level() instanceof ServerLevel server) {
            server.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.HAMMER_SMASH.get(),
                    SoundSource.HOSTILE, 1.0F, 0.85F + random.nextFloat() * 0.3F);
            BlockPos below = target.blockPosition().below();
            BlockState ground = server.getBlockState(below);
            if (ground.isAir()) ground = Blocks.STONE.defaultBlockState();
            com.zombicity.fx.Particles.send(server, new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    target.getX(), target.getY() + 0.1D, target.getZ(), 30, 0.6D, 0.1D, 0.6D, 0.15D);
            com.zombicity.fx.Particles.send(server, ParticleTypes.CRIT, target.getX(), target.getY(0.6D), target.getZ(), 15, 0.3D, 0.3D, 0.3D, 0.3D);
            com.zombicity.fx.Particles.send(server, ParticleTypes.EXPLOSION, target.getX(), target.getY(0.5D), target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            target.push(0.0D, 0.25D, 0.0D);
        }
        return hit;
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }
}
