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
    private static final int STATS_W = 132, STATS_H = 124, STATS_GAP = 4;
    private static final ItemStack[] STAT_ICONS = {
            new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.IRON_SWORD),
            new ItemStack(Items.SUGAR), new ItemStack(Items.ENCHANTED_BOOK)};
    private Button payDiamonds;
    private Button payRedDiamond;
    private final Button[] statButtons = new Button[PlayerStats.Stat.values().length];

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
        payDiamonds = addRenderableWidget(Button.builder(
                        Component.translatable("zombicity.shop.pay_diamonds", ShopMenu.DIAMOND_PRICE),
                        b -> pressButton(ShopMenu.BUTTON_PAY_DIAMONDS))
                .bounds(leftPos + 18, topPos + 36, 140, 16).build());
        payRedDiamond = addRenderableWidget(Button.builder(
                        Component.translatable("zombicity.shop.pay_red_diamond"),
                        b -> pressButton(ShopMenu.BUTTON_PAY_RED_DIAMOND))
                .bounds(leftPos + 18, topPos + 54, 140, 16).build());
        for (PlayerStats.Stat stat : PlayerStats.Stat.values()) {
            int i = stat.ordinal();
            statButtons[i] = addRenderableWidget(Button.builder(Component.literal("+"), b -> pressButton(ShopMenu.BUTTON_STAT + i))
                    .bounds(statsX() + STATS_W - 38, statRowY(i) + 4, 32, 14).build());
        }
        updateButtons();
    }

    private int statsX() {
        return leftPos + imageWidth + STATS_GAP;
    }

    private int statRowY(int i) {
        return topPos + 18 + i * 26;
    }

    private void pressButton(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    private int shards() {
        return minecraft != null && minecraft.player != null ? minecraft.player.getInventory().countItem(ModItems.GRIETA_SHARD.get()) : 0;
    }

    private boolean free() {
        return minecraft != null && minecraft.player != null && minecraft.player.getAbilities().instabuild;
    }

    private void updateButtons() {
        boolean closed = !menu.isOpen();
        payDiamonds.visible = closed;
        payRedDiamond.visible = closed;
        for (PlayerStats.Stat stat : PlayerStats.Stat.values()) {
            Button b = statButtons[stat.ordinal()];
            int level = menu.statLevel(stat);
            boolean maxed = level >= stat.maxLevel;
            int price = maxed ? 0 : stat.price(level);
            b.setMessage(maxed ? Component.translatable("zombicity.stat.max") : Component.literal(String.valueOf(price)));
            b.active = !maxed && (free() || shards() >= price);
            List<Component> tip = new ArrayList<>();
            tip.add(stat.displayName());
            tip.add(Component.translatable("zombicity.stat." + stat.id + ".desc").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("zombicity.stat.now", stat.effect(level)).withStyle(ChatFormatting.WHITE));
            if (!maxed) {
                tip.add(Component.translatable("zombicity.stat.next", stat.effect(level + 1)).withStyle(ChatFormatting.GREEN));
                tip.add(Component.translatable("zombicity.shop.price", price).withStyle(ChatFormatting.RED));
            }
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
                g.fill(x - 1, y - 1, x + 17, y + 17, !free() && shards < offer.price() ? 0x60FF2020 : 0x4020FF60);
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
        int sx = statsX(), sy = topPos;
        g.fill(sx, sy, sx + STATS_W, sy + STATS_H, 0xFF140606);
        g.fill(sx + 1, sy + 1, sx + STATS_W - 1, sy + STATS_H - 1, 0xFFE6BE5A);
        g.fill(sx + 2, sy + 2, sx + STATS_W - 2, sy + STATS_H - 2, 0xFF461C16);
        for (PlayerStats.Stat stat : PlayerStats.Stat.values()) {
            int i = stat.ordinal();
            int ry = statRowY(i);
            g.fill(sx + 5, ry, sx + STATS_W - 5, ry + 22, 0xFF230C0A);
            g.renderItem(STAT_ICONS[i], sx + 8, ry + 3);
            int level = menu.statLevel(stat);
            g.drawString(font, stat.displayName(), sx + 27, ry + 3, 0xFFFFFF, false);
            g.drawString(font, level + "/" + stat.maxLevel, sx + 27, ry + 12, 0xC9B79C, false);
            // barrita de progreso
            int barX = sx + 55, barW = STATS_W - 55 - 42;
            g.fill(barX, ry + 14, barX + barW, ry + 17, 0xFF3A1A14);
            g.fill(barX, ry + 14, barX + barW * level / stat.maxLevel, ry + 17, 0xFF000000 | colorOf(stat));
        }
    }

    private static int colorOf(PlayerStats.Stat stat) {
        Integer c = stat.color.getColor();
        return c == null ? 0xFFFFFF : c;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xF0D9A0, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xC9B79C, false);
        g.renderItem(new ItemStack(ModItems.GRIETA_SHARD.get()), 7, 74);
        g.drawString(font, Component.translatable("zombicity.shop.shards", shards()), 27, 79, 0xFF6B6B, false);
        if (menu.isOpen() && menu.offers().isEmpty()) {
            Component soon = Component.translatable("zombicity.shop.coming_soon");
            g.drawString(font, soon, (imageWidth - font.width(soon)) / 2, 40, 0x8A7B66, false);
        }
        // Titulo del panel de mejoras
        Component statsTitle = Component.translatable("zombicity.stat.title");
        int sxRel = imageWidth + STATS_GAP;
        g.drawString(font, statsTitle, sxRel + (STATS_W - font.width(statsTitle)) / 2, 6, 0xF0D9A0, false);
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
