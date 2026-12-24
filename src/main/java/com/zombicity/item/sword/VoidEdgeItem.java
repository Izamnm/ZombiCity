package com.zombicity.item.sword;

import com.zombicity.entity.SkillFx;
import com.zombicity.skill.SkillCasts;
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
 * Filo del Vacio: cada golpe frena (el vacio los arrastra). Click derecho: Corte Dimensional, una X gigante en el aire
 * que corta todo lo que hay enfrente, lo deja flotando y abre una grieta que frena a los que pasan cerca.
 */
public class VoidEdgeItem extends RiftSwordItem {
    public static final int COOLDOWN = 100, COLOR = 0x6A5CFF;
    public static final float CUT_DAMAGE = 14.0F;

    public VoidEdgeItem(Properties props) {
        super(9000, 11, 1.5F, 3, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
        return super.hurtEnemy(stack, target, attacker);
    }

    public static float range(ItemStack stack) {
        return level(stack) >= 3 ? 8.0F : 6.0F;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            float range = range(stack);
            float dmg = CUT_DAMAGE + 3.0F * (level(stack) - 1);
            Vec3 look = player.getLookAngle();
            Vec3 at = player.getEyePosition().add(look.scale(3.0D));
            SkillFx.spawn(server, SkillFx.CROSS, at.x, at.y - 1.0D, at.z, range * 0.45F, COLOR, 40).facing(player.getYRot())
                    .onServerTick(fx -> {
                        // la grieta que queda frena a los que pasan cerca
                        if (fx.tickCount % 5 != 0) return;
                        for (LivingEntity e : SkillCasts.foes(server, player, fx.position().add(0, 1.0D, 0), 3.0D)) {
                            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3));
                        }
                    });
            for (LivingEntity e : SkillCasts.foes(server, player, player.position(), range)) {
                Vec3 dir = e.position().add(0, e.getBbHeight() / 2, 0).subtract(player.getEyePosition());
                if (dir.lengthSqr() > 1 && dir.normalize().dot(look) < 0.45D) continue;
                SkillCasts.hit(e, server.damageSources().playerAttack(player), dmg);
                e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25, 1));
                com.zombicity.fx.Particles.send(server, SkillCasts.dust(COLOR, 1.4F), e.getX(), e.getY(0.6D), e.getZ(), 16, 0.3D, 0.5D, 0.3D, 0);
            }
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2F, 0.5F);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.PLAYERS, 1.0F, 0.6F);
            stack.hurtAndBreak(3, player, p -> p.broadcastBreakEvent(hand));
        }
        player.swing(hand);
        player.getCooldowns().addCooldown(this, cooldownFor(stack, COOLDOWN));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
