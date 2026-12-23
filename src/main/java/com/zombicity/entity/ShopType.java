package com.zombicity.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * Los 5 tipos de tienda. Cada 5 pisos toca la siguiente: 5 armas, 10 comida, 15 equipamiento...
 * El Mercader (piso 99, antes del jefe final) vende un poco de todo, al azar.
 */
public enum ShopType {
    WEAPONS("weapons", ChatFormatting.RED),
    FOOD("food", ChatFormatting.GOLD),
    EQUIPMENT("equipment", ChatFormatting.AQUA),
    ARCANE("arcane", ChatFormatting.LIGHT_PURPLE),
    POTIONS("potions", ChatFormatting.GREEN),
    MIXED("mixed", ChatFormatting.YELLOW);

    /** Las tiendas que rotan cada 5 pisos (el Mercader no entra en la rotacion). */
    public static final int ROTATING = 5;

    private final String id;
    private final ChatFormatting color;

    ShopType(String id, ChatFormatting color) {
        this.id = id;
        this.color = color;
    }

    public static ShopType forFloor(int floor) {
        if (floor == com.zombicity.world.TowerLayout.MERCHANT_FLOOR) return MIXED;
        return values()[Math.floorMod(floor / 5 - 1, ROTATING)];
    }

    public static ShopType byId(int ordinal) {
        return values()[Math.floorMod(ordinal, values().length)];
    }

    public ChatFormatting color() {
        return color;
    }

    public Component displayName() {
        return Component.translatable("zombicity.shop.type." + id).withStyle(color);
    }
}
