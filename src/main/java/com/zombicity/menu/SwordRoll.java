package com.zombicity.menu;

import com.zombicity.ModItems;
import com.zombicity.entity.ShopType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * Las espadas de La Grieta no estan en los catalogos: cada explorador, al llegar, tira los dados y a veces
 * trae una espada (hueco del centro de la fila de abajo).
 * En equipo cada jugador tiene su propia tirada: con 1, 2, 3 o 4 jugadores cada quien tiene las mismas
 * probabilidades que subiendo solo, ve SU espada y nadie se la puede ganar. Se compra una vez por explorador.
 *
 * - Nivel de la tienda: las tiendas de mas arriba traen espadas mejores.
 * - Tipo: la tienda de armas trae espada mucho mas seguido que las demas.
 * - Dificultad del mundo: en dificil salen menos y cuestan mas; en facil, al reves.
 * - Suerte del jugador (pocion de suerte, atributo Suerte): sube la probabilidad y empuja hacia las mas raras.
 */
public final class SwordRoll {
    /** Hueco de la vitrina donde va la espada (fila de abajo, al centro): los catalogos nunca lo usan. */
    public static final int SLOT = 22;

    public enum Sword {
        RUSTY_FANG(ModItems.RUSTY_FANG, 90),
        VAMPIRE(ModItems.VAMPIRE_SWORD, 480),
        BLAZE(ModItems.BLAZE_OBSIDIAN_SWORD, 520),
        RUBY(ModItems.RUBY_SWORD, 800),
        WITHER(ModItems.WITHER_SWORD, 1100),
        CRIMSON(ModItems.CRIMSON_KATANA, 650),
        VOID(ModItems.VOID_EDGE, 1000),
        SOVEREIGN(ModItems.SOVEREIGN_BLADE, 1300);

        public final Supplier<Item> item;
        public final int basePrice;

        Sword(Supplier<Item> item, int basePrice) {
            this.item = item;
            this.basePrice = basePrice;
        }

        public ItemStack stack() {
            return new ItemStack(item.get());
        }

        public static Sword byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : null;
        }
    }

    /** Peso de cada espada (en el orden de {@link Sword}) segun el nivel de la tienda. */
    private static final int[][] WEIGHTS = {
            // oxidado, vampiro, ignea, rubi, wither, katana, vacio, soberana
            {70, 18, 12, 0, 0, 4, 0, 0},     // I   (pisos 5-25)
            {25, 28, 28, 8, 2, 14, 4, 0},    // II  (30-50)
            {8, 20, 20, 22, 14, 14, 12, 6},  // III (55-75)
            {0, 12, 12, 26, 26, 12, 18, 16}, // IV  (80-100)
    };
    /** Probabilidad base de que el explorador traiga espada, segun el nivel. */
    private static final float[] BASE_CHANCE = {0.22F, 0.30F, 0.38F, 0.46F};
    private static final float WEAPONS_BONUS = 2.0F;

    public record Special(int sword, int price) {
        public static final Special NONE = new Special(-1, 0);

        public boolean present() {
            return Sword.byId(sword) != null;
        }

        public Sword type() {
            return Sword.byId(sword);
        }
    }

    private SwordRoll() {}

    public static float chance(ShopType type, int tier, Difficulty difficulty, float luck) {
        float c = BASE_CHANCE[Mth.clamp(tier, 0, 3)] * (type == ShopType.WEAPONS ? WEAPONS_BONUS : 1.0F) * chanceFactor(difficulty);
        c *= 1.0F + 0.2F * Mth.clamp(luck, -4.0F, 5.0F);
        return Mth.clamp(c, 0.0F, 0.95F);
    }

    public static float chanceFactor(Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL, EASY -> 1.2F;
            case NORMAL -> 1.0F;
            case HARD -> 0.75F;
        };
    }

    public static float priceFactor(Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL, EASY -> 0.85F;
            case NORMAL -> 1.0F;
            case HARD -> 1.25F;
        };
    }

    public static int price(Sword sword, Difficulty difficulty) {
        return Math.round(sword.basePrice * priceFactor(difficulty) * (float) com.zombicity.ModConfigs.d(com.zombicity.ModConfigs.PRICE_MULTIPLIER));
    }

    /** Peso de cada espada con la suerte: cada punto de suerte hace mas probables las de mas abajo en la lista. */
    public static float[] weights(int tier, float luck) {
        int[] base = WEIGHTS[Mth.clamp(tier, 0, 3)];
        float boost = 1.0F + 0.35F * Mth.clamp(luck, 0.0F, 5.0F);
        float[] w = new float[base.length];
        // (escalado para que la ultima reciba el mismo empujon que antes con 5 espadas, aunque ahora haya mas)
        for (int i = 0; i < base.length; i++) w[i] = base[i] * (float) Math.pow(boost, i * 4.0D / (base.length - 1));
        return w;
    }

    public static Special roll(RandomSource random, ShopType type, int tier, Difficulty difficulty, float luck) {
        if (random.nextFloat() >= chance(type, tier, difficulty, luck)) return Special.NONE;
        Sword sword = pick(random, tier, luck);
        return new Special(sword.ordinal(), price(sword, difficulty));
    }

    public static Sword pick(RandomSource random, int tier, float luck) {
        float[] w = weights(tier, luck);
        float total = 0;
        for (float v : w) total += v;
        float r = random.nextFloat() * total;
        for (int i = 0; i < w.length; i++) {
            r -= w[i];
            if (r < 0 && w[i] > 0) return Sword.values()[i];
        }
        return Sword.values()[0];
    }
}
