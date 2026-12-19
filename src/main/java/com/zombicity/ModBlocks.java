package com.zombicity;

import com.zombicity.block.GrietaExitPortalBlock;
import com.zombicity.block.GrietaPortalBlock;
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
