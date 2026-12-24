package com.zombicity.client.boss;

import com.zombicity.ZombiCity;
import com.zombicity.entity.boss.BossKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Barra de jefe propia: marco gotico con el emblema del jefe, relleno de su color, una estela blanca que muestra
 * el dano recien hecho y una marca en la mitad (la fase 2). Mientras hay un jefe suena la musica de batalla.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BossBarOverlay {
    private static final ResourceLocation TEX = new ResourceLocation(ZombiCity.MODID, "textures/gui/boss_bar.png");
    public static final int FRAME_W = 256, FRAME_H = 28, BAR_X = 24, BAR_Y = 10, BAR_W = 208, BAR_H = 8;
    private static final Map<UUID, Float> TRAIL = new HashMap<>();
    private static long lastSeen = -100;
    /** El jefe a la vista (si hay varios, manda el final). */
    private static BossKind seen;
    private static BossMusic music;

    private BossBarOverlay() {}

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        LerpingBossEvent boss = event.getBossEvent();
        if (!(boss.getName().getContents() instanceof TranslatableContents tc)) return;
        BossKind kind = BossKind.byTranslationKey(tc.getKey());
        if (kind == null) return;
        event.setCanceled(true);
        event.setIncrement(42);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) lastSeen = mc.level.getGameTime();
        if (seen != BossKind.SHADE) seen = kind;
        draw(event.getGuiGraphics(), event.getX() + 91, event.getY(), kind, boss.getName(), boss.getProgress(), boss.getId(),
                mc.level == null ? 0 : mc.level.getGameTime() + event.getPartialTick());
    }

    public static void draw(GuiGraphics g, int cx, int y, BossKind kind, Component name, float progress, UUID id, float time) {
        float trail = TRAIL.getOrDefault(id, progress);
        trail = trail > progress ? Math.max(progress, trail - 0.004F) : progress;
        TRAIL.put(id, trail);

        int fx = cx - FRAME_W / 2, fy = y + 8;
        int bx = fx + BAR_X, by = fy + BAR_Y;
        int c = kind.color;
        g.fill(bx, by, bx + BAR_W, by + BAR_H, 0xFF120606);
        g.fill(bx, by, bx + Math.round(BAR_W * trail), by + BAR_H, 0xFFF2E6E6);
        int fill = Math.round(BAR_W * Mth.clamp(progress, 0, 1));
        g.fillGradient(bx, by, bx + fill, by + BAR_H, 0xFF000000 | lighten(c, 0.35F), 0xFF000000 | darken(c, 0.45F));
        // Brillo que recorre la barra
        int shine = (int) ((time * 3) % (BAR_W + 40)) - 20;
        if (shine > 0 && shine < fill) {
            g.fill(bx + Math.max(0, shine - 6), by, bx + Math.min(fill, shine + 6), by + BAR_H / 2, 0x55FFFFFF);
        }
        g.fill(bx + BAR_W / 2, by - 1, bx + BAR_W / 2 + 1, by + BAR_H + 1, 0xFF000000);
        g.blit(TEX, fx, fy, 0, 0, FRAME_W, FRAME_H, 256, 128);
        g.blit(TEX, cx - 14, fy - 6, kind.icon * 28, 32, 28, 28, 256, 128);
        var font = Minecraft.getInstance().font;
        Component title = name.copy().withStyle(s -> s.withColor(c).withBold(true));
        // Nombre a la izquierda del emblema, porcentaje a la derecha
        g.drawString(font, title, Math.min(bx, cx - 20 - font.width(title)), y, 0xFFFFFF, true);
        String pct = Math.round(progress * 100) + "%";
        g.drawString(font, pct, bx + BAR_W - font.width(pct), y, 0xFFE0E0E0, true);
    }

    private static int lighten(int c, float f) {
        int r = (c >> 16) & 255, gg = (c >> 8) & 255, b = c & 255;
        return ((int) (r + (255 - r) * f) << 16) | ((int) (gg + (255 - gg) * f) << 8) | (int) (b + (255 - b) * f);
    }

    private static int darken(int c, float f) {
        int r = (c >> 16) & 255, gg = (c >> 8) & 255, b = c & 255;
        return ((int) (r * (1 - f)) << 16) | ((int) (gg * (1 - f)) << 8) | (int) (b * (1 - f));
    }

    /** Musica de batalla mientras se vea la barra de un jefe de la torre. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        boolean active = mc.level != null && mc.level.getGameTime() - lastSeen < 10 && mc.level.getGameTime() >= lastSeen;
        if (!active) seen = null;
        boolean playing = music != null && mc.getSoundManager().isActive(music);
        if (active || playing) mc.getMusicManager().stopPlaying();
        if (active) {
            BossMusic.Track track = BossMusic.Track.of(seen);
            if (playing && music.track == track) {
                music.setFading(false);
            } else {
                if (playing) mc.getSoundManager().stop(music);
                music = new BossMusic(track);
                mc.getSoundManager().play(music);
            }
        } else if (playing && mc.level != null) {
            music.setFading(true);
        } else if (music != null) {
            mc.getSoundManager().stop(music);
            music = null;
            TRAIL.clear();
        }
    }
}
