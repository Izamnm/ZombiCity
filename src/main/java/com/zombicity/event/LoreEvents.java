package com.zombicity.event;

import com.zombicity.ZombiCity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * La primera vez que entras a un mundo, a los 3 segundos sale en el chat:
 * "Algo se siente extraño... / El mundo se comienza a fracturar", con un retumbar lejano.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class LoreEvents {
    public static final String TAG_INTRO = "zombicity_intro_seen";
    public static final int DELAY = 60;

    private LoreEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        // a partir de los 3 s y con el jugador vivo (si entra muerto, sale al reaparecer)
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount < DELAY || player.tickCount % 10 != 0 || !player.isAlive()) return;
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(TAG_INTRO)) return;
        persisted.putBoolean(TAG_INTRO, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        intro(player);
    }

    public static void intro(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("zombicity.lore.intro1").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        player.sendSystemMessage(Component.translatable("zombicity.lore.intro2").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        player.playNotifySound(SoundEvents.AMBIENT_CAVE.get(), SoundSource.AMBIENT, 1.0F, 0.6F);
        player.playNotifySound(SoundEvents.WITHER_AMBIENT, SoundSource.AMBIENT, 0.25F, 0.4F);
    }
}
