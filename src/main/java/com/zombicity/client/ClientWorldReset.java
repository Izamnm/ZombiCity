package com.zombicity.client;

import com.zombicity.ZombiCity;
import com.zombicity.network.ClientGrietaState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Limpia lo que el cliente recuerda de La Grieta al salir de un mundo. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT)
public final class ClientWorldReset {
    private ClientWorldReset() {}

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientGrietaState.reset();
    }
}
