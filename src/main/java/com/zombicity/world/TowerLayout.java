package com.zombicity.world;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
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
    public static final int HEIGHT = 1024;

    public static final int BASE_Y = 64;          // Losa del piso 1 (= superficie de la isla)
    public static final int FLOOR_H = 8;          // 1 de losa + 7 de aire
    public static final int FLOORS = 100;
    public static final int ROOF_Y = BASE_Y + FLOORS * FLOOR_H; // 864
    public static final int TOP_Y = ROOF_Y + 24;  // punta de la aguja

    public static final int R = 21;               // radio exterior de la torre
    public static final int WALL = 2;             // grosor del muro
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
                        BlockState railing, BlockState frame) {}

    private static final Tier[] TIERS = {
            // 1-9: Ruinas de ladrillo del Nether
            new Tier(b(Blocks.NETHER_BRICKS), b(Blocks.CRACKED_NETHER_BRICKS), b(Blocks.RED_NETHER_BRICKS),
                    b(Blocks.NETHER_BRICKS), b(Blocks.RED_NETHER_BRICKS), b(Blocks.SHROOMLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.RED_NETHER_BRICKS), b(Blocks.NETHER_BRICK_STAIRS), b(Blocks.NETHER_BRICKS),
                    b(Blocks.NETHER_BRICK_FENCE), b(Blocks.CRYING_OBSIDIAN)),
            // 10-24: Piedra negra
            new Tier(b(Blocks.POLISHED_BLACKSTONE_BRICKS), b(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), b(Blocks.BLACKSTONE),
                    b(Blocks.POLISHED_BLACKSTONE), b(Blocks.POLISHED_BLACKSTONE_BRICKS), b(Blocks.SHROOMLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.POLISHED_BASALT), b(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS), b(Blocks.POLISHED_BLACKSTONE_BRICKS),
                    b(Blocks.CRIMSON_FENCE), b(Blocks.CRYING_OBSIDIAN)),
            // 25-49: Abismo de pizarra profunda
            new Tier(b(Blocks.DEEPSLATE_TILES), b(Blocks.CRACKED_DEEPSLATE_TILES), b(Blocks.POLISHED_DEEPSLATE),
                    b(Blocks.DEEPSLATE_TILES), b(Blocks.POLISHED_DEEPSLATE), b(Blocks.OCHRE_FROGLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.DEEPSLATE_BRICKS), b(Blocks.DEEPSLATE_TILE_STAIRS), b(Blocks.DEEPSLATE_TILES),
                    b(Blocks.CRIMSON_FENCE), b(Blocks.CRYING_OBSIDIAN)),
            // 50-74: Sangre
            new Tier(b(Blocks.RED_NETHER_BRICKS), b(Blocks.NETHER_WART_BLOCK), b(Blocks.CRYING_OBSIDIAN),
                    b(Blocks.RED_NETHER_BRICKS), b(Blocks.NETHER_WART_BLOCK), b(Blocks.SHROOMLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.CRIMSON_HYPHAE), b(Blocks.RED_NETHER_BRICK_STAIRS), b(Blocks.RED_NETHER_BRICKS),
                    b(Blocks.NETHER_BRICK_FENCE), b(Blocks.GILDED_BLACKSTONE)),
            // 75-100: Corona de obsidiana
            new Tier(b(Blocks.OBSIDIAN), b(Blocks.CRYING_OBSIDIAN), b(Blocks.GILDED_BLACKSTONE),
                    b(Blocks.POLISHED_BLACKSTONE_BRICKS), b(Blocks.OBSIDIAN), b(Blocks.SHROOMLIGHT), b(Blocks.RED_STAINED_GLASS),
                    b(Blocks.CRYING_OBSIDIAN), b(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS), b(Blocks.POLISHED_BLACKSTONE_BRICKS),
                    b(Blocks.NETHER_BRICK_FENCE), b(Blocks.GILDED_BLACKSTONE)),
    };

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

    public static boolean isInsideTower(double x, double z) {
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

    public static boolean isShopFloor(int floor) {
        return floor >= 5 && floor <= FLOORS && floor % 5 == 0;
    }

    public static boolean isExitFloor(int floor) {
        for (int f : EXIT_FLOORS) if (f == floor) return true;
        return false;
    }

    /** Bloque de la isla o la torre (sin rocas). null = aire. */
    @Nullable
    public static BlockState core(int x, int y, int z) {
        int d2 = x * x + z * z;
        if (y >= BASE_Y && inside(d2, R)) {
            return tower(x, y, z, d2);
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
        if (y > ROOF_Y) return roof(x, y, z, d2);

        int rel = y - BASE_Y;
        int floor = rel / FLOOR_H + 1;  // 1..101 (101 = losa del techo)
        int ly = rel % FLOOR_H;          // 0 = losa
        Tier t = tier(Math.min(floor, FLOORS));
        boolean wall = !inside(d2, R - WALL);

        if (wall) {
            if (ly == 0) return t.band;
            // Entrada principal (piso 1, lado sur)
            if (floor == 1 && z > 0 && Math.abs(x) <= 1 && ly <= 4) return AIR;
            if (floor == 1 && z > 0 && Math.abs(x) == 2 && ly <= 5) return t.frame;
            // Ventanas
            if (ly >= 3 && ly <= 5 && isWindowColumn(x, z)) return t.glass;
            return (hash(x, y, z, 3) % 100) < 14 ? t.wallAlt : t.wall;
        }

        // --- Losas (suelo de este piso = techo del anterior) ---
        if (ly == 0) {
            if (floor >= 2 && floor - 1 < FLOORS) {
                int[] uv = toLocal(floor - 1, x, z);
                if (inStairColumn(uv[1])) {
                    if (uv[0] >= -2 && uv[0] <= 2) return SEAL.get();          // hueco de la escalera, sellado
                    if (uv[0] == 3) return stair(t(floor - 1), floor - 1);      // ultimo escalon
                }
            }
            if (floor <= FLOORS && isExitFloor(floor) && Math.abs(x) <= 2 && Math.abs(z) <= 2) {
                return t.frame.is(Blocks.CRYING_OBSIDIAN) ? b(Blocks.GILDED_BLACKSTONE) : b(Blocks.CRYING_OBSIDIAN);
            }
            if (Math.floorMod(x, 6) == 0 && Math.floorMod(z, 6) == 0) return t.light;
            return (((x >> 1) + (z >> 1)) & 1) == 0 ? t.floorA : t.floorB;
        }

        // --- Interior del piso ---
        if (floor < FLOORS) {
            BlockState s = stairsAt(floor, x, ly, z, t);
            if (s != null) return s;
        }
        if (floor >= 2 && ly == 1 && isRailing(floor - 1, x, z)) {
            return railing(t, floor - 1, x, z);
        }
        // Columnas 3x3 en las diagonales
        int px = Math.abs(x), pz = Math.abs(z);
        if (px >= 8 && px <= 10 && pz >= 8 && pz <= 10) {
            if (ly == 4 && (px == 9 || pz == 9) && px != pz) return t.light;
            return t.pillar;
        }
        // Puerta de salida
        if (isExitFloor(floor)) {
            BlockState s = exitShrine(x, ly, z, t);
            if (s != null) return s;
        }
        return AIR;
    }

    private static Tier t(int floor) {
        return tier(floor);
    }

    private static boolean isWindowColumn(int x, int z) {
        int ax = Math.abs(x), az = Math.abs(z);
        return ax <= 1 || az <= 1 || Math.abs(ax - az) <= 1;
    }

    @Nullable
    private static BlockState exitShrine(int x, int ly, int z, Tier t) {
        if (z != 0 || Math.abs(x) > 1 || ly > 3) return null;
        if (x == 0 && ly <= 2) {
            return ModBlocks.GRIETA_EXIT_PORTAL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Axis.X);
        }
        return t.frame;
    }

    @Nullable
    private static BlockState roof(int x, int y, int z, int d2) {
        int h = y - ROOF_Y;
        // Almenas sobre el muro exterior
        if (h == 1 && !inside(d2, R - 1)) {
            double ang = Math.atan2(z, x);
            int seg = Mth.floor((ang + Math.PI) / (Math.PI * 2) * 48);
            return (seg & 1) == 0 ? b(Blocks.GILDED_BLACKSTONE) : null;
        }
        // Aguja central
        int ax = Math.abs(x), az = Math.abs(z);
        int width = h < 8 ? 2 : h < 16 ? 1 : 0;
        if (ax <= width && az <= width && h <= 22) {
            if (h == 22) return b(Blocks.SHROOMLIGHT);
            return (h % 4 == 0) ? b(Blocks.GILDED_BLACKSTONE) : b(Blocks.CRYING_OBSIDIAN);
        }
        // Braseros en las 4 direcciones
        if (h == 1 && ((ax == 0 && az == 12) || (az == 0 && ax == 12))) return b(Blocks.MAGMA_BLOCK);
        if (h == 2 && ((ax == 0 && az == 12) || (az == 0 && ax == 12))) return b(Blocks.SHROOMLIGHT);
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

    private static int[] fromLocal(int floor, int u, int v) {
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
        if (!inStairColumn(uv[1]) || uv[0] < -4 || uv[0] > 2) return null;
        int k = uv[0] + 4;            // 0..6 (el 7 esta en la losa del piso siguiente)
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
