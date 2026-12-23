package com.zombicity.client;

import com.zombicity.ZombiCity;
import com.zombicity.entity.SpectralWolf;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Lobo fantasma: modelo de lobo con la textura azul, un poco transparente, y sus marcas cian brillan en la oscuridad. */
public class SpectralWolfRenderer extends MobRenderer<SpectralWolf, WolfModel<SpectralWolf>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(ZombiCity.MODID, "textures/entity/spectral_wolf.png");
    private static final RenderType GLOW = RenderType.eyes(new ResourceLocation(ZombiCity.MODID, "textures/entity/spectral_wolf_glow.png"));

    public SpectralWolfRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WolfModel<>(ctx.bakeLayer(ModelLayers.WOLF)), 0.4F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    protected float getBob(SpectralWolf wolf, float partialTick) {
        return wolf.getTailAngle();
    }

    @Nullable
    @Override
    protected RenderType getRenderType(SpectralWolf wolf, boolean visible, boolean translucent, boolean glowing) {
        return RenderType.entityTranslucent(TEXTURE);
    }

    @Override
    public ResourceLocation getTextureLocation(SpectralWolf wolf) {
        return TEXTURE;
    }
}
