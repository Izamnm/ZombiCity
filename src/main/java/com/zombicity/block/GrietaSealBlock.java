package com.zombicity.block;

import com.zombicity.network.ClientGrietaState;
import com.zombicity.tower.GrietaProgress;
import com.zombicity.world.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * Sello de escalera. Es solido para todos, excepto para el jugador que ya despejo el piso
 * de abajo y todavia esta en el: asi solo se puede subir con el piso limpio, y una vez arriba
 * el sello vuelve a cerrarse detras (no se puede bajar).
 */
public class GrietaSealBlock extends Block {
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.9F, 0.1F, 0.1F), 1.0F);

    public GrietaSealBlock(Properties props) {
        super(props);
    }

    public static boolean canPass(Player player, BlockPos pos) {
        if (player.isCreative() || player.isSpectator()) return true;
        int stairFloor = TowerLayout.sealStairFloor(pos.getY());
        if (player.level().isClientSide) {
            return ClientGrietaState.openStairFloor() == stairFloor;
        }
        if (player instanceof ServerPlayer sp) {
            return GrietaProgress.get(sp.server).run(sp.getUUID()).canClimbFrom(stairFloor);
        }
        return false;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (ctx instanceof EntityCollisionContext ec) {
            Entity entity = ec.getEntity();
            if (entity instanceof Player player && canPass(player, pos)) return Shapes.empty();
        }
        return Shapes.block();
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState neighbor, Direction dir) {
        return neighbor.is(this) || super.skipRendering(state, neighbor, dir);
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            level.addParticle(RED, pos.getX() + random.nextDouble(), pos.getY() + 1.05D, pos.getZ() + random.nextDouble(),
                    0.0D, 0.0D, 0.0D);
        }
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }
}
