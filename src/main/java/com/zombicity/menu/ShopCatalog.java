package com.zombicity.menu;

import com.zombicity.ModItems;
import com.zombicity.entity.ShopType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

/** Lo que vende cada tienda, en que hueco y por cuantos Pedazos de Grieta. */
public final class ShopCatalog {
    public record Offer(int slot, Supplier<Item> item, int price) {
        public ItemStack stack() {
            return new ItemStack(item.get());
        }
    }

    // Tienda de Runas (pergaminos de un solo uso)
    private static final List<Offer> RUNIC = List.of(
            // Fila 1: consumibles
            new Offer(1, ModItems.SCROLL_HEAL, 15),
            new Offer(3, ModItems.SCROLL_REGEN, 15),
            new Offer(5, ModItems.SCROLL_ABSORPTION, 20),
            new Offer(7, ModItems.SCROLL_SPEED, 10),
            // Fila 2: fuego y hielo
            new Offer(10, ModItems.SCROLL_FIRE_1, 20),
            new Offer(11, ModItems.SCROLL_FIRE_2, 40),
            new Offer(12, ModItems.SCROLL_FIRE_3, 70),
            new Offer(14, ModItems.SCROLL_ICE_1, 20),
            new Offer(15, ModItems.SCROLL_ICE_2, 40),
            new Offer(16, ModItems.SCROLL_ICE_3, 70),
            // Fila 3: el Destino
            new Offer(22, ModItems.SCROLL_FATE, 100));

    private ShopCatalog() {}

    public static List<Offer> offers(ShopType type) {
        return type == ShopType.ARCANE ? RUNIC : List.of();
    }

    public static Offer offerAt(ShopType type, int slot) {
        for (Offer o : offers(type)) if (o.slot() == slot) return o;
        return null;
    }
}
