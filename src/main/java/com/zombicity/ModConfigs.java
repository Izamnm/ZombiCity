package com.zombicity;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ModConfigs {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue PROTECT_GRIETA;
    public static final ForgeConfigSpec.BooleanValue SHOW_FLOOR;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("la_grieta");
        PROTECT_GRIETA = b
                .comment("Si es true, los jugadores en supervivencia/aventura no pueden romper ni colocar bloques en La Grieta,",
                        "las explosiones no destruyen la torre y no se puede salir por otros medios que no sean morir o una puerta de salida.")
                .define("protectGrieta", true);
        SHOW_FLOOR = b
                .comment("Muestra en la barra de accion el piso de la torre en el que estas.")
                .define("showFloor", true);
        b.pop();
        SPEC = b.build();
    }

    private ModConfigs() {}
}
