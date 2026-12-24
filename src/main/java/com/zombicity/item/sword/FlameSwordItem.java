package com.zombicity.item.sword;

import com.zombicity.entity.FlameWave;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Filo de Obsidiana Ignea: quema al golpear y, con click derecho, lanza una onda de llamas. */
public class FlameSwordItem extends RiftSwordItem {
    public static final int COOLDOWN = 80;

    public FlameSwordItem(Properties props) {
        super(5000, 8, 1.6F, 3, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.setSecondsOnFire(4);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            FlameWave.launch(level, player);
            if (level(player.getItemInHand(hand)) >= 3) {
                FlameWave.launch(level, player, -22.0F);
                FlameWave.launch(level, player, 22.0F);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.7F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        }
        player.swing(hand);
        player.getCooldowns().addCooldown(this, cooldownFor(player.getItemInHand(hand), COOLDOWN));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
