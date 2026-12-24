package com.zombicity.client.tome;

import com.zombicity.ZombiCity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Las paginas de la Cronica de la Grieta: el lore, en letra normal para que se pueda leer. */
public class LoreBookScreen extends Screen {
    public static final int SPREADS = 4;
    private static final ResourceLocation TEXTURE = new ResourceLocation(ZombiCity.MODID, "textures/gui/lore/spread.png");
    private static final int W = 256, H = 180;
    private static final int PAGE_W = 96;
    private static final int[] PAGE_X = {17, 143};
    private static final int INK = 0x2E1E10, TITLE = 0x6A1010;

    private int spread;
    private PageButton next, back;

    public LoreBookScreen() {
        super(Component.translatable("item.zombicity.lore_book"));
    }

    @Override
    protected void init() {
        int left = (width - W) / 2, top = (height - H) / 2;
        back = addRenderableWidget(new PageButton(left + 18, top + H + 2, false, b -> turn(-1), true));
        next = addRenderableWidget(new PageButton(left + W - 18 - 23, top + H + 2, true, b -> turn(1), true));
        updateButtons();
    }

    private void turn(int delta) {
        spread = Math.max(0, Math.min(SPREADS - 1, spread + delta));
        updateButtons();
    }

    private void updateButtons() {
        back.visible = spread > 0;
        next.visible = spread < SPREADS - 1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        int left = (width - W) / 2, top = (height - H) / 2;
        g.blit(TEXTURE, left, top, 0, 0, W, H, 256, 256);
        for (int side = 0; side < 2; side++) {
            int page = spread * 2 + side + 1;
            String key = "zombicity.lore." + page;
            int px = left + PAGE_X[side];
            int y = top + 20;
            if (page == 1) {
                // portada
                y = drawLines(g, Component.translatable("zombicity.lore.title"), px, top + 50, TITLE, 1.0F) + 8;
                drawLines(g, Component.translatable("zombicity.lore.subtitle").withStyle(net.minecraft.ChatFormatting.ITALIC), px, y, INK, 1.0F);
                continue;
            }
            y = drawLines(g, Component.translatable(key), px, y, INK, 1.0F);
            if (page == SPREADS * 2) {
                drawLines(g, Component.translatable("zombicity.lore.sign").withStyle(net.minecraft.ChatFormatting.ITALIC), px, y + 6, TITLE, 1.0F);
            }
            g.drawString(font, String.valueOf(page), px + (PAGE_W - font.width(String.valueOf(page))) / 2, top + 160, 0x7A6040, false);
        }
        super.render(g, mouseX, mouseY, partial);
    }

    /** Texto centrado en la pagina; devuelve la y debajo de la ultima linea. */
    private int drawLines(GuiGraphics g, Component text, int pageX, int y, int color, float scale) {
        List<FormattedCharSequence> lines = font.split(text, PAGE_W);
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, pageX + (PAGE_W - font.width(line)) / 2, y, color, false);
            y += 10;
        }
        return y;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 262 || key == 266) { turn(1); return true; }
        if (key == 263 || key == 267) { turn(-1); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
