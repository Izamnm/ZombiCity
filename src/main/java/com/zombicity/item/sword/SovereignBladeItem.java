package com.zombicity.item.sword;

import com.zombicity.entity.SpectralBlade;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Hoja Soberana: cada enemigo que matas te da Absorcion; con click derecho aparecen espadas espectrales que giran
 * a tu alrededor y salen disparadas a perseguir enemigos (6, o 9 en nivel III).
 */
public class SovereignBladeItem extends RiftSwordItem {
    public static final int COOLDOWN = 120;
    public static final float BLADE_DAMAGE = 7.0F;

    public SovereignBladeItem(Properties props) {
        super(8000, 10, 1.4F, 3, props);
    }

    public static int bladeCount(ItemStack stack) {
        return level(stack) >= 3 ? 9 : 6;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            SpectralBlade.summon(server, player, bladeCount(stack), BLADE_DAMAGE + 1.5F * (level(stack) - 1));
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 0.6F);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.8F);
            stack.hurtAndBreak(3, player, p -> p.broadcastBreakEvent(hand));
        }
        player.getCooldowns().addCooldown(this, cooldownFor(stack, COOLDOWN));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
