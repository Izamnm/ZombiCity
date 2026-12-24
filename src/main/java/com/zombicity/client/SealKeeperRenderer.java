package com.zombicity.client;

import com.zombicity.ZombiCity;
import com.zombicity.entity.SealKeeper;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** El explorador del sello: como el de la tienda, pero con la capa azul de los guardianes. */
public class SealKeeperRenderer extends HumanoidMobRenderer<SealKeeper, PlayerModel<SealKeeper>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(ZombiCity.MODID, "textures/entity/seal_keeper.png");

    public SealKeeperRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(SealKeeper entity) {
        return TEXTURE;
    }
}
