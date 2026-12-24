package com.zombicity.item.sword;

import com.zombicity.ZombiCity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Pasivas de las espadas nuevas: la Katana Carmesi remata, la Hoja Soberana da Absorcion al matar. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class SwordEvents {
    private SwordEvents() {}

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getSource().getEntity() instanceof Player p) || event.getSource().getDirectEntity() != p) return;
        var target = event.getEntity();
        if (p.getMainHandItem().getItem() instanceof CrimsonKatanaItem && target.getHealth() < target.getMaxHealth() * 0.5F) {
            event.setAmount(event.getAmount() * CrimsonKatanaItem.EXECUTE_BONUS);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof Player p && p.getMainHandItem().getItem() instanceof SovereignBladeItem
                && event.getEntity() instanceof net.minecraft.world.entity.monster.Enemy && !(event.getEntity() instanceof com.zombicity.entity.Ally)) {
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0));
        }
    }
}
