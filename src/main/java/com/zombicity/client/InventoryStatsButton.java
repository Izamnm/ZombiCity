package com.zombicity.client;

import com.zombicity.ZombiCity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Botoncito en el inventario (al lado del libro de recetas) que abre tus stats. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT)
public final class InventoryStatsButton {
    private static final int OFFSET_X = 128, OFFSET_Y = 61;

    private InventoryStatsButton() {}

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) return;
        Button button = new Button(inv.getGuiLeft() + OFFSET_X, inv.getGuiTop() + OFFSET_Y, b -> Minecraft.getInstance().setScreen(new StatsScreen(inv)));
        button.setTooltip(Tooltip.create(Component.translatable("zombicity.stat.open")));
        event.addListener(button);
    }

    /** El libro de recetas mueve el inventario: el boton lo sigue. */
    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) return;
        for (var child : inv.children()) {
            if (child instanceof Button b) b.setPosition(inv.getGuiLeft() + OFFSET_X, inv.getGuiTop() + OFFSET_Y);
        }
    }

    private static final class Button extends ShopButton {
        Button(int x, int y, OnPress onPress) {
            super(x, y, 20, 18, Component.empty(), onPress);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(g, mouseX, mouseY, partialTick);
            // Icono: cuatro barritas con los colores de salud, fuerza, velocidad e inteligencia
            int[] colors = {0xFFFF5555, 0xFFFFAA00, 0xFF55FFFF, 0xFFFF55FF};
            int[] heights = {6, 10, 8, 12};
            int bx = getX() + 4, base = getY() + 14;
            for (int i = 0; i < 4; i++) {
                g.fill(bx + i * 3, base - heights[i], bx + i * 3 + 2, base, colors[i]);
            }
        }
    }
}
