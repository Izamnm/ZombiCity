package com.zombicity.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Generador de La Grieta: todo es vacio salvo la isla, la torre y las rocas
 * flotantes que describe {@link TowerLayout}.
 */
public class GrietaChunkGenerator extends ChunkGenerator {
    public static final Codec<GrietaChunkGenerator> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
    ).apply(inst, inst.stable(GrietaChunkGenerator::new)));

    public GrietaChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState random,
                                                        StructureManager structures, ChunkAccess chunk) {
        // En los hilos del juego (como el mundo normal): varios chunks de la torre a la vez
        return CompletableFuture.supplyAsync(() -> fill(chunk), net.minecraft.Util.backgroundExecutor());
    }

    private static ChunkAccess fill(ChunkAccess chunk) {
        ChunkPos cp = chunk.getPos();
        // Cada equipo tiene su torre (todas iguales): se genera con las coordenadas respecto al centro de la suya
        int minX = TowerLayout.localX(cp.getMinBlockX()), minZ = cp.getMinBlockZ();
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        int coreR = TowerLayout.CORE_R;
        boolean touchesCore = minX <= coreR && minX + 15 >= -coreR && minZ <= coreR && minZ + 15 >= -coreR;
        int coreMinY = TowerLayout.BASE_Y - TowerLayout.ISLAND_DEPTH - 4;
        int coreMaxY = TowerLayout.TOP_Y;

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = minX + lx, z = minZ + lz;

                if (touchesCore && x * x + z * z <= coreR * coreR) {
                    for (int y = coreMinY; y <= coreMaxY; y++) {
                        BlockState s = TowerLayout.core(x, y, z);
                        if (s != null) place(chunk, pos.set(x, y, z), s, oceanFloor, worldSurface);
                    }
                }

                for (int i = 0; i < TowerLayout.ROCK_COUNT; i++) {
                    int[] r = TowerLayout.ROCKS[i];
                    int reach = r[3] + 3;
                    if (Math.abs(x - r[0]) > reach || Math.abs(z - r[2]) > reach) continue;
                    for (int y = r[1] - reach; y <= r[1] + reach; y++) {
                        BlockState s = TowerLayout.rock(i, x, y, z);
                        if (s != null) place(chunk, pos.set(x, y, z), s, oceanFloor, worldSurface);
                    }
                }
            }
        }
        return chunk;
    }

    private static void place(ChunkAccess chunk, BlockPos pos, BlockState state, Heightmap a, Heightmap b) {
        if (state.isAir()) return;
        chunk.setBlockState(pos, state, false);
        a.update(pos.getX() & 15, pos.getY(), pos.getZ() & 15, state);
        b.update(pos.getX() & 15, pos.getY(), pos.getZ() & 15, state);
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomeManager,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public int getGenDepth() {
        return TowerLayout.HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return TowerLayout.MIN_Y;
    }

    @Override
    public int getMinY() {
        return TowerLayout.MIN_Y;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        x = TowerLayout.localX(x);
        for (int y = TowerLayout.TOP_Y; y >= TowerLayout.MIN_Y; y--) {
            BlockState s = TowerLayout.get(x, y, z);
            if (s != null && type.isOpaque().test(s)) return y + 1;
        }
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        x = TowerLayout.localX(x);
        int min = level.getMinBuildHeight();
        BlockState[] column = new BlockState[level.getHeight()];
        for (int i = 0; i < column.length; i++) {
            BlockState s = TowerLayout.get(x, min + i, z);
            column[i] = s == null ? Blocks.AIR.defaultBlockState() : s;
        }
        return new NoiseColumn(min, column);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("La Grieta - piso " + TowerLayout.floorAt(pos.getY()));
    }
}
