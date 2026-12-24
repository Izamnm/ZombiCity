package com.zombicity.item.sword;

import com.zombicity.ModEntities;
import com.zombicity.entity.ShadeGhoul;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.phys.Vec3;

/**
 * Filo de la Sombra: solo lo suelta la Sombra Sonriente. Al pegar, oscurece al enemigo.
 * Click derecho: dos necrofagos de la sombra que matan al tocar (3 cada uno, 12 s). Espera de 45 s.
 */
public class ShadowSwordItem extends RiftSwordItem {
    public static final int GHOULS = 2;
    public static final int COOLDOWN = 900;

    public ShadowSwordItem(Properties props) {
        super(12000, 11, 1.6F, 3, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
        if (attacker.level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.WITCH, target.getX(), target.getY(0.6D), target.getZ(), 8, 0.3D, 0.4D, 0.3D, 0);
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            Vec3 side = Vec3.directionFromRotation(0, player.getYRot() + 90).scale(1.5D);
            Vec3 front = Vec3.directionFromRotation(0, player.getYRot()).scale(1.2D);
            for (int i = 0; i < ghoulsFor(stack); i++) {
                ShadeGhoul g = ModEntities.SHADE_GHOUL.get().create(server);
                if (g == null) continue;
                Vec3 at = player.position().add(front).add(side.scale(i % 2 == 0 ? 1 : -1));
                g.moveTo(at.x, player.getY(), at.z, player.getYRot(), 0);
                g.setOwner(player);
                server.addFreshEntity(g);
                com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, at.x, player.getY() + 0.2D, at.z, 20, 0.3D, 0.1D, 0.3D, 0.05D);
                com.zombicity.fx.Particles.send(server, ParticleTypes.LARGE_SMOKE, at.x, player.getY() + 1, at.z, 15, 0.3D, 0.6D, 0.3D, 0.02D);
            }
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.PLAYERS, 0.8F, 1.3F);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), com.zombicity.ModSounds.BOSS_LAUGH.get(), SoundSource.PLAYERS, 0.6F, 1.2F);
            stack.hurtAndBreak(15, player, p -> p.broadcastBreakEvent(hand));
        }
        player.getCooldowns().addCooldown(this, cooldownFor(stack, COOLDOWN));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static int ghoulsFor(ItemStack stack) {
        return GHOULS + (level(stack) >= 3 ? 1 : 0);
    }
}
