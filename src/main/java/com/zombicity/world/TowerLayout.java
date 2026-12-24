package com.zombicity.world;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import com.zombicity.ModBlocks;

import javax.annotation.Nullable;

/**
 * Describe, bloque por bloque, todo lo que hay en La Grieta: la isla flotante,
 * la torre de 100 pisos y las rocas que flotan alrededor.
 *
 * Es una funcion pura de (x, y, z): el generador de chunks la consulta para cada
 * columna, asi que la torre aparece igual en todos los mundos y se genera por partes.
 */
public final class TowerLayout {
    // --- Dimensiones generales -------------------------------------------------
    public static final int MIN_Y = 0;
    public static final int HEIGHT = 1280;

    public static final int BASE_Y = 64;          // Losa del piso 1 (= superficie de la isla)
    public static final int FLOOR_H = 10;         // 1 de losa + 9 de aire (techos altos)
    public static final int FLOORS = 100;
    /** El piso 100 es la azotea, al aire libre: su losa es el techo de la torre. */
    public static final int ROOF_Y = BASE_Y + (FLOORS - 1) * FLOOR_H; // 1054
    public static final int TOP_Y = ROOF_Y + 12;  // remates de los torreones
    /** Cuanto mas alto es el techo que en el diseno original (de 8): lo que cuelga del techo baja con el. */
    private static final int S = FLOOR_H - 8;
    private static final int TOPLY = FLOOR_H - 1;
    /** Primer escalon de la escalera (coordenada local u). */
    private static final int U0 = 4 - FLOOR_H;

    public static final int R = 21;               // radio exterior de la torre
    public static final int WALL = 2;             // grosor del muro
    public static final int OUTER = R + 2;        // hasta donde llegan los contrafuertes
    public static final int ISLAND_R = 40;        // radio aprox. de la isla
    public static final int ISLAND_DEPTH = 34;
    public static final int CORE_R = 46;          // todo lo de isla+torre cabe en este radio

    /** Pisos donde hay puerta de salida. */
    public static final int[] EXIT_FLOORS = {10, 25, 50, 75, 100};

    /** Punto de llegada al entrar a La Grieta (frente a la entrada sur de la torre). */
    public static final double SPAWN_X = 0.5, SPAWN_Y = BASE_Y + 1, SPAWN_Z = 30.5;
    public static final float SPAWN_YAW = 180.0F; // mirando al norte, hacia la torre

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final java.util.function.Supplier<BlockState> SEAL =
            () -> ModBlocks.GRIETA_SEAL.get().defaultBlockState();

    // --- Rocas flotantes -------------------------------------------------------
    public static final int ROCK_COUNT = 48;
    public static final int[][] ROCKS = new int[ROCK_COUNT][4]; // x, y, z, radio
    static {
        long s = 0x5EED_6121L;
        for (int i = 0; i < ROCK_COUNT; i++) {
            s = mix(s + i);
            double ang = (s & 0xFFFF) / 65536.0 * Math.PI * 2;
            double dist = 52 + ((s >>> 16) & 0xFF) / 255.0 * 70;
            int y = 30 + (int) (((s >>> 24) & 0xFFFF) / 65535.0 * (ROOF_Y - 20));
            int r = 2 + (int) ((s >>> 40) & 0x3);
            ROCKS[i][0] = (int) Math.round(Math.cos(ang) * dist);
            ROCKS[i][1] = y;
            ROCKS[i][2] = (int) Math.round(Math.sin(ang) * dist);
            ROCKS[i][3] = r;
        }
    }

    // --- Temas por tramo de pisos ---------------------------------------------
    private record Tier(BlockState wall, BlockState wallAlt, BlockState band, BlockState floorA, BlockState floorB,
                        BlockState light, BlockState glass, BlockState pillar, BlockState stairs, BlockState support,
                        BlockState railing, BlockState frame, BlockState accent, BlockState lantern, BlockState candle) {}

    private static final Tier[] TIERS = {
            // 1-9: Ruinas de ladrillo del Nether
            new Tier(b(Blocks.NETHER_BRICKS), b(Blocks.CRACKED_NETHER_BRICKS), b(Blocks.RED_NETHER_BRICKS),
                    b(Blocks.NETHER_BRICKS), b(Blocks.RED_NETHER_BRICKS), b(Blocks.SHROOMLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.RED_NETHER_BRICKS), b(Blocks.NETHER_BRICK_STAIRS), b(Blocks.NETHER_BRICKS),
                    b(Blocks.NETHER_BRICK_FENCE), b(Blocks.CRYING_OBSIDIAN),
                    b(Blocks.CHISELED_NETHER_BRICKS), b(Blocks.SOUL_LANTERN), b(Blocks.RED_CANDLE)),
            // 10-24: Piedra negra
            new Tier(b(Blocks.POLISHED_BLACKSTONE_BRICKS), b(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), b(Blocks.BLACKSTONE),
                    b(Blocks.POLISHED_BLACKSTONE), b(Blocks.POLISHED_BLACKSTONE_BRICKS), b(Blocks.SHROOMLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.POLISHED_BASALT), b(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS), b(Blocks.POLISHED_BLACKSTONE_BRICKS),
                    b(Blocks.CRIMSON_FENCE), b(Blocks.CRYING_OBSIDIAN),
                    b(Blocks.CHISELED_POLISHED_BLACKSTONE), b(Blocks.SOUL_LANTERN), b(Blocks.BLACK_CANDLE)),
            // 25-49: Abismo de pizarra profunda
            new Tier(b(Blocks.DEEPSLATE_TILES), b(Blocks.CRACKED_DEEPSLATE_TILES), b(Blocks.POLISHED_DEEPSLATE),
                    b(Blocks.DEEPSLATE_TILES), b(Blocks.POLISHED_DEEPSLATE), b(Blocks.OCHRE_FROGLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.DEEPSLATE_BRICKS), b(Blocks.DEEPSLATE_TILE_STAIRS), b(Blocks.DEEPSLATE_TILES),
                    b(Blocks.CRIMSON_FENCE), b(Blocks.CRYING_OBSIDIAN),
                    b(Blocks.CHISELED_DEEPSLATE), b(Blocks.SOUL_LANTERN), b(Blocks.WHITE_CANDLE)),
            // 50-74: Sangre
            new Tier(b(Blocks.RED_NETHER_BRICKS), b(Blocks.NETHER_WART_BLOCK), b(Blocks.CRYING_OBSIDIAN),
                    b(Blocks.RED_NETHER_BRICKS), b(Blocks.NETHER_WART_BLOCK), b(Blocks.SHROOMLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.CRIMSON_HYPHAE), b(Blocks.RED_NETHER_BRICK_STAIRS), b(Blocks.RED_NETHER_BRICKS),
                    b(Blocks.NETHER_BRICK_FENCE), b(Blocks.GILDED_BLACKSTONE),
                    b(Blocks.CHISELED_NETHER_BRICKS), b(Blocks.LANTERN), b(Blocks.RED_CANDLE)),
            // 75-100: Corona de obsidiana
            new Tier(b(Blocks.OBSIDIAN), b(Blocks.CRYING_OBSIDIAN), b(Blocks.GILDED_BLACKSTONE),
                    b(Blocks.POLISHED_BLACKSTONE_BRICKS), b(Blocks.OBSIDIAN), b(Blocks.SHROOMLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.CRYING_OBSIDIAN), b(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS), b(Blocks.POLISHED_BLACKSTONE_BRICKS),
                    b(Blocks.NETHER_BRICK_FENCE), b(Blocks.GILDED_BLACKSTONE),
                    b(Blocks.CHISELED_POLISHED_BLACKSTONE), b(Blocks.SOUL_LANTERN), b(Blocks.PURPLE_CANDLE)),
    };

    private static final BlockState BLOOD = Blocks.NETHER_WART_BLOCK.defaultBlockState();
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    private static final BlockState COBWEB = Blocks.COBWEB.defaultBlockState();

    private static Tier tier(int floor) {
        if (floor < 10) return TIERS[0];
        if (floor < 25) return TIERS[1];
        if (floor < 50) return TIERS[2];
        if (floor < 75) return TIERS[3];
        return TIERS[4];
    }

    private static BlockState b(Block block) {
        return block.defaultBlockState();
    }

    private TowerLayout() {}

    // ==========================================================================
    //  API publica
    // ==========================================================================

    /** Piso (1..100) para una altura de pies dada; 0 debajo de la torre, 101 en la azotea. */
    public static int floorAt(double y) {
        int rel = Mth.floor(y) - BASE_Y - 1;
        if (rel < 0) return 0;
        return Math.min(rel / FLOOR_H + 1, FLOORS + 1);
    }

    /** Y de la losa (suelo) del piso dado. */
    public static int floorBaseY(int floor) {
        return BASE_Y + (floor - 1) * FLOOR_H;
    }

    /** Piso cuya escalera tapa un sello en la altura y (el sello esta en la losa del piso siguiente). */
    public static int sealStairFloor(int y) {
        return (y - BASE_Y) / FLOOR_H;
    }

    // ------------------------------------------------------------------ una torre por equipo

    /**
     * Cada equipo tiene su propia torre, todas iguales y en la misma dimension, separadas 1024 bloques hacia el este
     * (multiplo de 16 para que caigan igual en los chunks). La numero 0 es la de siempre, en el centro.
     */
    public static final int SPACING = 1024;

    /** De que torre es esta columna (todo lo que hay al oeste es de la 0). */
    public static int slotAt(double x) {
        return Math.max(0, Mth.floor((x + SPACING / 2.0D) / SPACING));
    }

    public static int originX(int slot) {
        return slot * SPACING;
    }

    /** X respecto al centro de su torre. */
    public static double localX(double x) {
        return x - originX(slotAt(x));
    }

    public static int localX(int x) {
        return x - originX(slotAt(x));
    }

    /** Dentro de los muros de la torre que haya en esa zona. */
    public static boolean isInsideTower(double x, double z) {
        x = localX(x);
        return x * x + z * z <= (double) (R - WALL) * (R - WALL);
    }

    /** Donde aparece el jugador al llegar a un piso (al salir de la escalera). */
    public static net.minecraft.world.phys.Vec3 arrival(int floor) {
        int y = floorBaseY(floor) + 1;
        if (floor <= 1) return new net.minecraft.world.phys.Vec3(0.5, y, 15.5);
        int[] xz = fromLocal(floor - 1, 5, 14);
        return new net.minecraft.world.phys.Vec3(xz[0] + 0.5, y, xz[1] + 0.5);
    }

    /** Donde se para el explorador de la tienda. */
    public static net.minecraft.world.phys.Vec3 shopkeeper(int floor) {
        return new net.minecraft.world.phys.Vec3(0.5, floorBaseY(floor) + 1, -5.5);
    }

    /** Piso del Mercader: la ultima tienda, justo antes del jefe final. */
    public static final int MERCHANT_FLOOR = FLOORS - 1;

    public static boolean isShopFloor(int floor) {
        return floor == MERCHANT_FLOOR || floor >= 5 && floor <= FLOORS && floor % 5 == 0;
    }

    public static boolean isExitFloor(int floor) {
        for (int f : EXIT_FLOORS) if (f == floor) return true;
        return false;
    }

    /** Bloque de la isla o la torre (sin rocas). null = aire. */
    @Nullable
    public static BlockState core(int x, int y, int z) {
        int d2 = x * x + z * z;
        if (y >= BASE_Y && inside(d2, OUTER)) {
            BlockState s = tower(x, y, z, d2);
            if (s != null || inside(d2, R)) return s;
        }
        if (y <= BASE_Y + 1 && y >= BASE_Y - ISLAND_DEPTH - 4) {
            return island(x, y, z, d2);
        }
        return null;
    }

    /** Bloque de una roca flotante. null = aire. */
    @Nullable
    public static BlockState rock(int index, int x, int y, int z) {
        int[] r = ROCKS[index];
        int dx = x - r[0], dy = y - r[1], dz = z - r[2];
        // Las rocas son mas anchas que altas y tienen la base en punta.
        double rr = r[3] + noise3(x, y, z) * 1.2;
        double ny = dy > 0 ? dy * 2.2 : dy * 0.9;
        if (dx * dx + ny * ny + dz * dz > rr * rr) return null;
        int h = hash(x, y, z, 77);
        if (dy >= 0 && isRockTop(index, x, y + 1, z)) {
            return (h & 7) == 0 ? b(Blocks.SOUL_SOIL) : b(Blocks.NETHERRACK);
        }
        if ((h & 31) == 0) return b(Blocks.MAGMA_BLOCK);
        return (h & 3) == 0 ? b(Blocks.BLACKSTONE) : b(Blocks.NETHERRACK);
    }

    private static boolean isRockTop(int index, int x, int y, int z) {
        int[] r = ROCKS[index];
        int dx = x - r[0], dy = y - r[1], dz = z - r[2];
        double rr = r[3] + noise3(x, y, z) * 1.2;
        double ny = dy > 0 ? dy * 2.2 : dy * 0.9;
        return dx * dx + ny * ny + dz * dz > rr * rr;
    }

    /** Todo junto (isla, torre y rocas). null = aire. */
    @Nullable
    public static BlockState get(int x, int y, int z) {
        BlockState s = core(x, y, z);
        if (s != null) return s;
        for (int i = 0; i < ROCK_COUNT; i++) {
            int[] r = ROCKS[i];
            int reach = r[3] + 3;
            if (Math.abs(x - r[0]) <= reach && Math.abs(z - r[2]) <= reach && Math.abs(y - r[1]) <= reach) {
                s = rock(i, x, y, z);
                if (s != null) return s;
            }
        }
        return null;
    }

    // ==========================================================================
    //  Torre
    // ==========================================================================

    private static boolean inside(int d2, int r) {
        return d2 <= r * r + r;
    }

    @Nullable
    private static BlockState tower(int x, int y, int z, int d2) {
        if (y > ROOF_Y) return inside(d2, R) ? roof(x, y, z, d2) : pinnacle(x, z, d2, y - ROOF_Y);

        int rel = y - BASE_Y;
        int floor = rel / FLOOR_H + 1;  // 1..101 (101 = losa del techo)
        int ly = rel % FLOOR_H;          // 0 = losa
        Tier t = tier(Math.min(floor, FLOORS));

        if (!inside(d2, R)) return outside(x, y, z, d2, floor, ly, t);
        if (!inside(d2, R - WALL)) return wallBlock(x, y, z, floor, ly, t);
        if (ly == 0) return slab(x, z, d2, floor, t);
        return interior(x, z, d2, floor, ly, t);
    }

    // --- Muro --------------------------------------------------------------------

    private static BlockState wallBlock(int x, int y, int z, int floor, int ly, Tier t) {
        // Entrada principal (piso 1, lado sur) con arco en punta
        if (floor == 1 && z > 0) {
            int ax = Math.abs(x);
            if (ax <= 1 && ly >= 1 && (ly <= 4 || (ly == 5 && ax == 0))) return AIR;
            if ((ax == 2 && ly >= 1 && ly <= 5) || (ax == 1 && ly == 5) || (ax == 0 && ly == 6)) return t.frame;
        }
        // Ventanas goticas: 3 de ancho, la columna central sube un bloque mas (punta)
        int wc = windowColumn(x, z);
        if (wc >= 0) {
            if (ly >= 2 && (ly <= 5 + S || (ly == 6 + S && wc == 0))) return t.glass;
            if (ly == 7 + S && wc == 0 && x * x + z * z > 20 * 20 + 20) return t.light; // ojo que brilla por fuera
            if ((ly == 6 + S && wc == 1) || (ly == 7 + S && wc == 0)) return t.frame; // arco
            // Chorreones de sangre que bajan desde el alfeizar
            int d = Math.floorMod(2 - ly, FLOOR_H);          // 1 = justo debajo de la ventana
            int wFloor = ly <= 1 ? floor : floor + 1;
            if (d >= 1 && d <= 4 && wFloor <= FLOORS) {
                int len = hash(x, wFloor, z, 9) % 6 - 1;       // -1..4
                if (d <= len) return BLOOD;
            }
            if (ly == 1) return t.band;                        // alfeizar
        }
        if (ly == 0) return t.band;
        return (hash(x, y, z, 3) % 100) < 14 ? t.wallAlt : t.wall;
    }

    /** -1 = no es ventana, 0 = columna central, 1 = columna lateral. */
    private static int windowColumn(int x, int z) {
        int ax = Math.abs(x), az = Math.abs(z);
        if (ax == 0 || az == 0 || ax == az) return 0;
        if (ax <= 1 || az <= 1 || Math.abs(ax - az) <= 1) return 1;
        return -1;
    }

    /** Distancia (en bloques de arco) a la linea de contrafuertes mas cercana (22.5 + k*45 grados). */
    private static double buttressArc(int x, int z, double r) {
        double a = Math.toDegrees(Math.atan2(z, x)) - 22.5;
        double off = ((a % 45.0) + 45.0) % 45.0;
        if (off > 22.5) off -= 45.0;
        return Math.abs(Math.toRadians(off)) * r;
    }

    private static boolean isCorniceFloor(int floor) {
        return floor >= 5 && (floor % 5 == 0 || floor == FLOORS + 1);
    }

    /** Lo que sobresale del muro: contrafuertes, cornisas y enredaderas carmesi. */
    @Nullable
    private static BlockState outside(int x, int y, int z, int d2, int floor, int ly, Tier t) {
        if (d2 > OUTER * OUTER + OUTER) return null;
        double r = Math.sqrt(d2);
        if (buttressArc(x, z, r) <= 0.9) {
            if (ly == 0) return t.band;
            if (ly == 4 && floor % 5 == 0 && d2 > (OUTER - 1) * (OUTER - 1) + OUTER - 1) return t.accent;
            return (hash(x, y, z, 4) % 100) < 18 ? t.wallAlt : t.wall;
        }
        if (d2 > (R + 1) * (R + 1) + R + 1) return null;
        if (ly == 0 && isCorniceFloor(floor)) return t.band;
        if (ly >= 4 && floor + 1 <= FLOORS + 1 && isCorniceFloor(floor + 1)) {
            int len = hash(x, floor, z, 13) % 8 - 3;   // -3..4
            int d = FLOOR_H - ly;                         // 1 = justo debajo de la cornisa
            if (d <= len) return d == len ? b(Blocks.WEEPING_VINES) : b(Blocks.WEEPING_VINES_PLANT);
        }
        return null;
    }

    /** Remates de los contrafuertes sobre la azotea. */
    @Nullable
    private static BlockState pinnacle(int x, int z, int d2, int h) {
        if (h > 8 || d2 > OUTER * OUTER + OUTER) return null;
        if (buttressArc(x, z, Math.sqrt(d2)) > 0.9) return null;
        if (h == 8) return b(Blocks.SOUL_FIRE);
        if (h == 7) return b(Blocks.SOUL_SOIL);
        return h == 6 || h == 3 ? b(Blocks.GILDED_BLACKSTONE) : b(Blocks.OBSIDIAN);
    }

    // --- Losas -------------------------------------------------------------------

    private static BlockState slab(int x, int z, int d2, int floor, Tier t) {
        if (floor >= 2 && floor - 1 < FLOORS) {
            int[] uv = toLocal(floor - 1, x, z);
            if (inStairColumn(uv[1])) {
                if (uv[0] >= -2 && uv[0] <= 2) return SEAL.get();          // hueco de la escalera, sellado
                if (uv[0] == 3) return stair(t(floor - 1), floor - 1);      // ultimo escalon
            }
        }
        int ax = Math.abs(x), az = Math.abs(z);
        if (isExitFloor(floor) && ax <= 2 && az <= 2) {
            return t.frame.is(Blocks.CRYING_OBSIDIAN) ? b(Blocks.GILDED_BLACKSTONE) : b(Blocks.CRYING_OBSIDIAN);
        }
        if (floor >= FLOORS) return arenaFloor(x, z, d2, t);
        if (isShopFloor(floor) && x * x + (z + 5) * (z + 5) <= 2) return t.accent; // alfombra del explorador
        if (d2 <= 6) return t.accent;                                             // roseton central
        boolean radial = ax == 0 || az == 0 || ax == az;
        if (d2 >= 42 && d2 <= 56) {                                               // anillo de radio 7
            if (radial) return t.light;
            return t.band;
        }
        if (d2 >= 324) return t.band;                                             // orilla oscura junto al muro
        if (noise2(x + floor * 37, z - floor * 53, 3, 31) > 0.8) return BLOOD;    // charcos de sangre
        if (radial) return t.floorB;
        int h = hash(x, floor, z, 17) % 100;
        if (h < 6) return t.wallAlt;
        return t.floorA;
    }

    // --- Interior ----------------------------------------------------------------

    private static BlockState interior(int x, int z, int d2, int floor, int ly, Tier t) {
        if (floor < FLOORS) {
            BlockState s = stairsAt(floor, x, ly, z, t);
            if (s != null) return s;
        }
        if (floor >= 2 && ly == 1 && isRailing(floor - 1, x, z)) {
            return railing(t, floor - 1, x, z);
        }
        int ax = Math.abs(x), az = Math.abs(z);

        // Columnas goticas en las diagonales
        if (ax >= 6 && ax <= 12 && az >= 6 && az <= 12) {
            int dx = x - (x > 0 ? PILLAR : -PILLAR), dz = z - (z > 0 ? PILLAR : -PILLAR);
            BlockState p = pillar(dx, dz, pillarLy(ly), t, x, floor, z);
            if (p != null) return p;
        }
        if (isExitFloor(floor)) {
            BlockState s = exitShrine(x, ly, z, t);
            if (s != null) return s;
        }
        // Candelabro central
        if (ax + az <= 1) {
            boolean center = ax + az == 0;
            int cl = ly - S;
            if (cl == 7) return t.support;
            if (cl == 6) return CHAIN;
            if (cl == 5) return center ? CHAIN : hanging(t.lantern);
            if (cl == 4 && center) return hanging(t.lantern);
            return AIR;
        }
        // Cabezas colgando de cadenas
        BlockState heads = hangingHeads(x, z, floor, ly - S);
        if (heads != null) return heads;

        // Boveda: nervios en las diagonales y anillo alrededor del candelabro
        if (ly == TOPLY && ((Math.abs(ax - az) <= 1 && d2 >= 9) || (d2 >= 9 && d2 <= 17))) return t.support;

        // Pilastras pegadas al muro y viga perimetral
        if (d2 > 18 * 18 + 18) {
            if (ly == TOPLY) return t.band;
            if (buttressArc(x, z, Math.sqrt(d2)) <= 0.8) return ly == 4 ? t.accent : t.support;
        } else if (ly >= TOPLY - 1 && d2 > 17 * 17 + 17 && buttressArc(x, z, Math.sqrt(d2)) <= 0.8) {
            return t.support; // mensula bajo la viga
        }

        if (clearZone(floor, x, z)) return AIR;

        // Telaranas en lo alto, cerca del muro
        if (ly >= TOPLY - 1 && d2 >= 256) {
            boolean web = hash(x, floor, z, 61) % 100 < 12;
            if (ly == TOPLY && web) return COBWEB;
            if (ly == TOPLY - 1 && web && hash(x, floor, z, 62) % 2 == 0) return COBWEB;
        }
        // Huesos y velas al pie del muro
        if (ly <= 2 && d2 >= 289) {
            int h = hash(x, floor, z, 51) % 100;
            if (ly == 1) {
                if (h < 3) return b(Blocks.BONE_BLOCK).setValue(BlockStateProperties.AXIS, (h & 1) == 0 ? Axis.X : Axis.Z);
                if (h < 9) return candle(t, 1 + h % 4);
            } else if (h < 3 && hash(x, floor, z, 52) % 2 == 0) {
                return candle(t, 1 + hash(x, floor, z, 53) % 3);
            }
        }
        return AIR;
    }

    private static final int PILLAR = 9;

    /** Las columnas se disenaron para 8 de alto: con techos mas altos el fuste se alarga. */
    private static int pillarLy(int ly) {
        if (ly <= 1) return ly;
        if (ly >= TOPLY - 1) return ly - S;      // capitel pegado al techo
        if (ly == TOPLY - 2) return 5;           // faroles justo debajo del capitel
        return Math.min(ly, 4);
    }

    /**
     * Columna gotica: zocalo con escalones, fuste en cruz con cadenas en las esquinas,
     * capitel que se abre hacia el techo y faroles colgando bajo el capitel.
     */
    @Nullable
    private static BlockState pillar(int dx, int dz, int ly, Tier t, int x, int floor, int z) {
        int adx = Math.abs(dx), adz = Math.abs(dz);
        int m = Math.max(adx, adz), n = Math.min(adx, adz);
        switch (ly) {
            case 1 -> {
                if (m <= 1) return t.support;
                if (m == 2 && n <= 1) return stairToward(t, dx, dz, Half.BOTTOM);
                if (m == 2 && hash(x, floor, z, 71) % 2 == 0) return candle(t, 1 + hash(x, floor, z, 72) % 4);
                return null;
            }
            case 2, 3, 4, 5 -> {
                if (adx + adz <= 1) return ly == 3 && adx + adz == 1 ? t.accent : t.pillar;
                if (adx == 1 && adz == 1) return CHAIN;
                if (ly == 5 && m == 2 && n == 0) return hanging(t.lantern);
                return null;
            }
            case 6 -> {
                if (m <= 1) return t.support;
                if (m == 2 && n == 0) return stairToward(t, dx, dz, Half.TOP);
                return null;
            }
            default -> {
                if (m <= 1 || (m == 2 && n <= 1)) return t.support;
                if (m == 3 && n == 0) return stairToward(t, dx, dz, Half.TOP);
                if (m == 2 && n == 2 && hash(x, floor, z, 73) % 5 < 2) return COBWEB;
                return null;
            }
        }
    }

    /** Escalon cuya parte alta mira hacia el centro de la columna. */
    private static BlockState stairToward(Tier t, int dx, int dz, Half half) {
        Direction facing = Math.abs(dx) >= Math.abs(dz)
                ? (dx > 0 ? Direction.WEST : Direction.EAST)
                : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
        return t.stairs.setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    private static BlockState hanging(BlockState lantern) {
        return lantern.setValue(LanternBlock.HANGING, true);
    }

    private static BlockState candle(Tier t, int count) {
        return t.candle.setValue(CandleBlock.CANDLES, Mth.clamp(count, 1, 4)).setValue(CandleBlock.LIT, true);
    }

    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /**
     * Racimos de cabezas de zombi y de esqueleto colgando de cadenas, con largos distintos.
     * Cada piso tiene de 0 a 4 racimos (uno por cuadrante, entre el centro y las columnas).
     */
    @Nullable
    private static BlockState hangingHeads(int x, int z, int floor, int ly) {
        if (ly < 4) return null;
        for (int q = 0; q < 4; q++) {
            if (hash(floor, q, 0, 42) % 3 == 0) continue;
            int cx = (q & 1) == 0 ? 5 : -5, cz = (q & 2) == 0 ? 5 : -5;
            int dx = x - cx, dz = z - cz;
            int arm = Math.abs(dx) + Math.abs(dz);
            if (arm > 1) continue;
            int h = hash(x, floor, z, 43);
            if (arm == 1 && h % 10 < 3) return null;          // no siempre hay cuatro alrededor
            int headLy = arm == 0 ? 4 : 5 + (h >> 4) % 2;     // la del centro cuelga mas abajo
            if (ly < headLy) return null;
            if (ly == headLy) {
                Block head = ((h >> 8) & 1) == 0 ? ModBlocks.HANGING_ZOMBIE_HEAD.get() : ModBlocks.HANGING_SKELETON_HEAD.get();
                return head.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, HORIZONTAL[(h >> 12) & 3]);
            }
            if (ly == 7 && Math.abs(Math.abs(x) - Math.abs(z)) <= 1) return null; // ahi esta el nervio de la boveda
            return CHAIN;
        }
        return null;
    }

    /** Zonas que hay que dejar libres: alrededor de las escaleras, la llegada y la entrada. */
    private static boolean clearZone(int floor, int x, int z) {
        if (floor == 1 && Math.abs(x) <= 3 && z > 10) return true;
        for (int sf = floor - 1; sf <= floor; sf++) {
            if (sf < 1 || sf >= FLOORS) continue;
            int[] uv = toLocal(sf, x, z);
            if (uv[0] >= -6 && uv[0] <= 6 && uv[1] >= 11) return true;
        }
        return false;
    }

    private static Tier t(int floor) {
        return tier(floor);
    }

    @Nullable
    private static BlockState exitShrine(int x, int ly, int z, Tier t) {
        if (z != 0 || Math.abs(x) > 1 || ly > 3) return null;
        if (x == 0 && ly <= 2) {
            return ModBlocks.GRIETA_EXIT_PORTAL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Axis.X);
        }
        return t.frame;
    }

    // --- Azotea ------------------------------------------------------------------

    /** Suelo de la arena de la azotea: un circulo ritual con una estrella de cinco puntas. */
    private static BlockState arenaFloor(int x, int z, int d2, Tier t) {
        if (isShopFloor(FLOORS) && x * x + (z + 5) * (z + 5) <= 2) return t.accent;
        if (d2 >= 182 && d2 <= 210) return t.light;                       // anillo exterior (radio 14)
        if (d2 >= 72 && d2 <= 86) return b(Blocks.RED_NETHER_BRICKS);      // anillo interior
        if (d2 <= 182) {
            // Estrella: distancia a las 5 cuerdas que unen las puntas salteadas
            for (int i = 0; i < 5; i++) {
                double a0 = -Math.PI / 2 + i * 4 * Math.PI / 5, a1 = a0 + 4 * Math.PI / 5;
                double x0 = Math.cos(a0) * 13.5, z0 = Math.sin(a0) * 13.5, x1 = Math.cos(a1) * 13.5, z1 = Math.sin(a1) * 13.5;
                double dx = x1 - x0, dz = z1 - z0, len2 = dx * dx + dz * dz;
                double k = Mth.clamp(((x - x0) * dx + (z - z0) * dz) / len2, 0, 1);
                double ex = x0 + dx * k - x, ez = z0 + dz * k - z;
                if (ex * ex + ez * ez <= 0.36) return BLOOD;
            }
        }
        if (d2 >= 324) return t.band;
        return (((x >> 1) + (z >> 1)) & 1) == 0 ? t.floorA : t.floorB;
    }

    /**
     * Azotea = piso 100, al aire libre: parapeto con almenas, torreones sobre los contrafuertes,
     * obeliscos con fuego de almas, braseros y el altar de salida. Aqui se pelea contra el jefe final.
     */
    @Nullable
    private static BlockState roof(int x, int y, int z, int d2) {
        int h = y - ROOF_Y;
        Tier t = tier(FLOORS);
        if (!inside(d2, R - WALL)) {
            double ang = Math.atan2(z, x);
            int seg = Mth.floor((ang + Math.PI) / (Math.PI * 2) * 64);
            if (buttressArc(x, z, Math.sqrt(d2)) <= 1.4) {               // torreon
                if (h <= 5) return h == 5 ? b(Blocks.GILDED_BLACKSTONE) : h == 3 ? t.accent : t.wall;
                if (h == 6) return (seg & 1) == 0 ? t.wall : null;
                return null;
            }
            if (h <= 2) return h == 2 ? t.band : (hash(x, y, z, 3) % 100) < 14 ? t.wallAlt : t.wall;
            if (h == 3) return (seg & 1) == 0 ? t.wall : null;            // almenas
            return null;
        }
        if (h == 1 && isRailing(FLOORS - 1, x, z)) return railing(t, FLOORS - 1, x, z);
        if (clearZone(FLOORS, x, z)) return null;
        BlockState shrine = exitShrine(x, h, z, t);
        if (shrine != null) return shrine;
        // Obeliscos en las diagonales
        for (int[] c : new int[][]{{11, 11}, {-11, 11}, {11, -11}, {-11, -11}}) {
            int dx = x - c[0], dz = z - c[1];
            int m = Math.max(Math.abs(dx), Math.abs(dz));
            if (m > 1) continue;
            if (h == 1) return b(Blocks.POLISHED_BLACKSTONE_BRICKS);
            if (m == 1) return null;
            if (h <= 5) return h == 4 ? b(Blocks.CRYING_OBSIDIAN) : b(Blocks.OBSIDIAN);
            if (h == 6) return b(Blocks.SOUL_SOIL);
            if (h == 7) return b(Blocks.SOUL_FIRE);
            return null;
        }
        // Braseros en los ejes
        for (int[] c : new int[][]{{0, 12}, {0, -12}, {12, 0}, {-12, 0}}) {
            int dx = x - c[0], dz = z - c[1];
            if (Math.abs(dx) > 1 || Math.abs(dz) > 1) continue;
            boolean center = dx == 0 && dz == 0;
            if (h == 1) return center ? b(Blocks.SOUL_SOIL) : b(Blocks.GILDED_BLACKSTONE);
            if (h == 2 && center) return b(Blocks.SOUL_FIRE);
            return null;
        }
        return null;
    }

    // --- Escaleras -------------------------------------------------------------
    // Cada piso n tiene una escalera recta de 8 escalones pegada a un lado; el lado
    // gira 90 grados por piso, asi que la torre forma una espiral.
    // Coordenadas locales: u = direccion de subida (-4..3), v = distancia al centro (13..15).

    private static int[] toLocal(int floor, int x, int z) {
        return switch (floor & 3) {
            case 0 -> new int[]{x, -z};
            case 1 -> new int[]{z, x};
            case 2 -> new int[]{-x, z};
            default -> new int[]{-z, -x};
        };
    }

    /** Coordenadas del mundo (x, z) de la posicion local (u, v) de la escalera del piso dado. */
    public static int[] fromLocal(int floor, int u, int v) {
        return switch (floor & 3) {
            case 0 -> new int[]{u, -v};
            case 1 -> new int[]{v, u};
            case 2 -> new int[]{-u, v};
            default -> new int[]{-v, -u};
        };
    }

    private static Direction ascent(int floor) {
        return switch (floor & 3) {
            case 0 -> Direction.EAST;
            case 1 -> Direction.SOUTH;
            case 2 -> Direction.WEST;
            default -> Direction.NORTH;
        };
    }

    /** Vector mundo de la coordenada local +v (hacia la pared). */
    private static int[] vDir(int floor) {
        return switch (floor & 3) {
            case 0 -> new int[]{0, -1};
            case 1 -> new int[]{1, 0};
            case 2 -> new int[]{0, 1};
            default -> new int[]{-1, 0};
        };
    }

    private static boolean inStairColumn(int v) {
        return v >= 13 && v <= 15;
    }

    private static BlockState stair(Tier t, int floor) {
        return t.stairs.setValue(StairBlock.FACING, ascent(floor));
    }

    @Nullable
    private static BlockState stairsAt(int floor, int x, int ly, int z, Tier t) {
        int[] uv = toLocal(floor, x, z);
        if (!inStairColumn(uv[1]) || uv[0] < U0 || uv[0] > 2) return null;
        int k = uv[0] - U0;           // 0..FLOOR_H-2 (el ultimo esta en la losa del piso siguiente)
        if (ly == k + 1) return stair(t, floor);
        if (ly <= k) return t.support;
        return null;
    }

    /** Barandilla alrededor del hueco de la escalera que llega desde el piso de abajo. */
    private static boolean isRailing(int stairFloor, int x, int z) {
        if (stairFloor < 1 || stairFloor >= FLOORS) return false;
        int[] uv = toLocal(stairFloor, x, z);
        int u = uv[0], v = uv[1];
        if (u == -3 && v >= 12 && v <= 16) return true;
        return (v == 12 || v == 16) && u >= -3 && u <= 3;
    }

    private static BlockState railing(Tier t, int stairFloor, int x, int z) {
        BlockState s = t.railing;
        if (!(s.getBlock() instanceof CrossCollisionBlock)) return s;
        return s.setValue(CrossCollisionBlock.NORTH, isRailing(stairFloor, x, z - 1))
                .setValue(CrossCollisionBlock.SOUTH, isRailing(stairFloor, x, z + 1))
                .setValue(CrossCollisionBlock.EAST, isRailing(stairFloor, x + 1, z))
                .setValue(CrossCollisionBlock.WEST, isRailing(stairFloor, x - 1, z));
    }

    // ==========================================================================
    //  Isla flotante
    // ==========================================================================

    private static double islandRadius(int x, int z) {
        double ang = Math.atan2(z, x);
        // Borde irregular: suma de senos con fases fijas
        double wobble = Math.sin(ang * 3 + 1.3) * 2.5 + Math.sin(ang * 7 + 0.4) * 1.5 + Math.sin(ang * 13 + 2.2) * 0.8;
        return ISLAND_R + wobble;
    }

    @Nullable
    private static BlockState island(int x, int y, int z, int d2) {
        double dist = Math.sqrt(d2);
        double rTop = islandRadius(x, z);
        boolean spawnPath = Math.abs(x) <= 3 && z > R && z < 36;

        if (y == BASE_Y + 1) {
            // Plantas secas sobre la superficie
            if (dist > rTop || dist <= R + 1 || spawnPath) return null;
            BlockState ground = surface(x, z);
            int h = hash(x, y, z, 11) % 100;
            if ((ground.is(Blocks.RED_SAND) || ground.is(Blocks.TERRACOTTA)) && h < 22) return b(Blocks.DEAD_BUSH);
            if (ground.is(Blocks.SOUL_SOIL) && h < 3) return b(Blocks.WITHER_ROSE);
            return null;
        }

        int depth = BASE_Y - y; // 0 en la superficie
        double maxDepth = ISLAND_DEPTH + noise2(x, z, 9, 5) * 8 - 4;
        if (depth > maxDepth) return null;
        double frac = depth / maxDepth;
        double r = rTop * Math.sqrt(Math.max(0, 1 - frac)) - (depth > 0 ? noise3(x, y, z) * 1.5 : 0);
        if (dist > r) return null;

        if (depth == 0) return spawnPath ? b(Blocks.POLISHED_BLACKSTONE_BRICKS) : surface(x, z);
        int h = hash(x, y, z, 21) % 100;
        if (depth <= 2) return h < 30 ? b(Blocks.SOUL_SOIL) : b(Blocks.NETHERRACK);
        if (h < 4) return b(Blocks.MAGMA_BLOCK);
        if (h < 6) return b(Blocks.NETHER_QUARTZ_ORE);
        if (h < 30) return b(Blocks.BLACKSTONE);
        if (h < 38) return b(Blocks.BASALT);
        return b(Blocks.NETHERRACK);
    }

    private static BlockState surface(int x, int z) {
        double n = noise2(x, z, 7, 1);
        double m = noise2(x, z, 5, 2);
        if (n > 0.72) return b(Blocks.RED_SAND);
        if (n > 0.62) return b(Blocks.TERRACOTTA);
        if (m > 0.7) return b(Blocks.SOUL_SOIL);
        if (m < 0.18) return b(Blocks.BLACKSTONE);
        return b(Blocks.NETHERRACK);
    }

    // ==========================================================================
    //  Ruido determinista (sin depender de la semilla del mundo)
    // ==========================================================================

    static long mix(long z) {
        z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
        z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return z ^ (z >>> 33);
    }

    static int hash(int x, int y, int z, int salt) {
        long h = mix(x * 341873128712L + y * 132897987541L + z * 42317861L + salt * 0x9E3779B97F4A7C15L);
        return (int) (h & 0x7FFFFFFF);
    }

    /** Ruido de valor 2D suavizado en [0,1). */
    static double noise2(int x, int z, int scale, int salt) {
        double fx = (double) x / scale, fz = (double) z / scale;
        int x0 = Mth.floor(fx), z0 = Mth.floor(fz);
        double tx = smooth(fx - x0), tz = smooth(fz - z0);
        double a = cell(x0, z0, salt), b = cell(x0 + 1, z0, salt);
        double c = cell(x0, z0 + 1, salt), d = cell(x0 + 1, z0 + 1, salt);
        return Mth.lerp(tz, Mth.lerp(tx, a, b), Mth.lerp(tx, c, d));
    }

    /** Ruido barato en [-1,1] para bordes rugosos. */
    static double noise3(int x, int y, int z) {
        return (hash(x, y, z, 5) % 1000) / 500.0 - 1.0;
    }

    private static double cell(int x, int z, int salt) {
        return (hash(x, 0, z, salt) % 10000) / 10000.0;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }
}
