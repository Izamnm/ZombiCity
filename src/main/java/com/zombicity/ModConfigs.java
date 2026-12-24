package com.zombicity;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/**
 * Configuracion del mod.
 * - COMMON (config/zombicity-common.toml): reglas generales.
 * - SERVER (saves/MUNDO/serverconfig/zombicity-server.toml): todos los numeros del balance. Es por mundo y el
 *   servidor se lo manda a los clientes al entrar, asi los precios que ves son los mismos que pagas.
 * - CLIENT (config/zombicity-client.toml): accesibilidad (bajar flashes, oscuridad y particulas).
 * Los valores se leen con {@link #get}: si todavia no se cargaron (por ejemplo en el menu) se usa el de fabrica.
 */
public final class ModConfigs {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue PROTECT_GRIETA;
    public static final ForgeConfigSpec.BooleanValue SHOW_FLOOR;
    public static final ForgeConfigSpec.BooleanValue KEEP_INVENTORY;

    // ------------------------------------------------------------------ balance (por mundo)
    public static final ForgeConfigSpec BALANCE_SPEC;
    public static final ForgeConfigSpec.DoubleValue HP_PER_FLOOR;
    public static final ForgeConfigSpec.DoubleValue DAMAGE_PER_FLOOR;
    public static final ForgeConfigSpec.IntValue WAVE_BASE;
    public static final ForgeConfigSpec.IntValue WAVE_MAX_PER_PLAYER;
    public static final ForgeConfigSpec.DoubleValue WAVE_EXTRA_PLAYER;
    public static final ForgeConfigSpec.IntValue WAVE_CAP;
    public static final ForgeConfigSpec.DoubleValue HP_EXTRA_PLAYER;
    public static final ForgeConfigSpec.DoubleValue EMPOWER_BASE;
    public static final ForgeConfigSpec.DoubleValue EMPOWER_PER_FLOOR;
    public static final ForgeConfigSpec.DoubleValue EVENT_CHANCE;
    public static final ForgeConfigSpec.DoubleValue OBJECTIVE_CHANCE;
    public static final ForgeConfigSpec.IntValue CALM_FLOORS;
    public static final ForgeConfigSpec.BooleanValue TOWER_PER_TEAM;
    public static final ForgeConfigSpec.IntValue TEAM_MAX;
    public static final ForgeConfigSpec.BooleanValue SHARED_LOOT;
    public static final ForgeConfigSpec.IntValue SURVIVE_SECONDS;
    public static final ForgeConfigSpec.IntValue ESCORT_SECONDS;
    public static final ForgeConfigSpec.BooleanValue MINI_BOSSES;
    public static final ForgeConfigSpec.DoubleValue MINI_BOSS_HP;
    public static final ForgeConfigSpec.DoubleValue BOSS_HP_PER_PLAYER;
    public static final ForgeConfigSpec.DoubleValue CORRUPTION_HP;
    public static final ForgeConfigSpec.DoubleValue CORRUPTION_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue CORRUPTION_HP_GROWTH;
    public static final ForgeConfigSpec.BooleanValue CORRUPTION_RULES;
    public static final ForgeConfigSpec.DoubleValue PRICE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue SHARD_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue HEART_PITY;
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> RANK_THRESHOLDS;
    public static final ForgeConfigSpec.BooleanValue RANK_BONUS;
    public static final ForgeConfigSpec.DoubleValue RANK_BONUS_S;
    public static final ForgeConfigSpec.DoubleValue RANK_BONUS_S_PLUS;

    // ------------------------------------------------------------------ cliente
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.BooleanValue REDUCE_FLASHES;
    public static final ForgeConfigSpec.BooleanValue SOFT_DARKNESS;
    public static final ForgeConfigSpec.BooleanValue REDUCED_PARTICLES;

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
        b.push("general");
        KEEP_INVENTORY = b
                .comment("Si es true, la regla keepInventory esta siempre activada con este mod: al morir no pierdes",
                        "tu inventario ni tu experiencia (en ningun mundo ni dimension). Ponlo en false para usar la regla normal.")
                .define("keepInventory", true);
        b.pop();
        SPEC = b.build();

        ForgeConfigSpec.Builder s = new ForgeConfigSpec.Builder();
        s.comment("Numeros del balance de La Grieta. Se pueden cambiar con el mundo abierto: el juego los recarga solo.").push("zombies");
        HP_PER_FLOOR = s.comment("Vida extra de los zombis por piso (0.045 = +4.5% por piso, x5.5 en el piso 100).")
                .defineInRange("hpPerFloor", 0.045D, 0.0D, 1.0D);
        DAMAGE_PER_FLOOR = s.comment("Dano extra de los zombis por piso (0.03 = +3% por piso).")
                .defineInRange("damagePerFloor", 0.03D, 0.0D, 1.0D);
        WAVE_BASE = s.comment("Zombis del piso 1 para un jugador (cada piso suma 1).")
                .defineInRange("waveBase", 4, 1, 64);
        WAVE_MAX_PER_PLAYER = s.comment("Maximo de zombis por piso para un jugador.")
                .defineInRange("waveMaxPerPlayer", 24, 1, 200);
        WAVE_EXTRA_PLAYER = s.comment("Cada jugador extra suma esta parte de los zombis de un jugador (0.7 = +70%).")
                .defineInRange("waveExtraPlayer", 0.7D, 0.0D, 4.0D);
        WAVE_CAP = s.comment("Tope de zombis por piso con cualquier numero de jugadores (lo que no cabe se vuelve vida extra).")
                .defineInRange("waveCap", 48, 4, 400);
        HP_EXTRA_PLAYER = s.comment("Vida extra de cada zombi por cada jugador de mas (0.1 = +10%).")
                .defineInRange("hpExtraPlayer", 0.1D, 0.0D, 4.0D);
        EMPOWER_BASE = s.comment("Probabilidad base de que salga un zombi potenciado.")
                .defineInRange("empowerBase", 0.3D, 0.0D, 1.0D);
        EMPOWER_PER_FLOOR = s.comment("Lo que sube esa probabilidad por piso.")
                .defineInRange("empowerPerFloor", 0.02D, 0.0D, 1.0D);
        s.pop();

        s.push("pisos");
        EVENT_CHANCE = s.comment("Probabilidad de un evento de piso (oscuras, luna de sangre, horda, tesoro).")
                .defineInRange("eventChance", 0.15D, 0.0D, 1.0D);
        OBJECTIVE_CHANCE = s.comment("Probabilidad de que un piso nuevo tenga otro objetivo (aguantar, proteger, elites, lava).")
                .defineInRange("objectiveChance", 0.35D, 0.0D, 1.0D);
        CALM_FLOORS = s.comment("Pisos normales seguros (sin evento ni objetivo) despues de cada piso con evento, objetivo o minijefe.")
                .defineInRange("calmFloors", 2, 0, 50);
        SURVIVE_SECONDS = s.comment("Segundos que hay que aguantar en los pisos de supervivencia.")
                .defineInRange("surviveSeconds", 60, 10, 600);
        ESCORT_SECONDS = s.comment("Segundos que tarda el explorador en abrir el sello.")
                .defineInRange("escortSeconds", 45, 10, 600);
        MINI_BOSSES = s.comment("Minijefes en los pisos 10, 20, 30, 40, 60, 70, 80 y 90.")
                .define("miniBosses", true);
        MINI_BOSS_HP = s.comment("Multiplicador de la vida de los minijefes.")
                .defineInRange("miniBossHp", 1.0D, 0.1D, 20.0D);
        BOSS_HP_PER_PLAYER = s.comment("Vida extra de los jefes por cada jugador de mas (0.6 = +60%).")
                .defineInRange("bossHpPerPlayer", 0.6D, 0.0D, 4.0D);
        s.pop();

        s.push("equipos");
        TOWER_PER_TEAM = s.comment("true: cada jugador (o equipo) sube su propia torre. false: una sola torre para todo el servidor y todos suben juntos.")
                .define("torrePorEquipo", true);
        TEAM_MAX = s.comment("Jugadores por equipo como maximo.")
                .defineInRange("maxJugadores", 4, 1, 16);
        SHARED_LOOT = s.comment("true: los pedazos que recoge uno se reparten entre todo el equipo (cada quien gana lo mismo que si subiera solo),",
                        "y los jefes sueltan un botin completo para cada jugador. false: todo es de quien lo recoja.")
                .define("botinCompartido", true);
        s.pop();

        s.push("corrupta");
        CORRUPTION_HP = s.comment("Vida extra por nivel de corrupcion (0.5 = +50%).")
                .defineInRange("corruptionHp", 0.5D, 0.0D, 10.0D);
        CORRUPTION_HP_GROWTH = s.comment("Vida extra que crece con cada nivel despues del primero (0.25 x (nivel-1)^2): las mejoras al doble",
                        "llegan despues del nivel 1, y sin esto el nivel 2 seria mas facil que el 1.")
                .defineInRange("corruptionHpGrowth", 0.25D, 0.0D, 10.0D);
        CORRUPTION_DAMAGE = s.comment("Dano extra por nivel de corrupcion (0.25 = +25%).")
                .defineInRange("corruptionDamage", 0.25D, 0.0D, 10.0D);
        CORRUPTION_RULES = s.comment("Cada nivel de corrupcion suma una regla nueva (explotan al morir, sin regeneracion...).")
                .define("corruptionRules", true);
        s.pop();

        s.push("economia");
        PRICE_MULTIPLIER = s.comment("Multiplicador de todos los precios de las tiendas.")
                .defineInRange("priceMultiplier", 1.0D, 0.05D, 20.0D);
        SHARD_MULTIPLIER = s.comment("Multiplicador de los pedazos que sueltan los zombis.")
                .defineInRange("shardMultiplier", 1.0D, 0.1D, 20.0D);
        HEART_PITY = s.comment("Zombis del mundo normal que hay que matar para que el corazon salga seguro.")
                .defineInRange("heartPity", 100, 1, 100000);
        s.pop();

        s.push("rangos");
        RANK_THRESHOLDS = s.comment("Puntos del combo (respecto a la vida del piso) para C, B, A, S y S+.")
                .defineList("thresholds", List.of(0.6D, 0.9D, 1.2D, 1.6D, 2.1D), o -> o instanceof Double d && d >= 0);
        RANK_BONUS = s.comment("El rango S y S+ dan unos pocos pedazos de mas al despejar el piso.")
                .define("rankBonus", true);
        RANK_BONUS_S = s.comment("Pedazos extra con S (0.1 = +10% de lo que vale el piso).")
                .defineInRange("rankBonusS", 0.1D, 0.0D, 5.0D);
        RANK_BONUS_S_PLUS = s.comment("Pedazos extra con S+.")
                .defineInRange("rankBonusSPlus", 0.2D, 0.0D, 5.0D);
        s.pop();
        BALANCE_SPEC = s.build();

        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        c.push("accesibilidad");
        REDUCE_FLASHES = c.comment("Quita los destellos de pantalla (rayos, explosiones de jefes, el rango que brilla).")
                .define("reduceFlashes", false);
        SOFT_DARKNESS = c.comment("El evento 'A oscuras' y la Oscuridad se ven mas suaves (sin pulsos).")
                .define("softDarkness", false);
        REDUCED_PARTICLES = c.comment("Muchas menos particulas de los efectos del mod (runas, jefes, Grieta Corrupta).")
                .define("reducedParticles", false);
        c.pop();
        CLIENT_SPEC = c.build();
    }

    private ModConfigs() {}

    /** Valor de la configuracion, o el de fabrica si todavia no se cargo. */
    public static <T> T get(ForgeConfigSpec.ConfigValue<T> value) {
        try {
            return value.get();
        } catch (IllegalStateException | NullPointerException e) {
            return value.getDefault();
        }
    }

    public static double d(ForgeConfigSpec.DoubleValue value) {
        return get(value);
    }

    public static int i(ForgeConfigSpec.IntValue value) {
        return get(value);
    }

    public static boolean b(ForgeConfigSpec.BooleanValue value) {
        return get(value);
    }

    /** Umbral del rango (1 = C ... 5 = S+). */
    public static float rankThreshold(int rank, float fallback) {
        List<? extends Double> list = get(RANK_THRESHOLDS);
        if (rank < 1 || list == null || rank - 1 >= list.size()) return fallback;
        return list.get(rank - 1).floatValue();
    }
}
