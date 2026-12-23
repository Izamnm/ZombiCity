package com.zombicity.item.sword;

import com.zombicity.entity.AllyWither;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Espada del Wither: marchita al golpear y, con click derecho, invoca dos withers que pelean contigo. */
public class WitherSwordItem extends RiftSwordItem {
    public static final int COOLDOWN = 1200;
    public static final int ALLIES = 2;

    public WitherSwordItem(Properties props) {
        super(2031, 9, 1.4F, 3, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1), attacker);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            for (int i = 0; i < ALLIES + (level(player.getItemInHand(hand)) >= 3 ? 1 : 0); i++) AllyWither.summon(level, player, i);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5F, 1.6F);
            stack.hurtAndBreak(10, player, p -> p.broadcastBreakEvent(hand));
        }
        player.swing(hand);
        player.getCooldowns().addCooldown(this, cooldownFor(player.getItemInHand(hand), COOLDOWN));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
