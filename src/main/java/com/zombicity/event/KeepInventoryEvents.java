package com.zombicity.event;

import com.zombicity.ModConfigs;
import com.zombicity.ZombiCity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.server.level.ServerPlayer;

/**
 * Con ZombiCity la regla keepInventory siempre esta activada (se puede apagar en la config):
 * en una torre de 100 pisos morir y perderlo todo una y otra vez no es divertido.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class KeepInventoryEvents {
    private KeepInventoryEvents() {}

    public static void enforce(MinecraftServer server) {
        if (server == null || !ModConfigs.KEEP_INVENTORY.get()) return;
        GameRules.BooleanValue rule = server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        if (!rule.get()) rule.set(true, server);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        enforce(event.getServer());
    }

    /** Antes de que el jugador suelte sus cosas: si alguien apago la regla, se vuelve a prender. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) enforce(player.getServer());
    }
}
