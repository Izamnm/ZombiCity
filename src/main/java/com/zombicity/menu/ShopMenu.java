package com.zombicity.menu;

import com.zombicity.ModItems;
import com.zombicity.ModMenus;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.entity.ShopType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;

/**
 * Tienda del explorador. Por ahora solo esta el diseno: 27 huecos de venta (vacios),
 * y si la tienda esta cerrada se puede pagar 10 diamantes o 1 diamante rojo para abrirla.
 */
public class ShopMenu extends AbstractContainerMenu {
    public static final int SALE_SLOTS = 27;
    public static final int BUTTON_PAY_DIAMONDS = 0;
    public static final int BUTTON_PAY_RED_DIAMOND = 1;
    public static final int DIAMOND_PRICE = 10;

    @Nullable
    private final ExplorerEntity explorer;
    private final ShopType type;
    private final DataSlot open = DataSlot.standalone();
    private final Container stock = new SimpleContainer(SALE_SLOTS);

    public ShopMenu(int id, Inventory inv, ExplorerEntity explorer) {
        this(id, inv, explorer, explorer.getShopType(), explorer.isShopOpen());
    }

    private ShopMenu(int id, Inventory inv, @Nullable ExplorerEntity explorer, ShopType type, boolean isOpen) {
        super(ModMenus.SHOP.get(), id);
        this.explorer = explorer;
        this.type = type;
        open.set(isOpen ? 1 : 0);
        addDataSlot(open);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new DisplaySlot(stock, col + row * 9, 8 + col * 18, 18 + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 104 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, 162));
        }
    }

    public static ShopMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        Entity entity = inv.player.level().getEntity(buf.readVarInt());
        ShopType type = ShopType.byId(buf.readVarInt());
        boolean isOpen = buf.readBoolean();
        return new ShopMenu(id, inv, entity instanceof ExplorerEntity e ? e : null, type, isOpen);
    }

    public ShopType getShopType() {
        return type;
    }

    public boolean isOpen() {
        return open.get() == 1;
    }

    @Nullable
    public ExplorerEntity getExplorer() {
        return explorer;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (isOpen() || explorer == null) return false;
        Item currency;
        int price;
        if (id == BUTTON_PAY_DIAMONDS) {
            currency = Items.DIAMOND;
            price = DIAMOND_PRICE;
        } else if (id == BUTTON_PAY_RED_DIAMOND) {
            currency = ModItems.RED_DIAMOND.get();
            price = 1;
        } else {
            return false;
        }
        boolean free = player.getAbilities().instabuild;
        Inventory inv = player.getInventory();
        if (!free && inv.countItem(currency) < price) {
            player.displayClientMessage(Component.translatable("zombicity.shop.not_enough").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!free) {
            inv.clearOrCountMatchingItems(stack -> stack.is(currency), price, player.inventoryMenu.getCraftSlots());
        }
        explorer.setShopOpen(true);
        open.set(1);
        player.level().playSound(null, explorer.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
        player.level().playSound(null, explorer.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.6F, 0.8F);
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return explorer != null && explorer.isAlive() && player.distanceToSqr(explorer) < 64.0D;
    }

    /** Hueco de venta: solo se mira, no se puede meter ni sacar nada (aun). */
    private static class DisplaySlot extends Slot {
        DisplaySlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
