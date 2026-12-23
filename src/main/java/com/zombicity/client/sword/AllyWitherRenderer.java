package com.zombicity.client.sword;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zombicity.ZombiCity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WitherBossRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.boss.wither.WitherBoss;

/** El wither aliado: el modelo del wither a la mitad de tamano, con un tono morado de alma. */
public class AllyWitherRenderer extends WitherBossRenderer {
    private static final ResourceLocation TEX = new ResourceLocation(ZombiCity.MODID, "textures/entity/ally_wither.png");

    public AllyWitherRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.5F;
    }

    @Override
    public ResourceLocation getTextureLocation(WitherBoss wither) {
        return TEX;
    }

    @Override
    protected void scale(WitherBoss wither, PoseStack pose, float partialTick) {
        pose.scale(1.0F, 1.0F, 1.0F);
    }
}
