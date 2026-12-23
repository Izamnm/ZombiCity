package com.zombicity.entity;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Zombi escudero: lleva un escudo y casi no le entra nada de frente (85% menos).
 * Hay que rodearlo y pegarle por detras o de lado. La magia (runas, poderes de espadas) lo atraviesa.
 */
public class ShieldZombie extends Zombie {
    public static final float BLOCKED = 0.15F;

    public ShieldZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        setDropChance(EquipmentSlot.OFFHAND, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 30.0D).add(Attributes.ARMOR, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.21D).add(Attributes.ATTACK_DAMAGE, 4.0D).add(Attributes.KNOCKBACK_RESISTANCE, 0.5D);
    }

    /** El golpe viene de frente (y no es magia). */
    public boolean blocks(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.MAGIC)) return false;
        Vec3 from = source.getSourcePosition();
        if (from == null) return false;
        Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
        Vec3 to = from.subtract(position()).multiply(1, 0, 1).normalize();
        return look.dot(to) > 0.35D;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && blocks(source)) {
            amount *= BLOCKED;
            playSound(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, 1.0F, 0.8F + random.nextFloat() * 0.3F);
            Entity attacker = source.getDirectEntity();
            if (attacker instanceof LivingEntity living) {
                Vec3 push = living.position().subtract(position()).normalize();
                living.push(push.x * 0.4D, 0.1D, push.z * 0.4D);
            }
        }
        return super.hurt(source, amount);
    }
}
