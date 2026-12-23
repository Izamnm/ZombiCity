package com.zombicity.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zombicity.ZombiCity;
import net.minecraft.client.renderer.entity.BatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ambient.Bat;

/** Murcielago maldito: el modelo del murcielago con vendas de momia y ojos rojos. */
public class CurseBatRenderer extends BatRenderer {
    private static final ResourceLocation TEX = new ResourceLocation(ZombiCity.MODID, "textures/entity/curse_bat.png");

    public CurseBatRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(Bat bat) {
        return TEX;
    }

    @Override
    protected void scale(Bat bat, PoseStack pose, float partialTick) {
        pose.scale(0.42F, 0.42F, 0.42F);
    }
}
