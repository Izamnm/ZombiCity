package com.zombicity.menu;

import com.zombicity.ModItems;
import com.zombicity.ModMenus;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.entity.ShopType;
import com.zombicity.stats.PlayerStats;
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
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Tienda del explorador.
 * - 27 huecos de venta con lo que trae su tipo y nivel de tienda (ver {@link ShopCatalog}). Click = comprar.
 *   Si la tienda esta cerrada se abre pagando 10 diamantes o 1 diamante rojo.
 * - Aparte, siempre disponible (aunque la tienda este cerrada): las mejoras del personaje (ver {@link PlayerStats}).
 */
public class ShopMenu extends AbstractContainerMenu {
    public static final int SALE_SLOTS = 27;
    public static final int BUTTON_PAY_DIAMONDS = 0;
    public static final int BUTTON_PAY_RED_DIAMOND = 1;
    /** Botones 10..13: subir una mejora (en el orden de {@link PlayerStats.Stat}). */
    public static final int BUTTON_STAT = 10;
    public static final int DIAMOND_PRICE = 10;

    @Nullable
    private final ExplorerEntity explorer;
    private final ShopType type;
    private final int tier;
    private final Player player;
    private final DataSlot open = DataSlot.standalone();
    /** 1 mientras la espada especial siga a la venta (una por jugador). */
    private final DataSlot specialLeft = DataSlot.standalone();
    private final SwordRoll.Special special;
    /** Semilla del surtido (solo el Mercader la usa). */
    private final int seed;
    private final DataSlot[] statLevels = new DataSlot[PlayerStats.Stat.values().length];
    private final Container stock = new SimpleContainer(SALE_SLOTS);
    /** Cuantas quedan de cada hueco con limite (para este jugador en este explorador). */
    private final DataSlot[] left = new DataSlot[SALE_SLOTS];

    public ShopMenu(int id, Inventory inv, ExplorerEntity explorer) {
        this(id, inv, explorer, explorer.getShopType(), explorer.isShopOpen(), explorer.getTier(), explorer.getSpecial(inv.player.getUUID()), explorer.getStockSeed());
    }

    private ShopMenu(int id, Inventory inv, @Nullable ExplorerEntity explorer, ShopType type, boolean isOpen, int tier, SwordRoll.Special special, int seed) {
        super(ModMenus.SHOP.get(), id);
        this.seed = seed;
        this.explorer = explorer;
        this.type = type;
        this.tier = tier;
        this.special = special;
        this.player = inv.player;
        open.set(isOpen ? 1 : 0);
        addDataSlot(open);
        specialLeft.set(special.present() ? 1 : 0);
        addDataSlot(specialLeft);
        for (PlayerStats.Stat stat : PlayerStats.Stat.values()) {
            DataSlot slot = DataSlot.standalone();
            slot.set(PlayerStats.level(player, stat));
            statLevels[stat.ordinal()] = slot;
            addDataSlot(slot);
        }
        for (int i = 0; i < SALE_SLOTS; i++) {
            left[i] = DataSlot.standalone();
            addDataSlot(left[i]);
        }
        for (ShopCatalog.Offer offer : offers()) {
            stock.setItem(offer.slot(), offer.stack().get());
            if (offer.limit() > 0) left[offer.slot()].set(Math.max(0, offer.limit() - (explorer == null ? 0 : explorer.bought(player.getUUID(), offer.slot()))));
        }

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
        int tier = buf.readVarInt();
        SwordRoll.Special special = new SwordRoll.Special(buf.readVarInt(), buf.readVarInt());
        int seed = buf.readInt();
        return new ShopMenu(id, inv, entity instanceof ExplorerEntity e ? e : null, type, isOpen, tier, special, seed);
    }

    public ShopType getShopType() {
        return type;
    }

    public int getTier() {
        return tier;
    }

    /** Lo del catalogo y, si queda, la espada especial. */
    public List<ShopCatalog.Offer> offers() {
        List<ShopCatalog.Offer> offers = new java.util.ArrayList<>(ShopCatalog.offers(type, tier, seed));
        if (hasSpecial()) offers.add(specialOffer());
        return offers;
    }

    public ShopCatalog.Offer offerAt(int slot) {
        if (slot == SwordRoll.SLOT && hasSpecial()) return specialOffer();
        return ShopCatalog.offerAt(type, tier, slot, seed);
    }

    public boolean hasSpecial() {
        if (!special.present() || specialLeft.get() != 1) return false;
        // En el servidor manda el explorador (cada jugador tiene la suya, y la compra una sola vez)
        return explorer == null || player.level().isClientSide || explorer.getSpecial(player.getUUID()).present();
    }

    /** Si ya no la puede comprar, se quita de la vitrina. */
    @Override
    public void broadcastChanges() {
        // Otro jugador pago la entrada mientras mirabas: se abre para todos (y no se cobra dos veces)
        if (explorer != null && !player.level().isClientSide && open.get() == 0 && explorer.isShopOpen()) open.set(1);
        if (explorer != null && !player.level().isClientSide && specialLeft.get() == 1 && !explorer.getSpecial(player.getUUID()).present()) {
            specialLeft.set(0);
            stock.setItem(SwordRoll.SLOT, ItemStack.EMPTY);
        }
        super.broadcastChanges();
    }

    private ShopCatalog.Offer specialOffer() {
        SwordRoll.Sword sword = special.type();
        return new ShopCatalog.Offer(SwordRoll.SLOT, sword::stack, special.price());
    }

    public boolean isOpen() {
        return open.get() == 1;
    }

    /** Cuantas quedan por comprar de ese hueco (solo tiene sentido si la oferta tiene limite). */
    public int left(int slot) {
        return slot >= 0 && slot < SALE_SLOTS ? left[slot].get() : 0;
    }

    /** Nivel de la mejora (sincronizado con el cliente mientras la tienda esta abierta). */
    public int statLevel(PlayerStats.Stat stat) {
        return statLevels[stat.ordinal()].get();
    }

    @Nullable
    public ExplorerEntity getExplorer() {
        return explorer;
    }

    // ------------------------------------------------------------------ botones

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= BUTTON_STAT && id < BUTTON_STAT + PlayerStats.Stat.values().length) {
            return buyStat(player, PlayerStats.Stat.values()[id - BUTTON_STAT]);
        }
        if (isOpen() || explorer == null) return false;
        if (explorer.isShopOpen()) {
            open.set(1);
            broadcastChanges();
            return true;
        }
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

    /** Sube un nivel de una mejora del personaje. */
    public boolean buyStat(Player player, PlayerStats.Stat stat) {
        if (explorer == null) return false;
        int level = PlayerStats.level(player, stat);
        int max = PlayerStats.maxLevel(player, stat);
        if (level >= max) {
            player.displayClientMessage(Component.translatable("zombicity.stat.maxed").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        int price = stat.price(level);
        if (!pay(player, price)) return false;
        PlayerStats.setLevel(player, stat, level + 1);
        if (stat == PlayerStats.Stat.HEALTH) player.heal(1.0F);
        statLevels[stat.ordinal()].set(level + 1);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.3F);
        player.displayClientMessage(Component.translatable("zombicity.stat.up", stat.displayName(), level + 1, max)
                .withStyle(ChatFormatting.GREEN), true);
        broadcastChanges();
        return true;
    }

    /** Cobra pedazos de grieta (gratis en creativo). */
    private boolean pay(Player player, int price) {
        if (player.getAbilities().instabuild) return true;
        int shards = com.zombicity.tower.ShardWallet.get(player);
        if (shards < price) {
            player.displayClientMessage(Component.translatable("zombicity.shop.missing", price - shards).withStyle(ChatFormatting.RED), true);
            if (explorer != null) player.level().playSound(null, explorer.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, 1.0F);
            return false;
        }
        return com.zombicity.tower.ShardWallet.spend(player, price);
    }

    // ------------------------------------------------------------------ compras de la vitrina

    /** Cualquier click en un hueco de venta es una compra (y nunca se saca el objeto de exhibicion). */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < SALE_SLOTS) {
            if (!player.level().isClientSide && (clickType == ClickType.PICKUP || clickType == ClickType.QUICK_MOVE)) {
                buy(player, slotId);
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    /** Intenta comprar lo del hueco {@code slot}. Devuelve true si se compro. */
    public boolean buy(Player player, int slot) {
        ShopCatalog.Offer offer = offerAt(slot);
        if (offer == null || explorer == null) return false;
        if (!isOpen()) {
            player.displayClientMessage(Component.translatable("zombicity.shop.closed").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (offer.limit() > 0 && left(slot) <= 0) {
            player.displayClientMessage(Component.translatable("zombicity.shop.sold_out").withStyle(ChatFormatting.RED), true);
            player.level().playSound(null, explorer.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, 1.0F);
            return false;
        }
        if (!pay(player, offer.price())) return false;
        if (offer.limit() > 0) {
            explorer.addBought(player.getUUID(), slot);
            left[slot].set(left(slot) - 1);
        }
        ItemStack bought = offer.stack().get();
        if (slot == SwordRoll.SLOT && hasSpecial()) {
            // Una por jugador en cada explorador: la de los companneros sigue ahi
            specialLeft.set(0);
            stock.setItem(slot, ItemStack.EMPTY);
            explorer.sellSpecial(player.getUUID());
            player.level().playSound(null, explorer.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6F, 1.0F);
        }
        if (!player.getInventory().add(bought)) player.drop(bought, false);
        player.level().playSound(null, explorer.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.2F);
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

    /** Hueco de venta: solo se mira; para comprar se hace click (ver {@link #clicked}). */
    private class DisplaySlot extends Slot {
        DisplaySlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        /** Con la tienda cerrada la vitrina no se ve (si no, los objetos se dibujan encima de los botones de pago). */
        @Override
        public boolean isActive() {
            return isOpen();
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
