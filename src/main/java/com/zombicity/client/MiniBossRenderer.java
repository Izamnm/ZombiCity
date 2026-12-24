package com.zombicity.client;

import com.zombicity.ZombiCity;
import com.zombicity.entity.MiniBoss;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Minijefes: zombi grande con la piel de su variante y partes que brillan. */
public class MiniBossRenderer extends GrietaZombieRenderer<MiniBoss> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[MiniBoss.Variant.values().length];

    static {
        for (MiniBoss.Variant v : MiniBoss.Variant.values()) {
            TEXTURES[v.ordinal()] = new ResourceLocation(ZombiCity.MODID, "textures/entity/miniboss_" + v.id + ".png");
        }
    }

    public MiniBossRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, "miniboss_executioner", MiniBoss.SCALE);
        addLayer(new com.zombicity.client.boss.MiniBossGlowLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(MiniBoss entity) {
        return TEXTURES[entity.variant().ordinal()];
    }
}
