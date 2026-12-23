package com.zombicity.entity.boss;

import net.minecraft.world.BossEvent;

import javax.annotation.Nullable;

/** Los cuatro jefes de la torre: en que piso salen, su color (barra, hechizos) y lo que sueltan. */
public enum BossKind {
    PHARAOH("pharaoh_boss", 25, 0xE8B84A, BossEvent.BossBarColor.YELLOW, 0.75F, 45, 1, 0),
    ARCHNECRO("archnecro_boss", 50, 0x9B4DFF, BossEvent.BossBarColor.PURPLE, 0.6F, 75, 2, 1),
    COLOSSUS("colossus_boss", 75, 0xFF6A1A, BossEvent.BossBarColor.RED, 0.45F, 110, 3, 2),
    SHADE("shade_boss", 100, 0xE01020, BossEvent.BossBarColor.RED, 0.5F, 150, 3, 3);

    public final String id;
    public final int floor;
    public final int color;
    /** Color de la barra para quien no tenga el mod en el cliente. */
    public final BossEvent.BossBarColor barColor;
    public final float laughPitch;
    public final int shards;
    public final int redDiamonds;
    /** Fila del icono en la textura de la barra. */
    public final int icon;

    BossKind(String id, int floor, int color, BossEvent.BossBarColor barColor, float laughPitch, int shards, int redDiamonds, int icon) {
        this.id = id;
        this.floor = floor;
        this.color = color;
        this.barColor = barColor;
        this.laughPitch = laughPitch;
        this.shards = shards;
        this.redDiamonds = redDiamonds;
        this.icon = icon;
    }

    public String translationKey() {
        return "entity.zombicity." + id;
    }

    @Nullable
    public static BossKind forFloor(int floor) {
        for (BossKind k : values()) if (k.floor == floor) return k;
        return null;
    }

    @Nullable
    public static BossKind byTranslationKey(String key) {
        for (BossKind k : values()) if (k.translationKey().equals(key)) return k;
        return null;
    }
}
