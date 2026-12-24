package com.zombicity.item;

import com.zombicity.ModBlocks;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.PortalShape;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/**
 * Diamante rojo. Resiste el fuego, asi que flota en la lava; si cae en la lava de un
 * marco de portal valido, la lava se convierte en el portal a La Grieta.
 */
public class RedDiamondItem extends Item {
    public RedDiamondItem(Properties props) {
        super(props);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        Level level = entity.level();
        if (!(level instanceof ServerLevel server) || entity.tickCount % 4 != 0 || ModWorldGen.isGrieta(level)) {
            return false;
        }
        BlockPos pos = entity.blockPosition();
        BlockPos lava = null;
        if (level.getFluidState(pos).is(FluidTags.LAVA)) lava = pos;
        else if (level.getFluidState(pos.below()).is(FluidTags.LAVA)) lava = pos.below();
        if (lava == null) return false;

        Optional<BlockPos> center = PortalShape.find(level, lava);
        if (center.isEmpty()) return false;

        BlockPos c = center.get();
        BlockState portal = ModBlocks.GRIETA_PORTAL.get().defaultBlockState();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlock(c.offset(x, 0, z), portal, Block.UPDATE_ALL);
            }
        }

        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        level.playSound(null, c, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 1.0F, 0.6F);
        com.zombicity.fx.Particles.send(server, ParticleTypes.LAVA, c.getX() + 0.5D, c.getY() + 1.0D, c.getZ() + 0.5D, 40, 1.2D, 0.5D, 1.2D, 0.1D);
        for (ServerPlayer p : server.players()) {
            if (p.distanceToSqr(c.getX(), c.getY(), c.getZ()) < 64 * 64) {
                p.displayClientMessage(Component.translatable("zombicity.portal.opened").withStyle(ChatFormatting.DARK_RED), false);
                // Quienes estan al lado seguramente van a entrar: su torre se va creando mientras tanto
                ServerLevel grieta = server.getServer().getLevel(ModWorldGen.LA_GRIETA);
                if (grieta != null && p.distanceToSqr(c.getX(), c.getY(), c.getZ()) < 24 * 24) {
                    com.zombicity.world.Arrivals.prepare(grieta, com.zombicity.tower.GrietaProgress.of(p));
                }
            }
        }

        stack.shrink(1);
        if (stack.isEmpty()) entity.discard();
        else entity.setItem(stack);
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.zombicity.red_diamond.desc").withStyle(ChatFormatting.GRAY));
    }
}
