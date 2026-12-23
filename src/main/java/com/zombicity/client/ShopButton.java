package com.zombicity.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Boton con los colores de la tienda: madera rojiza con borde dorado. Puede llevar un icono a la izquierda. */
public class ShopButton extends Button {
    public static final int GOLD = 0xFFE6BE5A, GOLD_LIGHT = 0xFFFFE89A, DARK = 0xFF140606;
    @Nullable
    private ItemStack icon;

    public ShopButton(int x, int y, int w, int h, Component message, OnPress onPress) {
        super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
    }

    public ShopButton icon(@Nullable ItemStack icon) {
        this.icon = icon;
        return this;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean hot = active && isHoveredOrFocused();
        g.fill(x, y, x + w, y + h, DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, !active ? 0xFF6E5A3A : hot ? GOLD_LIGHT : GOLD);
        int top = !active ? 0xFF3A2218 : hot ? 0xFF9A3E26 : 0xFF7A2E1C;
        int bottom = !active ? 0xFF2A1810 : hot ? 0xFF6E2818 : 0xFF521C12;
        g.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, top, bottom);
        Font font = Minecraft.getInstance().font;
        int color = active ? 0xFFFFF0C8 : 0xFF9A8A70;
        int textW = font.width(getMessage());
        int iconW = icon != null ? 12 : 0;
        int tx = x + (w - textW - iconW) / 2 + iconW;
        int ty = y + (h - 8) / 2;
        if (icon != null) {
            g.pose().pushPose();
            g.pose().translate(tx - 13, y + (h - 12) / 2.0F, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.renderItem(icon, 0, 0);
            g.pose().popPose();
        }
        g.drawString(font, getMessage(), tx, ty, color, active);
    }
}
