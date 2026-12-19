package com.zombicity.world;

import com.mojang.serialization.Codec;
import com.zombicity.ZombiCity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModWorldGen {
    public static final ResourceLocation GRIETA_ID = new ResourceLocation(ZombiCity.MODID, "la_grieta");
    public static final ResourceKey<Level> LA_GRIETA = ResourceKey.create(Registries.DIMENSION, GRIETA_ID);

    public static final DeferredRegister<Codec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ZombiCity.MODID);

    public static final RegistryObject<Codec<GrietaChunkGenerator>> GRIETA_GENERATOR =
            CHUNK_GENERATORS.register("grieta", () -> GrietaChunkGenerator.CODEC);

    public static boolean isGrieta(Level level) {
        return level.dimension() == LA_GRIETA;
    }

    private ModWorldGen() {}
}
