package com.zombicity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zombicity.ZombiCity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

public class GrietaZombieRenderer<T extends Zombie> extends HumanoidMobRenderer<T, GrietaZombieModel<T>> {
    private final ResourceLocation texture;
    private final float scale;

    public GrietaZombieRenderer(EntityRendererProvider.Context ctx, String textureName) {
        this(ctx, textureName, 1.0F);
    }

    /** {@code scale}: tamano del modelo (1 = zombi normal). */
    public GrietaZombieRenderer(EntityRendererProvider.Context ctx, String textureName, float scale) {
        super(ctx, new GrietaZombieModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5F * scale);
        this.scale = scale;
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)),
                ctx.getModelManager()));
        addLayer(new com.zombicity.client.fx.ZombieFxLayer<>(this));
        this.texture = new ResourceLocation(ZombiCity.MODID, "textures/entity/" + textureName + ".png");
    }

    @Override
    protected void scale(T entity, PoseStack poseStack, float partialTick) {
        if (scale != 1.0F) poseStack.scale(scale, scale, scale);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }
}
