package com.zombicity.client;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.menu.ShopCatalog;
import com.zombicity.menu.ShopMenu;
import com.zombicity.stats.PlayerStats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Pantalla de la tienda del explorador: retrato a la izquierda, vitrina en el centro
 * y las mejoras del personaje a la derecha (siempre disponibles).
 */
public class ShopScreen extends AbstractContainerScreen<ShopMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(ZombiCity.MODID, "textures/gui/shop.png");
    private static final int PORTRAIT_W = 64, PORTRAIT_H = 92;
    private static final int STATS_W = StatPanel.W, STATS_GAP = 4;
    private static final ItemStack SHARD_ICON = new ItemStack(ModItems.GRIETA_SHARD.get());
    private Button payDiamonds;
    private Button payRedDiamond;
    private final ShopButton[] statButtons = new ShopButton[PlayerStats.Stat.values().length];

    public ShopScreen(ShopMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 186;
        inventoryLabelY = 93;
    }

    @Override
    protected void init() {
        super.init();
        // Centrar todo el conjunto (retrato + tienda + mejoras)
        leftPos -= (STATS_W + STATS_GAP - PORTRAIT_W - 4) / 2;
        payDiamonds = addRenderableWidget(new ShopButton(leftPos + 18, topPos + 35, 140, 17,
                Component.translatable("zombicity.shop.pay_diamonds", ShopMenu.DIAMOND_PRICE),
                b -> pressButton(ShopMenu.BUTTON_PAY_DIAMONDS)).icon(new ItemStack(Items.DIAMOND)));
        payRedDiamond = addRenderableWidget(new ShopButton(leftPos + 18, topPos + 54, 140, 17,
                Component.translatable("zombicity.shop.pay_red_diamond"),
                b -> pressButton(ShopMenu.BUTTON_PAY_RED_DIAMOND)).icon(new ItemStack(ModItems.RED_DIAMOND.get())));
        for (PlayerStats.Stat stat : PlayerStats.Stat.values()) {
            int i = stat.ordinal();
            statButtons[i] = addRenderableWidget(new ShopButton(StatPanel.buttonX(statsX()), StatPanel.buttonY(topPos, i),
                    StatPanel.BUTTON_W, StatPanel.BUTTON_H, Component.literal("+"), b -> pressButton(ShopMenu.BUTTON_STAT + i)));
        }
        updateButtons();
    }

    private int statsX() {
        return leftPos + imageWidth + STATS_GAP;
    }

    private void pressButton(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    private int shards() {
        return minecraft != null && minecraft.player != null ? com.zombicity.tower.ShardWallet.get(minecraft.player) : 0;
    }

    private boolean free() {
        return minecraft != null && minecraft.player != null && minecraft.player.getAbilities().instabuild;
    }

    private void updateButtons() {
        boolean closed = !menu.isOpen();
        payDiamonds.visible = closed;
        payRedDiamond.visible = closed;
        for (PlayerStats.Stat stat : PlayerStats.Stat.values()) {
            ShopButton b = statButtons[stat.ordinal()];
            int level = menu.statLevel(stat);
            boolean maxed = level >= com.zombicity.stats.PlayerStats.maxLevel(stat, com.zombicity.network.ClientGrietaState.statsDoubled());
            int price = maxed ? 0 : stat.price(level);
            b.setMessage(maxed ? Component.translatable("zombicity.stat.max") : Component.literal(String.valueOf(price)));
            b.icon(maxed ? null : SHARD_ICON);
            b.active = !maxed && (free() || shards() >= price);
            List<Component> tip = StatPanel.tooltip(stat, level, true);
            if (!maxed) tip.add(Component.translatable(b.active ? "zombicity.stat.click" : "zombicity.stat.poor")
                    .withStyle(b.active ? ChatFormatting.YELLOW : ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            MutableTooltip.set(b, tip);
        }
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
        // Explicacion de la mejora al pasar por su fila (el boton ya tiene la suya)
        int row = StatPanel.rowAt(statsX(), topPos, mouseX, mouseY);
        if (row >= 0 && mouseX < StatPanel.buttonX(statsX()) - 2) {
            PlayerStats.Stat stat = PlayerStats.Stat.values()[row];
            g.renderComponentTooltip(font, StatPanel.tooltip(stat, menu.statLevel(stat), true), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (menu.isOpen()) {
            // Lo que no te alcanza se ve en rojo
            int shards = shards();
            for (ShopCatalog.Offer offer : menu.offers()) {
                Slot slot = menu.getSlot(offer.slot());
                int x = leftPos + slot.x, y = topPos + slot.y;
                if (offer.slot() == com.zombicity.menu.SwordRoll.SLOT) {
                    // La espada especial: marco dorado que late
                    float pulse = 0.5F + 0.5F * net.minecraft.util.Mth.sin((System.currentTimeMillis() % 100000L) / 250.0F);
                    int gold = ((int) (0x90 + 0x60 * pulse) << 24) | 0xFFC020;
                    g.fill(x - 2, y - 2, x + 18, y + 18, gold);
                    g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF2A0C08);
                }
                boolean soldOut = offer.limit() > 0 && menu.left(offer.slot()) <= 0;
                g.fill(x - 1, y - 1, x + 17, y + 17, soldOut ? 0x80101010 : !free() && shards < offer.price() ? 0x60FF2020 : 0x4020FF60);
            }
        } else {
            // Tienda cerrada: se oscurecen los huecos y encima van los botones de pago
            g.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 71, 0xD0140404);
            Component closed = Component.translatable("zombicity.shop.closed");
            g.drawString(font, closed, leftPos + (imageWidth - font.width(closed)) / 2, topPos + 23, 0xFF5555, false);
        }

        // Retrato del explorador
        int px = leftPos - PORTRAIT_W - 4, py = topPos;
        g.blit(TEXTURE, px, py, 180, 0, PORTRAIT_W, PORTRAIT_H);
        ExplorerEntity explorer = menu.getExplorer();
        if (explorer != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, px + PORTRAIT_W / 2, py + 82, 34,
                    px + PORTRAIT_W / 2 - mouseX, py + 30 - mouseY, explorer);
        }

        // Panel de mejoras (mismos colores que la textura de la tienda)
        StatPanel.render(g, font, statsX(), topPos, menu::statLevel, true, Component.translatable("zombicity.stat.how"));
    }

    /** Encima de los objetos: lo agotado se tapa y las pociones muestran cuantas quedan. */
    private void renderStockOverlay(GuiGraphics g) {
        if (!menu.isOpen()) return;
        for (ShopCatalog.Offer offer : menu.offers()) {
            if (offer.limit() <= 0) continue;
            Slot slot = menu.getSlot(offer.slot());
            int x = slot.x, y = slot.y, n = menu.left(offer.slot());
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            if (n <= 0) {
                g.fill(x, y, x + 16, y + 16, 0xB0140404);
                g.drawString(font, "x", x + 5, y + 4, 0xFF5555, true);
            } else {
                String s = String.valueOf(n);
                g.pose().translate(x + 1, y + 1, 0);
                g.pose().scale(0.75F, 0.75F, 1);
                g.fill(-1, -1, font.width(s) + 1, 8, 0xC0140404);
                g.drawString(font, s, 0, 0, n == 1 ? 0xFFD54A : 0x9CFF9C, false);
            }
            g.pose().popPose();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        renderStockOverlay(g);
        g.drawString(font, title, 8, 6, 0xF0D9A0, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xC9B79C, false);
        g.renderItem(new ItemStack(ModItems.GRIETA_SHARD.get()), 7, 74);
        g.drawString(font, Component.translatable("zombicity.shop.shards", shards()), 27, 79, 0xFF6B6B, false);
        if (menu.isOpen() && menu.offers().isEmpty()) {
            Component soon = Component.translatable("zombicity.shop.coming_soon");
            g.drawString(font, soon, (imageWidth - font.width(soon)) / 2, 40, 0x8A7B66, false);
        }
    }

    /** El precio va en el tooltip del objeto. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (hoveredSlot != null && hoveredSlot.index < ShopMenu.SALE_SLOTS) {
            ShopCatalog.Offer offer = menu.offerAt(hoveredSlot.index);
            if (offer != null) {
                lines.add(Component.empty());
                if (offer.slot() == com.zombicity.menu.SwordRoll.SLOT) {
                    lines.add(Component.translatable("zombicity.shop.unique").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                }
                lines.add(Component.translatable("zombicity.shop.price", offer.price()).withStyle(ChatFormatting.RED));
                if (offer.limit() > 0) {
                    int n = menu.left(offer.slot());
                    lines.add(n > 0 ? Component.translatable("zombicity.shop.left", n, offer.limit()).withStyle(ChatFormatting.YELLOW)
                            : Component.translatable("zombicity.shop.sold_out").withStyle(ChatFormatting.DARK_RED));
                }
                lines.add(Component.translatable(menu.isOpen() ? "zombicity.shop.click_to_buy" : "zombicity.shop.closed")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }
        return lines;
    }

    /** Tooltip de varias lineas para un boton (solo se recrea si cambio el texto). */
    private static final class MutableTooltip {
        private static final java.util.Map<Button, String> LAST = new java.util.WeakHashMap<>();

        static void set(Button b, List<Component> lines) {
            net.minecraft.network.chat.MutableComponent all = Component.empty();
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) all.append("\n");
                all.append(lines.get(i));
            }
            String text = all.getString();
            if (!text.equals(LAST.get(b))) {
                LAST.put(b, text);
                b.setTooltip(Tooltip.create(all));
            }
        }
    }
}
