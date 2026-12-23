package com.zombicity;

import com.zombicity.block.GrietaExitPortalBlock;
import com.zombicity.block.GrietaPortalBlock;
import com.zombicity.block.GrietaSealBlock;
import com.zombicity.block.GrietaSnowBlock;
import com.zombicity.block.HangingHeadBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ZombiCity.MODID);

    /** Portal horizontal (en el piso, como el del End) que lleva a La Grieta. */
    public static final RegistryObject<Block> GRIETA_PORTAL = BLOCKS.register("grieta_portal",
            () -> new GrietaPortalBlock(portalProps()));

    /** Puerta roja de 2 bloques que saca al jugador de La Grieta. */
    public static final RegistryObject<Block> GRIETA_EXIT_PORTAL = BLOCKS.register("grieta_exit_portal",
            () -> new GrietaExitPortalBlock(portalProps()));

    /** Portales de atajo de la isla: llevan a los pisos 25, 50 y 75 cuando ya venciste a su jefe. */
    public static final RegistryObject<Block> RIFT_WARP = BLOCKS.register("rift_warp",
            () -> new com.zombicity.block.RiftWarpBlock(portalProps()
                    .lightLevel(state -> state.getValue(com.zombicity.block.RiftWarpBlock.UNLOCKED) ? 12 : 3)));

    /** Membrana roja que tapa cada escalera hasta que despejas tu piso. */
    public static final RegistryObject<Block> GRIETA_SEAL = BLOCKS.register("grieta_seal",
            () -> new GrietaSealBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(-1.0F, 3600000.0F)
                    .lightLevel(state -> 7)
                    .sound(SoundType.HONEY_BLOCK)
                    .noOcclusion()
                    .noLootTable()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
                    .pushReaction(PushReaction.BLOCK)));

    /** Nieve que deja el zombi nevado; se derrite en 5 segundos y frena al jugador. */
    public static final RegistryObject<Block> GRIETA_SNOW = BLOCKS.register("grieta_snow",
            () -> new GrietaSnowBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .noCollission()
                    .instabreak()
                    .replaceable()
                    .sound(SoundType.SNOW)
                    .noLootTable()
                    .pushReaction(PushReaction.DESTROY)));

    /** Cabezas que cuelgan de cadenas en el techo de la torre. */
    public static final RegistryObject<Block> HANGING_ZOMBIE_HEAD = BLOCKS.register("hanging_zombie_head",
            () -> new HangingHeadBlock(headProps()));
    public static final RegistryObject<Block> HANGING_SKELETON_HEAD = BLOCKS.register("hanging_skeleton_head",
            () -> new HangingHeadBlock(headProps()));

    private static BlockBehaviour.Properties headProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(1.0F, 6.0F)
                .sound(SoundType.CHAIN)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties portalProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_RED)
                .noCollission()
                .strength(-1.0F, 3600000.0F)
                .lightLevel(state -> 12)
                .sound(SoundType.GLASS)
                .noLootTable()
                .pushReaction(PushReaction.BLOCK);
    }

    private ModBlocks() {}
}
