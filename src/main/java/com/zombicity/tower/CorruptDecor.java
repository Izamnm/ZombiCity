package com.zombicity.tower;

import com.zombicity.world.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * La Grieta Corrupta se vuelve morada: al llegar a cada piso, sus ladrillos rojos pasan a purpura, los vidrios
 * rojos a morados, las luces a luces perladas... y los monstruos sueltan un aura morada.
 */
public final class CorruptDecor {
    public static final Vector3f PURPLE = new Vector3f(0.62F, 0.25F, 1.0F);
    private static final Map<Block, Block> SWAP = new IdentityHashMap<>();

    static {
        SWAP.put(Blocks.RED_NETHER_BRICKS, Blocks.PURPUR_BLOCK);
        SWAP.put(Blocks.RED_NETHER_BRICK_STAIRS, Blocks.PURPUR_STAIRS);
        SWAP.put(Blocks.RED_NETHER_BRICK_SLAB, Blocks.PURPUR_SLAB);
        SWAP.put(Blocks.CHISELED_NETHER_BRICKS, Blocks.PURPUR_PILLAR);
        SWAP.put(Blocks.RED_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS);
        SWAP.put(Blocks.RED_STAINED_GLASS_PANE, Blocks.PURPLE_STAINED_GLASS_PANE);
        SWAP.put(Blocks.NETHER_WART_BLOCK, Blocks.AMETHYST_BLOCK);
        SWAP.put(Blocks.SHROOMLIGHT, Blocks.PEARLESCENT_FROGLIGHT);
        SWAP.put(Blocks.OCHRE_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT);
        SWAP.put(Blocks.MAGMA_BLOCK, Blocks.CRYING_OBSIDIAN);
        SWAP.put(Blocks.RED_CANDLE, Blocks.PURPLE_CANDLE);
        SWAP.put(Blocks.TERRACOTTA, Blocks.PURPLE_TERRACOTTA);
        SWAP.put(Blocks.RED_SAND, Blocks.PURPLE_CONCRETE_POWDER);
        SWAP.put(Blocks.CRIMSON_HYPHAE, Blocks.PURPLE_WOOL);
        SWAP.put(Blocks.NETHERRACK, Blocks.MYCELIUM);
        SWAP.put(Blocks.WEEPING_VINES, Blocks.CAVE_VINES);
        SWAP.put(Blocks.WEEPING_VINES_PLANT, Blocks.CAVE_VINES_PLANT);
        SWAP.put(Blocks.GILDED_BLACKSTONE, Blocks.AMETHYST_BLOCK);
    }

    private CorruptDecor() {}

    public static boolean swaps(Block block) {
        return SWAP.containsKey(block);
    }

    /** Pinta de morado el piso {@code floor} (y la azotea si es el ultimo). Devuelve cuantos bloques cambio. */
    public static int corruptFloor(ServerLevel level, GrietaProgress team, int floor) {
        int ox = team.originX();
        int y0 = TowerLayout.floorBaseY(floor);
        int y1 = floor >= TowerLayout.FLOORS ? TowerLayout.TOP_Y : y0 + TowerLayout.FLOOR_H - 1;
        int r = TowerLayout.OUTER + 1;
        int changed = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = y0; y <= y1; y++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    pos.set(ox + x, y, z);
                    BlockState state = level.getBlockState(pos);
                    Block to = SWAP.get(state.getBlock());
                    if (to == null) continue;
                    level.setBlock(pos, copy(state, to.defaultBlockState()), Block.UPDATE_CLIENTS);
                    changed++;
                }
            }
        }
        return changed;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState copy(BlockState from, BlockState to) {
        for (Property prop : from.getProperties()) {
            if (to.hasProperty(prop)) to = to.setValue(prop, from.getValue(prop));
        }
        return to;
    }

    /** Aura morada alrededor de los monstruos del piso (cada pocos ticks). */
    public static void aura(ServerLevel level, GrietaProgress team) {
        if (team.corruption <= 0 || level.getGameTime() % 4 != 0) return;
        DustParticleOptions dust = new DustParticleOptions(PURPLE, 1.3F);
        for (UUID id : team.wave) {
            Entity e = level.getEntity(id);
            if (e == null || !e.isAlive()) continue;
            boolean boss = e instanceof com.zombicity.entity.boss.GrietaBoss;
            double w = e.getBbWidth() * 0.6D, h = e.getBbHeight();
            com.zombicity.fx.Particles.send(level, dust, e.getX(), e.getY() + h * 0.5D, e.getZ(), boss ? 6 : 2, w, h * 0.4D, w, 0.0D);
            com.zombicity.fx.Particles.send(level, ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 0.2D, e.getZ(), boss ? 6 : 1, w, 0.1D, w, 0.02D);
            if (boss && level.getGameTime() % 8 == 0) {
                com.zombicity.fx.Particles.send(level, ParticleTypes.WITCH, e.getX(), e.getY() + h + 0.3D, e.getZ(), 3, w, 0.2D, w, 0.0D);
            }
        }
    }
}
