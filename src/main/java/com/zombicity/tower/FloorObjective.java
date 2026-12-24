package com.zombicity.tower;

import com.zombicity.ModConfigs;
import com.zombicity.entity.boss.BossKind;
import com.zombicity.world.TowerLayout;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;

import java.util.Locale;

/**
 * Lo que hay que hacer en un piso. La mayoria son "mata a todos", pero algunos rompen la rutina:
 * - AGUANTA: oleadas sin fin durante 60 s; al acabar el tiempo los que queden se desvanecen.
 * - PROTEGE: un explorador abre el sello en el centro (45 s) y la mitad de los zombis van por el.
 * - ELITES: hay 3 elites doradas; al caer la ultima, los demas huyen.
 * - LAVA: el centro del piso se llena de lava; cruza saltando y activa 3 runas mientras saltan chorros de fuego.
 * - MINIJEFE: pisos 10, 20, 30, 40, 60, 70, 80 y 90; al caer el minijefe, los demas huyen.
 */
public enum FloorObjective {
    KILL_ALL(BossEvent.BossBarColor.RED),
    SURVIVE(BossEvent.BossBarColor.YELLOW),
    ESCORT(BossEvent.BossBarColor.BLUE),
    ELITES(BossEvent.BossBarColor.YELLOW),
    LAVA(BossEvent.BossBarColor.RED),
    MINIBOSS(BossEvent.BossBarColor.PURPLE);

    public final BossEvent.BossBarColor barColor;

    FloorObjective(BossEvent.BossBarColor barColor) {
        this.barColor = barColor;
    }

    public String key() {
        return "zombicity.objective." + name().toLowerCase(Locale.ROOT);
    }

    /** Si al no quedar zombis el piso se despeja solo (en la lava no hay zombis). */
    public boolean clearsWhenEmpty() {
        return this != LAVA;
    }

    public static FloorObjective byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : KILL_ALL;
    }

    /** Para las pruebas: forzar un objetivo o apagar los que salen al azar. */
    public static FloorObjective forced;
    public static boolean enabled = true;

    public static boolean isMiniBossFloor(int floor) {
        return floor % 10 == 0 && floor < TowerLayout.FLOORS && BossKind.forFloor(floor) == null;
    }

    /**
     * Pisos que siempre son normales, sin evento ni objetivo: los de tienda (para llegar tranquilo a comprar)
     * y el de antes de un jefe. Los minijefes no cuentan: siempre salen en su piso.
     */
    public static boolean isCalmFloor(int floor) {
        return TowerLayout.isShopFloor(floor) || BossKind.forFloor(floor + 1) != null;
    }

    /** {@code calm}: toca un piso tranquilo (solo el minijefe se lo salta). */
    public static FloorObjective roll(RandomSource random, int floor, boolean calm) {
        if (forced != null) return forced;
        if (!enabled) return KILL_ALL;
        if (isMiniBossFloor(floor)) return ModConfigs.b(ModConfigs.MINI_BOSSES) ? MINIBOSS : KILL_ALL;
        if (calm) return KILL_ALL;
        if (floor < 3 || floor >= TowerLayout.FLOORS || BossKind.forFloor(floor) != null) return KILL_ALL;
        if (random.nextFloat() >= ModConfigs.d(ModConfigs.OBJECTIVE_CHANCE)) return KILL_ALL;
        FloorObjective[] options = floor >= 8 ? new FloorObjective[]{SURVIVE, ESCORT, ELITES, LAVA} : new FloorObjective[]{SURVIVE, ESCORT, ELITES};
        return options[random.nextInt(options.length)];
    }
}
