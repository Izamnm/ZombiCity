package com.zombicity.client;

import com.zombicity.ModItems;
import com.zombicity.network.ClientGrietaState;
import com.zombicity.stats.PlayerStats;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Tus stats, desde el inventario: niveles de mejora, lo que dan y tus pedazos. Se suben con cualquier explorador. */
public class StatsScreen extends Screen {
    private static final int PORTRAIT_W = 64;
    @Nullable
    private final Screen parent;
    private int left, top;

    public StatsScreen(@Nullable Screen parent) {
        super(Component.translatable("zombicity.stat.screen"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int total = PORTRAIT_W + 4 + StatPanel.W;
        left = (width - total) / 2 + PORTRAIT_W + 4;
        top = (height - StatPanel.H - 26) / 2;
        addRenderableWidget(new ShopButton(left + StatPanel.W - 80, top + StatPanel.H + 4, 80, 20,
                Component.translatable("zombicity.stat.back"), b -> onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        StatPanel.render(g, font, left, top, s -> ClientGrietaState.stat(s.ordinal()), false,
                Component.translatable("zombicity.stat.where"));
        // Tu personaje y tus pedazos a la izquierda
        int px = left - PORTRAIT_W - 4, py = top;
        g.fill(px, py, px + PORTRAIT_W, py + 112, 0xFF140606);
        g.fill(px + 1, py + 1, px + PORTRAIT_W - 1, py + 111, ShopButton.GOLD);
        g.fill(px + 2, py + 2, px + PORTRAIT_W - 2, py + 110, 0xFF2A0C08);
        if (minecraft != null && minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, px + PORTRAIT_W / 2, py + 82, 32,
                    px + PORTRAIT_W / 2 - mouseX, py + 30 - mouseY, minecraft.player);
        }
        g.renderItem(new ItemStack(ModItems.GRIETA_SHARD.get()), px + 4, py + 90);
        g.drawString(font, String.valueOf(ClientGrietaState.shards()), px + 22, py + 94, 0xFF6B6B, true);
        super.render(g, mouseX, mouseY, partialTick);
        int row = StatPanel.rowAt(left, top, mouseX, mouseY);
        if (row >= 0) {
            PlayerStats.Stat stat = PlayerStats.Stat.values()[row];
            g.renderComponentTooltip(font, StatPanel.tooltip(stat, ClientGrietaState.stat(row), false), mouseX, mouseY);
        }
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
