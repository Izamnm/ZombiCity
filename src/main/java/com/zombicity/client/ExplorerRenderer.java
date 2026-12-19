package com.zombicity.client;

import com.zombicity.ZombiCity;
import com.zombicity.entity.ExplorerEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ExplorerRenderer extends HumanoidMobRenderer<ExplorerEntity, PlayerModel<ExplorerEntity>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(ZombiCity.MODID, "textures/entity/explorer.png");

    public ExplorerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(ExplorerEntity entity) {
        return TEXTURE;
    }
}
