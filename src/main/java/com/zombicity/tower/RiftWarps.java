package com.zombicity.tower;

import com.zombicity.ModBlocks;
import com.zombicity.block.RiftWarpBlock;
import com.zombicity.entity.boss.BossKind;
import com.zombicity.world.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Los tres portales de atajo de la isla (pisos 25, 50 y 75), al oeste del camino de llegada.
 * No salen de la generacion del mundo: se construyen (o se reparan) cuando alguien entra a La Grieta,
 * asi tambien aparecen en mundos ya creados. Se encienden cuando el equipo vence al jefe de ese piso.
 */
public final class RiftWarps {
    public static final int X = -8;
    public static final int[] Z = {24, 28, 32};
    public static final int Y = TowerLayout.BASE_Y + 1;
    private static final String LABEL_TAG = "zombicity_warp_label";
    private static final Block[] ACCENT = {Blocks.GOLD_BLOCK, Blocks.CRYING_OBSIDIAN, Blocks.SHROOMLIGHT};

    private RiftWarps() {}

    /** Donde esta el portal (bloque de abajo) del atajo {@code i}. */
    public static BlockPos portal(int i) {
        return new BlockPos(X, Y, Z[i]);
    }

    /** Construye lo que falte, enciende/apaga los portales segun el progreso y pone los carteles. */
    public static void ensure(ServerLevel grieta) {
        GrietaProgress team = GrietaProgress.get(grieta.getServer());
        for (int i = 0; i < 3; i++) {
            if (!grieta.getBlockState(portal(i)).is(ModBlocks.RIFT_WARP.get())) build(grieta, i);
            boolean on = team.maxCleared >= RiftWarpBlock.FLOORS[i];
            BlockState state = ModBlocks.RIFT_WARP.get().defaultBlockState()
                    .setValue(RiftWarpBlock.CHECKPOINT, i).setValue(RiftWarpBlock.UNLOCKED, on);
            for (int dy = 0; dy < 3; dy++) {
                BlockPos pos = portal(i).above(dy);
                if (grieta.getBlockState(pos) != state) grieta.setBlock(pos, state, Block.UPDATE_CLIENTS);
            }
        }
        labels(grieta, team);
    }

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Arco de piedra negra de 3x5 con el portal adentro, mirando al camino. */
    private static void build(ServerLevel level, int i) {
        int c = Z[i];
        for (int x = X - 1; x <= X + 1; x++)
            for (int z = c - 1; z <= c + 1; z++) {
                set(level, x, Y - 1, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
                for (int y = Y; y <= Y + 5; y++) set(level, x, y, z, Blocks.AIR);
            }
        set(level, X, Y - 1, c, Blocks.GILDED_BLACKSTONE);
        for (int y = Y; y <= Y + 3; y++) {
            set(level, X, y, c - 1, y == Y + 3 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
            set(level, X, y, c + 1, y == Y + 3 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        set(level, X, Y + 3, c, Blocks.POLISHED_BLACKSTONE_BRICKS);
        set(level, X, Y + 4, c, ACCENT[i]);
        // Caminito hasta el camino principal
        for (int x = X + 2; x <= -4; x++) set(level, x, Y - 1, c, Blocks.POLISHED_BLACKSTONE_BRICKS);
        for (int x = X + 2; x <= -4; x++) set(level, x, Y, c, Blocks.AIR);
    }

    /** Carteles flotantes ("Piso 25 · El Faraon Eterno", y si esta cerrado, que falta). */
    private static void labels(ServerLevel level, GrietaProgress team) {
        AABB box = new AABB(X - 3, Y, Z[0] - 3, X + 3, Y + 8, Z[2] + 3);
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, e -> e.getTags().contains(LABEL_TAG))) e.discard();
        for (int i = 0; i < 3; i++) {
            int floor = RiftWarpBlock.FLOORS[i];
            BossKind boss = BossKind.forFloor(floor);
            boolean on = team.maxCleared >= floor;
            Component text = Component.translatable("zombicity.warp.label", floor)
                    .withStyle(Style.EMPTY.withColor(RiftWarpBlock.colorOf(i)).withBold(true))
                    .append("\n")
                    .append(on ? Component.translatable("zombicity.warp.open").withStyle(ChatFormatting.GREEN)
                            : Component.translatable("zombicity.warp.locked", Component.translatable(boss.translationKey())).withStyle(ChatFormatting.GRAY));
            CompoundTag tag = new CompoundTag();
            tag.putString("id", "minecraft:text_display");
            tag.putString("text", Component.Serializer.toJson(text));
            tag.putString("billboard", "center");
            tag.putString("alignment", "center");
            ListTag tags = new ListTag();
            tags.add(StringTag.valueOf(LABEL_TAG));
            tag.put("Tags", tags);
            double lx = X + 0.5D, ly = Y + 5.6D, lz = Z[i] + 0.5D;
            Entity label = EntityType.loadEntityRecursive(tag, level, e -> {
                e.moveTo(lx, ly, lz, 0.0F, 0.0F);
                return e;
            });
            if (label != null) level.addFreshEntity(label);
        }
    }
}
