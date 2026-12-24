package com.zombicity.client.combo;

import com.zombicity.ZombiCity;
import com.zombicity.combo.ComboTracker;
import com.zombicity.combo.Rank;
import com.zombicity.network.ClientGrietaState;
import com.zombicity.world.ModWorldGen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Combo y rango en la esquina superior izquierda (solo en La Grieta y con la rama despierta).
 * Letra grande del rango en vivo, "COMBO xN" que rebota al subir, una barrita que se vacia en los 3 s
 * que tienes para el siguiente golpe, y al despejar el piso el rango final aparece en grande.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ComboHud {
    public static final int FINAL_SHOW = 110;

    private ComboHud() {}

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.options.renderDebug) return;
        if (!ModWorldGen.isGrieta(mc.level) || !ClientGrietaState.awake()) return;
        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;
        float sinceFinal = ClientGrietaState.ticksSince(ClientGrietaState.lastRankAt());
        int combo = ClientGrietaState.combo();
        int x = 8, y = 8;

        if (ClientGrietaState.lastRank() >= 0 && sinceFinal < FINAL_SHOW) {
            drawFinal(g, font, Rank.byId(ClientGrietaState.lastRank()), sinceFinal, x, y);
            return;
        }
        if (combo <= 0 && ClientGrietaState.comboPoints() <= 0) return;
        // piso terminado y ya se mostro el rango final: se esconde hasta el siguiente piso
        if (combo <= 0 && ClientGrietaState.lastRank() >= 0) return;

        Rank rank = Rank.byId(ClientGrietaState.comboRank());
        // fondo
        g.fill(x - 4, y - 4, x + 104, y + 38, 0x66000000);
        g.fill(x - 4, y - 4, x - 2, y + 38, 0xFF000000 | rank.color);
        // letra del rango
        bigText(g, font, rank.label, x + 2, y + 2, 3.0F, rank.color, 1.0F);
        int tx = x + 34;
        if (combo > 0) {
            float bump = Mth.clamp(1.0F - ClientGrietaState.ticksSince(ClientGrietaState.comboChangedAt()) / 5.0F, 0.0F, 1.0F);
            String c = "x" + combo;
            bigText(g, font, c, tx, y + 1, 1.6F + 0.4F * bump, comboColor(combo), 1.0F);
            g.drawString(font, Component.translatable("zombicity.combo.label"), tx + (int) (font.width(c) * (1.6F + 0.4F * bump)) + 3, y + 5, 0xFFDDDDDD, true);
            // barrita de tiempo
            float left = Mth.clamp(ClientGrietaState.comboLeft() / ComboTracker.WINDOW, 0.0F, 1.0F);
            g.fill(tx, y + 17, tx + 64, y + 20, 0xAA000000);
            g.fill(tx, y + 17, tx + (int) (64 * left), y + 20, 0xFF000000 | rank.color);
        } else {
            g.drawString(font, Component.translatable("zombicity.combo.label"), tx, y + 5, 0xFF888888, true);
        }
        g.drawString(font, Component.translatable("zombicity.combo.points", ClientGrietaState.comboPoints()), tx, y + 24, 0xFFFFE9A0, true);
    }

    private static void drawFinal(GuiGraphics g, Font font, Rank rank, float age, int x, int y) {
        float pop = age < 8 ? 1.0F + (8 - age) / 8.0F * 1.5F : 1.0F;
        float alpha = Mth.clamp((FINAL_SHOW - age) / 20.0F, 0.0F, 1.0F);
        int a = (int) (alpha * 255);
        if (a < 8) return;
        g.fill(x - 4, y - 4, x + 120, y + 46, (int) (alpha * 0x88) << 24);
        g.fill(x - 4, y - 4, x - 2, y + 46, (a << 24) | rank.color);
        g.drawString(font, Component.translatable("zombicity.combo.floor_rank"), x + 2, y, (a << 24) | 0xDDDDDD, true);
        // brillo detras de las S
        if (rank.ordinal() >= Rank.S.ordinal()) {
            float glow = com.zombicity.client.AccessibilityClient.reduceFlashes() ? 0.5F : 0.5F + 0.5F * Mth.sin(age * 0.4F);
            int ga = (int) (alpha * 90 * glow);
            g.fill(x, y + 10, x + 46, y + 42, (ga << 24) | rank.color);
        }
        bigText(g, font, rank.label, x + 4, y + 12, 3.2F * pop, rank.color, alpha);
        g.drawString(font, Component.translatable("zombicity.combo.max", ClientGrietaState.comboMax()), x + 52, y + 18, (a << 24) | 0xFFFFFF, true);
        g.drawString(font, Component.translatable("zombicity.combo.points", ClientGrietaState.comboPoints()), x + 52, y + 30, (a << 24) | 0xFFE9A0, true);
    }

    private static int comboColor(int combo) {
        if (combo >= 20) return 0xFFE36B;
        if (combo >= 12) return 0xFF7A3A;
        if (combo >= 6) return 0xFFB0FF;
        return 0xFFFFFF;
    }

    private static void bigText(GuiGraphics g, Font font, String text, int x, int y, float scale, int color, float alpha) {
        int a = (int) (Mth.clamp(alpha, 0, 1) * 255);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, text, 0, 0, (a << 24) | (color & 0xFFFFFF), true);
        g.pose().popPose();
    }
}
