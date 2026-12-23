package com.zombicity.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.FallenSoul;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Alma caida: una llama azul que late sobre un circulo de runas, con el nombre del jugador. */
public class FallenSoulRenderer extends EntityRenderer<FallenSoul> {
    private static final ResourceLocation ORB = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/orb.png");
    private static final ResourceLocation RING = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/rune_circle.png");

    public FallenSoulRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(FallenSoul s, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = s.tickCount + pt;
        float fade = Mth.clamp((FallenSoul.LIFETIME - t) / 40.0F, 0.0F, 1.0F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(t * 3));
        FxDraw.flat(buffers.getBuffer(RenderType.entityTranslucentEmissive(RING)), pose, 0.9F, -0.55F, 0.4F, 0.9F, 1.0F, 0.8F * fade);
        pose.translate(0, 0.25F + Mth.sin(t * 0.12F) * 0.12F, 0);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(ORB));
        pose.mulPose(Axis.XP.rotationDegrees(t * 2));
        FxDraw.cube(vc, pose, 0.14F, 0.8F, 1.0F, 1.0F, fade);
        float p = 0.26F + Mth.sin(t * 0.3F) * 0.04F;
        FxDraw.cube(vc, pose, p, 0.3F, 0.8F, 1.0F, 0.35F * fade);
        FxDraw.cube(vc, pose, p * 1.7F, 0.2F, 0.6F, 1.0F, 0.12F * fade);
        pose.popPose();
        super.render(s, yaw, pt, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FallenSoul s) {
        return ORB;
    }
}
