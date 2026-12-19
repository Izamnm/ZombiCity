package com.zombicity.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

/**
 * Forma del portal de entrada (como el del End, pero en el piso):
 *
 * <pre>
 *   capa de arriba (y):        capa de abajo (y-1):
 *     . O O O .
 *     O L L L O                  N N N
 *     O L L L O                  N N N
 *     O L L L O                  N N N
 *     . O O O .
 * </pre>
 * O = obsidiana (12, las esquinas no importan), L = lava (fuente), N = netherrack debajo de la lava.
 */
public final class PortalShape {
    private PortalShape() {}

    /** Busca un marco valido que contenga la lava en {@code lavaPos}. Devuelve el centro. */
    public static Optional<BlockPos> find(Level level, BlockPos lavaPos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos center = lavaPos.offset(dx, 0, dz);
                if (isValid(level, center)) return Optional.of(center);
            }
        }
        return Optional.empty();
    }

    public static boolean isValid(Level level, BlockPos center) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean inner = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                if (corner) continue;
                BlockPos p = center.offset(x, 0, z);
                if (inner) {
                    if (!level.getBlockState(p).is(Blocks.LAVA) || !level.getFluidState(p).isSource()) return false;
                    if (!level.getBlockState(p.below()).is(Blocks.NETHERRACK)) return false;
                } else if (!level.getBlockState(p).is(Blocks.OBSIDIAN)) {
                    return false;
                }
            }
        }
        return true;
    }
}
