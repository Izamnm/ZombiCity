package com.zombicity.item.sword;

import com.zombicity.entity.LifeOrb;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Espada Vampirica: el golpe arranca un orbe de vida que vuela hacia ti y te cura. Tiene enfriamiento. */
public class VampireSwordItem extends RiftSwordItem {
    public static final int COOLDOWN = 120;
    public static final float DRAIN = 4.0F;
    public static final float HEAL = 6.0F;

    public VampireSwordItem(Properties props) {
        super(5000, 7, 1.7F, 3, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof Player player && !player.level().isClientSide && !player.getCooldowns().isOnCooldown(this)) {
            // El golpe ya pego: se quita la invulnerabilidad para que el drenaje cuente
            target.invulnerableTime = 0;
            target.hurt(player.damageSources().indirectMagic(player, player), DRAIN);
            LifeOrb.spawn(player.level(), target, player, HEAL + 2.0F * (level(stack) - 1));
            player.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.2F, 0.6F);
            player.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.0F, 1.4F);
            player.getCooldowns().addCooldown(this, cooldownFor(stack, COOLDOWN));
        }
        return super.hurtEnemy(stack, target, attacker);
    }
}
