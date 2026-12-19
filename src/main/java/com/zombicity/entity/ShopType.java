package com.zombicity.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Los 5 tipos de tienda. Cada 5 pisos toca la siguiente: 5 armas, 10 comida, 15 equipamiento... */
public enum ShopType {
    WEAPONS("weapons", ChatFormatting.RED),
    FOOD("food", ChatFormatting.GOLD),
    EQUIPMENT("equipment", ChatFormatting.AQUA),
    ARCANE("arcane", ChatFormatting.LIGHT_PURPLE),
    POTIONS("potions", ChatFormatting.GREEN);

    private final String id;
    private final ChatFormatting color;

    ShopType(String id, ChatFormatting color) {
        this.id = id;
        this.color = color;
    }

    public static ShopType forFloor(int floor) {
        return values()[Math.floorMod(floor / 5 - 1, values().length)];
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
