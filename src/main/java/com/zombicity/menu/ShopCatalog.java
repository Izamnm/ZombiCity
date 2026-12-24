package com.zombicity.menu;

import com.zombicity.ModItems;
import com.zombicity.entity.ShopType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Lo que vende cada tienda y por cuantos Pedazos de Grieta.
 *
 * Cada tipo de tienda sale 4 veces en la subida (cada 25 pisos), y cada vez trae cosas mejores:
 * nivel I (pisos 5-25), II (30-50), III (55-75), IV (80-100).
 *
 * Precios pensados con lo que se gana (1 jugador, ver README): ~30 pedazos hasta el piso 5,
 * ~70 hasta el 10, ~120 hasta el 15 y luego ~165 cada 5 pisos. Con eso alcanza para 1 o 2 cosas
 * buenas por tienda, y ademas compiten con las mejoras del personaje: hay que elegir.
 */
public final class ShopCatalog {
    public static final int TIERS = 4;
    /**
     * v0.8: todo cuesta 50% mas que los precios escritos abajo. Con keepInventory no se pierde nada al morir,
     * asi que comprar tiene que doler: cada tienda alcanza para 1 cosa buena, no para todo.
     */
    public static final float PRICE_SCALE = 1.5F;

    /** Escala de precios con el multiplicador de la configuracion del mundo. */
    public static float priceScale() {
        return PRICE_SCALE * (float) com.zombicity.ModConfigs.d(com.zombicity.ModConfigs.PRICE_MULTIPLIER);
    }

    /** {@code limit}: cuantas puede comprar cada jugador en cada explorador (0 = sin limite). */
    public record Offer(int slot, Supplier<ItemStack> stack, int price, int limit) {
        public Offer(int slot, Supplier<ItemStack> stack, int price) {
            this(slot, stack, price, 0);
        }
    }

    private static final Map<ShopType, List<List<Entry>>> CATALOG = new EnumMap<>(ShopType.class);

    private record Entry(Supplier<ItemStack> stack, int price, int limit) {
        Entry(Supplier<ItemStack> stack, int price) {
            this(stack, price, 0);
        }
    }

    private ShopCatalog() {}

    private static final List<Entry> SHELF = List.of(
            pot(ModItems.POTION_HEAL_SMALL, 6, 3), pot(ModItems.POTION_HEAL, 12, 2),
            pot(ModItems.POTION_STRENGTH, 20, 1), pot(ModItems.POTION_AGILITY, 10, 1));

    /** Pocion con limite de compra por jugador en cada explorador (cada 5 pisos se renueva con el siguiente). */
    private static Entry pot(Supplier<Item> item, int price, int limit) {
        return new Entry(() -> new ItemStack(item.get()), price, limit);
    }

    /** Nivel de la tienda segun el piso: 0 para los pisos 1-25, 1 para 26-50, etc. */
    public static int tierForFloor(int floor) {
        return Math.max(0, Math.min(TIERS - 1, (floor - 1) / 25));
    }

    public static List<Offer> offers(ShopType type, int tier) {
        return offers(type, tier, 0);
    }

    /** Cuantos objetos de cada tienda trae el Mercader (armas, comida, equipo, runas, pociones). */
    public static final int[] MERCHANT_MIX = {3, 2, 3, 3, 3};

    /**
     * Lo que vende una tienda. {@code seed} solo importa para el Mercader: con la misma semilla
     * (la guarda el explorador) el servidor y el cliente eligen lo mismo.
     */
    public static List<Offer> offers(ShopType type, int tier, int seed) {
        List<Entry> entries;
        if (type == ShopType.MIXED) {
            entries = merchantStock(tier, seed);
        } else {
            List<List<Entry>> tiers = catalog().get(type);
            if (tiers == null || tiers.isEmpty()) return List.of();
            entries = tiers.get(Math.max(0, Math.min(tiers.size() - 1, tier)));
        }
        // Se acomodan en filas de 7 (columnas 1 a 7), centradas; si son mas de 14 (las runas), en filas de 9:
        // la fila de abajo es del estante de pociones y de la espada especial
        List<Offer> offers = new ArrayList<>();
        int per = entries.size() > 14 ? 9 : 7;
        int rows = (entries.size() + per - 1) / per;
        for (int i = 0; i < entries.size(); i++) {
            int row = i / per;
            int inRow = row < rows - 1 ? per : entries.size() - row * per;
            int col = (9 - inRow) / 2 + i % per;
            int rowOffset = rows == 1 ? 1 : 0;
            offers.add(new Offer((row + rowOffset) * 9 + col, entries.get(i).stack(), Math.round(entries.get(i).price() * priceScale()), entries.get(i).limit()));
        }
        // Estante de pociones: todos los exploradores (menos el alquimista, que tiene todas) traen las basicas
        // en la fila de abajo, a los lados de la espada especial
        if (type != ShopType.POTIONS && type != ShopType.MIXED) {
            int[] slots = {19, 20, 24, 25};
            for (int i = 0; i < SHELF.size(); i++) {
                Entry e = SHELF.get(i);
                offers.add(new Offer(slots[i], e.stack(), Math.round(e.price() * priceScale()), e.limit()));
            }
        }
        return offers;
    }

    public static Offer offerAt(ShopType type, int tier, int slot) {
        return offerAt(type, tier, slot, 0);
    }

    public static Offer offerAt(ShopType type, int tier, int slot, int seed) {
        for (Offer o : offers(type, tier, seed)) if (o.slot() == slot) return o;
        return null;
    }

    /** Un poco de cada una de las 5 tiendas, elegido al azar (del nivel mas alto que haya para ese piso). */
    private static List<Entry> merchantStock(int tier, int seed) {
        java.util.Random random = new java.util.Random(seed * 31L + 7);
        List<Entry> stock = new ArrayList<>();
        for (int i = 0; i < ShopType.ROTATING; i++) {
            List<List<Entry>> tiers = catalog().get(ShopType.values()[i]);
            if (tiers == null || tiers.isEmpty()) continue;
            List<Entry> pool = new ArrayList<>(tiers.get(Math.max(0, Math.min(tiers.size() - 1, tier))));
            java.util.Collections.shuffle(pool, random);
            stock.addAll(pool.subList(0, Math.min(MERCHANT_MIX[i], pool.size())));
        }
        return stock;
    }

    // ------------------------------------------------------------------ ayudantes

    private static Entry e(ItemLike item, int count, int price) {
        return new Entry(() -> new ItemStack(item, count), price);
    }

    private static Entry e(ItemLike item, int price) {
        return e(item, 1, price);
    }

    /** Objeto encantado: pares (encantamiento, nivel). */
    private static Entry ench(ItemLike item, int price, Object... enchants) {
        return new Entry(() -> {
            ItemStack stack = new ItemStack(item);
            for (int i = 0; i < enchants.length; i += 2) stack.enchant((Enchantment) enchants[i], (Integer) enchants[i + 1]);
            return stack;
        }, price);
    }

    private static Entry potion(Item item, Potion potion, int price) {
        return new Entry(() -> PotionUtils.setPotion(new ItemStack(item), potion), price);
    }

    private static Entry limited(Entry e, int limit) {
        return new Entry(e.stack(), e.price(), limit);
    }

    private static Entry rune(Supplier<Item> item, int price) {
        return new Entry(() -> new ItemStack(item.get()), price);
    }

    @SafeVarargs
    private static List<List<Entry>> tiers(List<Entry>... tiers) {
        return List.of(tiers);
    }

    // ------------------------------------------------------------------ catalogo

    private static synchronized Map<ShopType, List<List<Entry>>> catalog() {
        if (!CATALOG.isEmpty()) return CATALOG;
        Enchantment sharp = Enchantments.SHARPNESS, smite = Enchantments.SMITE, fire = Enchantments.FIRE_ASPECT,
                unb = Enchantments.UNBREAKING, mend = Enchantments.MENDING, power = Enchantments.POWER_ARROWS,
                flame = Enchantments.FLAMING_ARROWS, punch = Enchantments.PUNCH_ARROWS, inf = Enchantments.INFINITY_ARROWS,
                quick = Enchantments.QUICK_CHARGE, multi = Enchantments.MULTISHOT, prot = Enchantments.ALL_DAMAGE_PROTECTION,
                feather = Enchantments.FALL_PROTECTION, sweep = Enchantments.SWEEPING_EDGE, knock = Enchantments.KNOCKBACK;

        CATALOG.put(ShopType.WEAPONS, tiers(
                // I (piso 5): ~30 pedazos
                List.of(e(Items.IRON_SWORD, 12), e(Items.IRON_AXE, 14), ench(Items.IRON_SWORD, 22, sharp, 1),
                        e(Items.BOW, 10), ench(Items.BOW, 18, power, 1), e(Items.ARROW, 16, 4),
                        e(Items.CROSSBOW, 14), e(Items.SHIELD, 8)),
                // II (piso 30)
                List.of(e(Items.DIAMOND_SWORD, 45), ench(Items.DIAMOND_SWORD, 70, sharp, 2), ench(Items.DIAMOND_SWORD, 75, smite, 3),
                        e(Items.DIAMOND_AXE, 50), ench(Items.BOW, 55, power, 3), ench(Items.CROSSBOW, 55, quick, 2),
                        e(Items.ARROW, 32, 6), e(Items.SPECTRAL_ARROW, 16, 12), ench(Items.SHIELD, 25, unb, 3)),
                // III (piso 55)
                List.of(ench(Items.DIAMOND_SWORD, 110, sharp, 4, fire, 1), ench(Items.DIAMOND_SWORD, 100, smite, 5),
                        ench(Items.DIAMOND_AXE, 110, sharp, 4), ench(Items.BOW, 110, power, 5, flame, 1),
                        ench(Items.CROSSBOW, 100, multi, 1, quick, 3), e(Items.ARROW, 64, 10), e(Items.SPECTRAL_ARROW, 32, 20)),
                // IV (piso 80)
                List.of(ench(Items.NETHERITE_SWORD, 160, sharp, 5, fire, 2, sweep, 3, unb, 3),
                        ench(Items.NETHERITE_SWORD, 150, smite, 5, knock, 2, unb, 3),
                        ench(Items.NETHERITE_AXE, 160, sharp, 5, unb, 3),
                        ench(Items.BOW, 150, power, 5, flame, 1, punch, 2, inf, 1),
                        ench(Items.CROSSBOW, 130, multi, 1, quick, 3, unb, 3), e(Items.ARROW, 64, 8), e(Items.SPECTRAL_ARROW, 64, 30))));

        CATALOG.put(ShopType.FOOD, tiers(
                // I (piso 10): ~70 pedazos
                List.of(e(Items.BREAD, 8, 5), e(Items.BAKED_POTATO, 12, 6), e(Items.COOKED_BEEF, 8, 10),
                        e(Items.COOKED_PORKCHOP, 8, 10), e(Items.PUMPKIN_PIE, 4, 6), e(Items.HONEY_BOTTLE, 3, 6),
                        e(Items.GOLDEN_CARROT, 6, 15), e(Items.GOLDEN_APPLE, 25)),
                // II (piso 35)
                List.of(e(Items.COOKED_BEEF, 16, 12), e(Items.RABBIT_STEW, 1, 4), e(Items.CAKE, 8),
                        e(Items.GOLDEN_CARROT, 16, 30), e(Items.GOLDEN_APPLE, 2, 40), e(Items.GOLDEN_APPLE, 4, 75)),
                // III (piso 60)
                List.of(e(Items.COOKED_BEEF, 32, 18), e(Items.GOLDEN_CARROT, 32, 45), e(Items.GOLDEN_APPLE, 4, 70),
                        e(Items.ENCHANTED_GOLDEN_APPLE, 160)),
                // IV (piso 85)
                List.of(e(Items.COOKED_BEEF, 64, 25), e(Items.GOLDEN_CARROT, 64, 70), e(Items.GOLDEN_APPLE, 8, 120),
                        e(Items.ENCHANTED_GOLDEN_APPLE, 140))));

        CATALOG.put(ShopType.EQUIPMENT, tiers(
                // I (piso 15): ~120 pedazos -> casi un juego de hierro
                List.of(e(Items.IRON_HELMET, 18), e(Items.IRON_CHESTPLATE, 30), e(Items.IRON_LEGGINGS, 26),
                        e(Items.IRON_BOOTS, 14), ench(Items.IRON_CHESTPLATE, 50, prot, 2), ench(Items.IRON_BOOTS, 30, feather, 3)),
                // II (piso 40)
                List.of(e(Items.DIAMOND_HELMET, 45), e(Items.DIAMOND_CHESTPLATE, 75), e(Items.DIAMOND_LEGGINGS, 65),
                        e(Items.DIAMOND_BOOTS, 40), ench(Items.IRON_CHESTPLATE, 70, prot, 4, unb, 2)),
                // III (piso 65)
                List.of(ench(Items.DIAMOND_HELMET, 75, prot, 4, unb, 3), ench(Items.DIAMOND_CHESTPLATE, 120, prot, 4, unb, 3),
                        ench(Items.DIAMOND_LEGGINGS, 105, prot, 4, unb, 3), ench(Items.DIAMOND_BOOTS, 75, prot, 4, feather, 4, unb, 3),
                        e(Items.TOTEM_OF_UNDYING, 150)),
                // IV (piso 90)
                List.of(ench(Items.NETHERITE_HELMET, 110, prot, 4, unb, 3, mend, 1),
                        ench(Items.NETHERITE_CHESTPLATE, 170, prot, 4, unb, 3, mend, 1),
                        ench(Items.NETHERITE_LEGGINGS, 150, prot, 4, unb, 3, mend, 1),
                        ench(Items.NETHERITE_BOOTS, 110, prot, 4, feather, 4, unb, 3, mend, 1),
                        e(Items.TOTEM_OF_UNDYING, 130))));

        // Runas: las mismas en los 4 niveles
        List<Entry> runes = List.of(
                rune(ModItems.RUNE_HEAL, 15), rune(ModItems.RUNE_REGEN, 15), rune(ModItems.RUNE_ABSORPTION, 20),
                rune(ModItems.RUNE_SPEED, 10), rune(ModItems.RUNE_FIRE_1, 20), rune(ModItems.RUNE_FIRE_2, 40),
                rune(ModItems.RUNE_FIRE_3, 70), rune(ModItems.RUNE_ICE_1, 20), rune(ModItems.RUNE_ICE_2, 40),
                rune(ModItems.RUNE_ICE_3, 70), rune(ModItems.RUNE_WOLVES, 45), rune(ModItems.RUNE_FATE, 100),
                rune(ModItems.RUNE_LIGHTNING, 50), rune(ModItems.RUNE_EARTH, 45), rune(ModItems.RUNE_VORTEX, 65),
                rune(ModItems.RUNE_BARRIER, 50), rune(ModItems.RUNE_METEOR, 85));
        CATALOG.put(ShopType.ARCANE, tiers(runes));

        // Alquimista: las pociones de La Grieta (click derecho, al instante). Las fuertes desde el piso 50
        CATALOG.put(ShopType.POTIONS, tiers(
                List.of(pot(ModItems.POTION_HEAL_SMALL, 5, 5), pot(ModItems.POTION_HEAL, 10, 3), pot(ModItems.POTION_STRENGTH, 18, 2),
                        pot(ModItems.POTION_AGILITY, 8, 2), pot(ModItems.POTION_LUCK, 20, 1), pot(ModItems.POTION_MYSTERY, 10, 2),
                        pot(ModItems.POTION_INVULNERABLE, 45, 1), limited(potion(Items.POTION, Potions.FIRE_RESISTANCE, 12), 2),
                        limited(potion(Items.POTION, Potions.NIGHT_VISION, 6), 2)),
                List.of(pot(ModItems.POTION_HEAL_SMALL, 5, 5), pot(ModItems.POTION_HEAL, 10, 3), pot(ModItems.POTION_HEAL_BIG, 25, 1),
                        pot(ModItems.POTION_STRENGTH, 18, 2), pot(ModItems.POTION_FURY, 35, 1), pot(ModItems.POTION_AGILITY, 8, 2),
                        pot(ModItems.POTION_AGILITY_BIG, 18, 1), pot(ModItems.POTION_LUCK, 20, 1), pot(ModItems.POTION_LUCK_BIG, 40, 1),
                        pot(ModItems.POTION_MYSTERY, 10, 2), pot(ModItems.POTION_INVULNERABLE, 45, 1),
                        limited(potion(Items.POTION, Potions.LONG_FIRE_RESISTANCE, 15), 2), limited(potion(Items.POTION, Potions.NIGHT_VISION, 6), 2))));
        return CATALOG;
    }
}
