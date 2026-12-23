package com.zombicity.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * Portal de atajo de la isla: lleva al piso 25, 50 o 75 si el equipo ya vencio al jefe de ese piso.
 * Apagado (gris) mientras no se pueda usar.
 */
public class RiftWarpBlock extends Block {
    /** 0 = piso 25, 1 = piso 50, 2 = piso 75. */
    public static final IntegerProperty CHECKPOINT = IntegerProperty.create("checkpoint", 0, 2);
    public static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");
    public static final int[] FLOORS = {25, 50, 75};
    private static final int[] COLORS = {0xE8B84A, 0x9B4DFF, 0xFF6A1A};
    private static final VoxelShape SHAPE = Block.box(6.0D, 0.0D, 0.0D, 10.0D, 16.0D, 16.0D);

    public RiftWarpBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(CHECKPOINT, 0).setValue(UNLOCKED, false));
    }

    public static int floorOf(BlockState state) {
        return FLOORS[state.getValue(CHECKPOINT)];
    }

    public static int colorOf(int checkpoint) {
        return COLORS[checkpoint];
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHECKPOINT, UNLOCKED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player) || player.isPassenger()) return;
        // Un solo intento cada 2 s (si no, al estar parado adentro se repetiria cada tick)
        long now = level.getGameTime();
        var data = player.getPersistentData();
        if (now - data.getLong("zombicity_warp_at") < 40 && now >= data.getLong("zombicity_warp_at")) return;
        data.putLong("zombicity_warp_at", now);
        com.zombicity.tower.TowerManager.warp(player, floorOf(state));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean on = state.getValue(UNLOCKED);
        if (on && random.nextInt(90) == 0) {
            level.playLocalSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, SoundEvents.PORTAL_AMBIENT,
                    SoundSource.BLOCKS, 0.3F, random.nextFloat() * 0.4F + 0.9F, false);
        }
        int c = on ? COLORS[state.getValue(CHECKPOINT)] : 0x555555;
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F), 1.0F);
        for (int i = 0; i < (on ? 3 : 1); i++) {
            level.addParticle(dust, pos.getX() + 0.3D + random.nextDouble() * 0.4D, pos.getY() + random.nextDouble(),
                    pos.getZ() + random.nextDouble(), 0.0D, on ? 0.03D : 0.0D, 0.0D);
        }
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }
}
