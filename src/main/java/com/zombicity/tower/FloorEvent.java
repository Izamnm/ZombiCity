package com.zombicity.tower;

import com.zombicity.world.TowerLayout;
import net.minecraft.util.RandomSource;

/**
 * Pisos especiales (al azar, desde el piso 6, nunca en pisos de jefe):
 * - A OSCURAS: no se ve casi nada. Pedazos x1.5.
 * - LUNA DE SANGRE: zombis mas rapidos y fuertes. Pedazos x2.
 * - HORDA: el doble de zombis, pero ninguno potenciado.
 * - TESORO: la mitad de zombis, pero sueltan el triple.
 */
public enum FloorEvent {
    NONE(1.0F, 1.0F),
    DARKNESS(1.5F, 1.0F),
    BLOOD_MOON(2.0F, 1.0F),
    HORDE(1.0F, 2.0F),
    TREASURE(3.0F, 0.5F);

    public static final float CHANCE = 0.15F;
    public final float shardMultiplier;
    public final float countMultiplier;

    FloorEvent(float shardMultiplier, float countMultiplier) {
        this.shardMultiplier = shardMultiplier;
        this.countMultiplier = countMultiplier;
    }

    public String key() {
        return "zombicity.event." + name().toLowerCase(java.util.Locale.ROOT);
    }

    public static FloorEvent byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : NONE;
    }

    /** Para las pruebas: apagar los eventos al azar o forzar uno. */
    public static boolean enabled = true;
    public static FloorEvent forced;

    /** {@code calm}: toca un piso tranquilo, sin sorpresas. */
    public static FloorEvent roll(RandomSource random, int floor, boolean calm) {
        if (forced != null) return forced;
        if (!enabled || calm) return NONE;
        if (floor < 6 || com.zombicity.entity.boss.BossKind.forFloor(floor) != null || floor > TowerLayout.FLOORS) return NONE;
        if (random.nextFloat() >= com.zombicity.ModConfigs.d(com.zombicity.ModConfigs.EVENT_CHANCE)) return NONE;
        return values()[1 + random.nextInt(values().length - 1)];
    }
}
