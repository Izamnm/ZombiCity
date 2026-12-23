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

    /** Con su tienda abierta no se ve el nombre (si no, se dibuja encima de la pantalla y del retrato). */
    @Override
    protected boolean shouldShowName(ExplorerEntity entity) {
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof ShopScreen) return false;
        return super.shouldShowName(entity);
    }

    @Override
    public ResourceLocation getTextureLocation(ExplorerEntity entity) {
        return TEXTURE;
    }
}
