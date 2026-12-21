package com.zombicity.client.tome;

import com.zombicity.ZombiCity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Las paginas del codice: laminas dibujadas a mano y texto en el idioma de la mesa de
 * encantamientos (la fuente "alt" de Minecraft). Quien lo descifre, lee instrucciones de verdad.
 */
public class AncientTomeScreen extends Screen {
    private static final int SPREADS = 3;
    private static final int W = 256, H = 180;
    private static final int PAGE_W = 104;
    private static final int[] PAGE_X = {13, 139};
    private static final int INK = 0x3E2616;
    private static final Style ALT = Style.EMPTY.withFont(Minecraft.ALT_FONT);

    private int spread;
    private PageButton next, back;

    public AncientTomeScreen() {
        super(Component.translatable("item.zombicity.ancient_tome"));
    }

    private static ResourceLocation texture(int spread) {
        return new ResourceLocation(ZombiCity.MODID, "textures/gui/tome/spread_" + (spread + 1) + ".png");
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
        g.blit(texture(spread), left, top, 0, 0, W, H, 256, 256);
        for (int side = 0; side < 2; side++) {
            String key = "zombicity.tome." + (spread + 1) + (side == 0 ? ".left" : ".right");
            int px = left + PAGE_X[side];
            drawLines(g, Component.translatable(key + ".title").withStyle(ALT), px, top + 15, 0x7A1010, false);
            drawLines(g, Component.translatable(key + ".text").withStyle(ALT), px, top + 159, INK, true);
        }
        super.render(g, mouseX, mouseY, partial);
    }

    /** Texto centrado en la pagina; si {@code fromBottom}, la ultima linea queda en {@code y}. */
    private void drawLines(GuiGraphics g, Component text, int pageX, int y, int color, boolean fromBottom) {
        List<FormattedCharSequence> lines = font.split(text, PAGE_W);
        int lineY = fromBottom ? y - (lines.size() - 1) * 9 : y;
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, pageX + (PAGE_W - font.width(line)) / 2, lineY, color, false);
            lineY += 9;
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 262 || key == 266) { turn(1); return true; }   // derecha / re pag
        if (key == 263 || key == 267) { turn(-1); return true; }  // izquierda / av pag
        return super.keyPressed(key, scan, mods);
    }
}
