package com.zombicity.client;

import com.zombicity.ModConfigs;
import com.zombicity.ZombiCity;
import com.zombicity.network.ModNetwork;
import com.zombicity.world.ModWorldGen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * Opciones de accesibilidad (config/zombicity-client.toml):
 * - reduceFlashes: sin destellos del cielo por los rayos ni brillos que parpadean en el HUD.
 * - softDarkness: la oscuridad no late; se ve una niebla quieta un poco mas lejos.
 * - reducedParticles: el servidor manda un cuarto de las particulas del mod y el cliente casi no dibuja las suyas.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT)
public final class AccessibilityClient {
    private AccessibilityClient() {}

    public static boolean reduceFlashes() {
        return ModConfigs.b(ModConfigs.REDUCE_FLASHES);
    }

    public static boolean softDarkness() {
        return ModConfigs.b(ModConfigs.SOFT_DARKNESS);
    }

    public static boolean reducedParticles() {
        return ModConfigs.b(ModConfigs.REDUCED_PARTICLES);
    }

    /** Le cuenta al servidor lo que el jugador eligio. */
    public static void sendPrefs() {
        if (Minecraft.getInstance().getConnection() == null) return;
        try {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.PrefsPacket(reducedParticles(), softDarkness()));
        } catch (RuntimeException ignored) {
            // servidor sin el mod: no pasa nada
        }
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        sendPrefs();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !reduceFlashes()) return;
        var level = Minecraft.getInstance().level;
        if (level != null && level.getSkyFlashTime() > 0) level.setSkyFlashTime(0);
    }

    /** Oscuridad suave: niebla quieta a 12 bloques en vez de los pulsos de la Oscuridad o los 5 bloques de la ceguera. */
    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        if (!softDarkness()) return;
        var player = Minecraft.getInstance().player;
        if (player == null || !ModWorldGen.isGrieta(player.level())) return;
        if (!player.hasEffect(MobEffects.BLINDNESS) && !player.hasEffect(MobEffects.DARKNESS)) return;
        event.setNearPlaneDistance(0.0F);
        event.setFarPlaneDistance(12.0F);
        event.setCanceled(true);
    }

    @Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ConfigListener {
        private ConfigListener() {}

        @SubscribeEvent
        public static void onReload(ModConfigEvent.Reloading event) {
            if (event.getConfig().getSpec() == ModConfigs.CLIENT_SPEC) Minecraft.getInstance().execute(AccessibilityClient::sendPrefs);
        }
    }
}
