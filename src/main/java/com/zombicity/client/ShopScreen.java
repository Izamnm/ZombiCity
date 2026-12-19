package com.zombicity.client;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.menu.ShopMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Pantalla de la tienda del explorador. */
public class ShopScreen extends AbstractContainerScreen<ShopMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(ZombiCity.MODID, "textures/gui/shop.png");
    private static final int PORTRAIT_W = 64, PORTRAIT_H = 92;
    private Button payDiamonds;
    private Button payRedDiamond;

    public ShopScreen(ShopMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 186;
        inventoryLabelY = 93;
    }

    @Override
    protected void init() {
        super.init();
        payDiamonds = addRenderableWidget(Button.builder(
                        Component.translatable("zombicity.shop.pay_diamonds", ShopMenu.DIAMOND_PRICE),
                        b -> pay(ShopMenu.BUTTON_PAY_DIAMONDS))
                .bounds(leftPos + 18, topPos + 36, 140, 16).build());
        payRedDiamond = addRenderableWidget(Button.builder(
                        Component.translatable("zombicity.shop.pay_red_diamond"),
                        b -> pay(ShopMenu.BUTTON_PAY_RED_DIAMOND))
                .bounds(leftPos + 18, topPos + 54, 140, 16).build());
        updateButtons();
    }

    private void pay(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    private void updateButtons() {
        boolean closed = !menu.isOpen();
        payDiamonds.visible = closed;
        payRedDiamond.visible = closed;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (!menu.isOpen()) {
            // Tienda cerrada: se oscurecen los huecos y encima van los botones de pago
            g.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 71, 0xD0140404);
            Component closed = Component.translatable("zombicity.shop.closed");
            g.drawString(font, closed, leftPos + (imageWidth - font.width(closed)) / 2, topPos + 23, 0xFF5555, false);
        }
        int px = leftPos - PORTRAIT_W - 4, py = topPos;
        g.blit(TEXTURE, px, py, 180, 0, PORTRAIT_W, PORTRAIT_H);
        ExplorerEntity explorer = menu.getExplorer();
        if (explorer != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, px + PORTRAIT_W / 2, py + 82, 34,
                    px + PORTRAIT_W / 2 - mouseX, py + 30 - mouseY, explorer);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xF0D9A0, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xC9B79C, false);

        // Pedazos de grieta del jugador
        int shards = 0;
        if (minecraft != null && minecraft.player != null) shards = minecraft.player.getInventory().countItem(ModItems.GRIETA_SHARD.get());
        g.renderItem(new ItemStack(ModItems.GRIETA_SHARD.get()), 7, 74);
        g.drawString(font, Component.translatable("zombicity.shop.shards", shards), 27, 79, 0xFF6B6B, false);

        if (menu.isOpen()) {
            Component soon = Component.translatable("zombicity.shop.coming_soon");
            g.drawString(font, soon, (imageWidth - font.width(soon)) / 2, 40, 0x8A7B66, false);
        }
    }
}
