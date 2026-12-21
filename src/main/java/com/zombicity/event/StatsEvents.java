package com.zombicity.event;

import com.zombicity.ZombiCity;
import com.zombicity.stats.PlayerStats;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Aplica el nivel del personaje: vida y velocidad al entrar/revivir, fuerza al pegar. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StatsEvents {
    private StatsEvents() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        PlayerStats.apply(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        PlayerStats.apply(event.getEntity());
        event.getEntity().setHealth(event.getEntity().getMaxHealth());
    }

    /** Fuerza: mas dano con todo lo que venga del jugador (espada, flechas, runas). */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof Player player && player != event.getEntity()) {
            event.setAmount(event.getAmount() * PlayerStats.damageMultiplier(player));
        }
    }
}
