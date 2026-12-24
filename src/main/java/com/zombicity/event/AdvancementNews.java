package com.zombicity.event;

import com.zombicity.ZombiCity;
import com.zombicity.tower.GrietaTeams;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Los logros del mod se anuncian en el chat solo a quienes ya entraron a La Grieta: a los demas les adelantarian que
 * existe, sus jefes y sus pisos. (Por eso sus archivos llevan "announce_to_chat": false.)
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class AdvancementNews {
    private AdvancementNews() {}

    @SubscribeEvent
    public static void onEarn(AdvancementEvent.AdvancementEarnEvent event) {
        var advancement = event.getAdvancement();
        var display = advancement.getDisplay();
        if (display == null || !advancement.getId().getNamespace().equals(ZombiCity.MODID) || !(event.getEntity() instanceof ServerPlayer player)) return;
        // Primera vez que entra: la interfaz ya puede mostrarlo todo (sin esperar a que se construya su isla)
        if (advancement.getId().equals(GrietaTeams.ENTERED)) GrietaTeams.get(player.server).sync(player);
        if (!player.level().getGameRules().getBoolean(GameRules.RULE_ANNOUNCE_ADVANCEMENTS)) return;
        Component news = Component.translatable("chat.type.advancement." + display.getFrame().getName(), player.getDisplayName(), advancement.getChatComponent());
        for (ServerPlayer p : audience(player)) p.sendSystemMessage(news);
    }

    /** Quienes se enteran: los que ya entraron alguna vez. */
    public static List<ServerPlayer> audience(ServerPlayer earner) {
        return earner.server.getPlayerList().getPlayers().stream().filter(GrietaTeams::hasEntered).toList();
    }
}
