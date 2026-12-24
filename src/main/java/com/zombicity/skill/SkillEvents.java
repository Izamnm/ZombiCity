package com.zombicity.skill;

import com.zombicity.ZombiCity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Sigilo: los monstruos no te ven, y tu primer golpe cuerpo a cuerpo pega mucho mas (y te descubre). */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class SkillEvents {
    private SkillEvents() {}

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewTarget() instanceof Player p && !p.level().isClientSide && SkillCasts.inStealth(p)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getSource().getEntity() instanceof Player p) || event.getSource().getDirectEntity() != p) return;
        if (p.level().isClientSide || !SkillCasts.inStealth(p) || !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) return;
        float mult = p.getPersistentData().getFloat(SkillCasts.TAG_STEALTH_MULT);
        event.setAmount(event.getAmount() * Math.max(1.0F, mult));
        SkillCasts.endStealth(p);
        var target = event.getEntity();
        if (p.level() instanceof ServerLevel level) {
            com.zombicity.fx.Particles.send(level, ParticleTypes.CRIT, target.getX(), target.getY(0.6D), target.getZ(), 20, 0.3D, 0.4D, 0.3D, 0.3D);
            com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(1.0D), p.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F, 0.6F);
        }
    }
}
