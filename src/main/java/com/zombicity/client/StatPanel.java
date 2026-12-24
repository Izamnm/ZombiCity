package com.zombicity.client;

import com.zombicity.stats.PlayerStats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * El panel de mejoras del personaje (lo usan la tienda y la pantalla de stats del inventario).
 * Cada fila: icono, nombre y nivel, lo que da ahora → lo que dara el siguiente nivel, y una barra.
 */
public final class StatPanel {
    public static final int W = 172, HEADER = 30, ROW_H = 34, ROW_GAP = 2;
    public static final int H = HEADER + PlayerStats.Stat.values().length * (ROW_H + ROW_GAP) + 4;
    public static final int BUTTON_W = 42, BUTTON_H = 20;
    private static final ItemStack[] ICONS = {
            new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.IRON_SWORD),
            new ItemStack(Items.SUGAR), new ItemStack(Items.ENCHANTED_BOOK)};

    private StatPanel() {}

    public static int rowY(int top, int i) {
        return top + HEADER + i * (ROW_H + ROW_GAP);
    }

    /** Donde va el boton de comprar de la fila {@code i}. */
    public static int buttonX(int left) {
        return left + W - BUTTON_W - 6;
    }

    public static int buttonY(int top, int i) {
        return rowY(top, i) + (ROW_H - BUTTON_H) / 2;
    }

    public static int color(PlayerStats.Stat stat) {
        Integer c = stat.color.getColor();
        return c == null ? 0xFFFFFF : c;
    }

    /**
     * Dibuja el panel. {@code withButtons} deja libre el hueco de la derecha de cada fila.
     * {@code subtitle} va debajo del titulo (por ejemplo "Gasta pedazos para subir de nivel").
     */
    public static void render(GuiGraphics g, Font font, int left, int top, ToIntFunction<PlayerStats.Stat> levels,
                              boolean withButtons, Component subtitle) {
        g.fill(left, top, left + W, top + H, 0xFF140606);
        g.fill(left + 1, top + 1, left + W - 1, top + H - 1, ShopButton.GOLD);
        g.fill(left + 2, top + 2, left + W - 2, top + H - 2, 0xFF461C16);
        boolean doubled = com.zombicity.network.ClientGrietaState.statsDoubled();
        Component title = Component.translatable(doubled ? "zombicity.stat.title_doubled" : "zombicity.stat.title");
        g.drawString(font, title, left + (W - font.width(title)) / 2, top + 6, doubled ? 0xD08CFF : 0xF0D9A0, false);
        // Completo la Grieta Corrupta pero le falta maxear algo: se le avisa
        if (com.zombicity.network.ClientGrietaState.ascendedPending()) subtitle = Component.translatable("zombicity.stat.ascend_pending");
        g.pose().pushPose();
        g.pose().translate(left + W / 2.0F, top + 18, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, subtitle, -font.width(subtitle) / 2, 0, doubled || com.zombicity.network.ClientGrietaState.ascendedPending() ? 0xC9A0FF : 0xB8A07C, false);
        g.pose().popPose();

        int textRight = left + W - (withButtons ? BUTTON_W + 10 : 8);
        for (PlayerStats.Stat stat : PlayerStats.Stat.values()) {
            int i = stat.ordinal();
            int y = rowY(top, i);
            int level = levels.applyAsInt(stat);
            boolean maxed = level >= com.zombicity.stats.PlayerStats.maxLevel(stat, com.zombicity.network.ClientGrietaState.statsDoubled());
            g.fill(left + 5, y, left + W - 5, y + ROW_H, 0xFF230C0A);
            g.fill(left + 5, y, left + 7, y + ROW_H, 0xFF000000 | color(stat));
            g.renderItem(ICONS[i], left + 10, y + 9);
            int tx = left + 30;
            // Nombre
            g.drawString(font, stat.displayName(), tx, y + 4, color(stat), false);
            // Ahora → siguiente (si no cabe, se achica un poco)
            Component now = stat.effect(level);
            String next = maxed ? "" : " → " + PlayerStats.shortValue(stat, level + 1);
            int lineW = font.width(now) + font.width(next);
            float scale = Math.max(0.7F, Math.min(1.0F, (textRight - tx) / (float) lineW));
            g.pose().pushPose();
            g.pose().translate(tx, y + 14 + (1.0F - scale) * 4, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, now, 0, 0, 0xFFFFFF, false);
            if (!maxed) g.drawString(font, next, font.width(now), 0, 0x6BFF6B, false);
            g.pose().popPose();
            // Barra de progreso con el nivel al lado
            Component lv = Component.translatable("zombicity.stat.level", level, com.zombicity.stats.PlayerStats.maxLevel(stat, com.zombicity.network.ClientGrietaState.statsDoubled()));
            int lvW = (int) Math.ceil(font.width(lv) * 0.75F);
            g.pose().pushPose();
            g.pose().translate(textRight - lvW, y + 25, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.drawString(font, lv, 0, 0, maxed ? 0xFFD54A : 0xC9B79C, false);
            g.pose().popPose();
            int barX = tx, barW = textRight - tx - lvW - 4, barY = y + 26;
            g.fill(barX, barY, barX + barW, barY + 4, 0xFF120404);
            g.fill(barX, barY, barX + Math.max(level > 0 ? 1 : 0, barW * level / com.zombicity.stats.PlayerStats.maxLevel(stat, com.zombicity.network.ClientGrietaState.statsDoubled())), barY + 4, 0xFF000000 | color(stat));
            g.fill(barX, barY, barX + barW * level / com.zombicity.stats.PlayerStats.maxLevel(stat, com.zombicity.network.ClientGrietaState.statsDoubled()), barY + 1, 0x60FFFFFF);
        }
    }

    /** Fila bajo el raton (o -1). */
    public static int rowAt(int left, int top, double mx, double my) {
        if (mx < left + 5 || mx > left + W - 5) return -1;
        for (int i = 0; i < PlayerStats.Stat.values().length; i++) {
            int y = rowY(top, i);
            if (my >= y && my < y + ROW_H) return i;
        }
        return -1;
    }

    /** Explicacion completa de la mejora (al pasar el raton). */
    public static List<Component> tooltip(PlayerStats.Stat stat, int level, boolean withPrice) {
        List<Component> tip = new ArrayList<>();
        boolean maxed = level >= com.zombicity.stats.PlayerStats.maxLevel(stat, com.zombicity.network.ClientGrietaState.statsDoubled());
        tip.add(stat.displayName().copy().withStyle(ChatFormatting.BOLD));
        tip.add(Component.translatable("zombicity.stat." + stat.id + ".desc").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("zombicity.stat.now", stat.effect(level)).withStyle(ChatFormatting.WHITE));
        if (maxed) {
            tip.add(Component.translatable("zombicity.stat.maxed").withStyle(ChatFormatting.GOLD));
        } else {
            tip.add(Component.translatable("zombicity.stat.next", stat.effect(level + 1)).withStyle(ChatFormatting.GREEN));
            if (withPrice) tip.add(Component.translatable("zombicity.shop.price", stat.price(level)).withStyle(ChatFormatting.RED));
        }
        return tip;
    }
}
