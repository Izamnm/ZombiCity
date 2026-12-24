package com.zombicity.item.sword;

import com.zombicity.entity.CrescentSlash;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Katana Carmesi: rapida; remata (+50% de dano a los enemigos con menos de la mitad de vida) y con click derecho
 * lanza un Tajo Carmesi que vuela y atraviesa a todos. En nivel III son tres tajos grandes que hacen sangrar.
 */
public class CrimsonKatanaItem extends RiftSwordItem {
    public static final int COOLDOWN = 50;
    public static final float SLASH_DAMAGE = 10.0F, EXECUTE_BONUS = 1.5F;

    public CrimsonKatanaItem(Properties props) {
        super(6000, 8, 1.9F, 3, props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            boolean big = level(stack) >= 3;
            CrescentSlash.launch(level, player, 0.0F, SLASH_DAMAGE + 2.0F * (level(stack) - 1), big);
            if (big) {
                CrescentSlash.launch(level, player, -18.0F, SLASH_DAMAGE, true);
                CrescentSlash.launch(level, player, 18.0F, SLASH_DAMAGE, true);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.6F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.8F, 0.6F);
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        }
        player.swing(hand);
        player.getCooldowns().addCooldown(this, cooldownFor(stack, COOLDOWN));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
