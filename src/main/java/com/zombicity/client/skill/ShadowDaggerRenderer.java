package com.zombicity.client.skill;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.ShadowDagger;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Daga de sombra en 3D: hoja azul que brilla, guarda y mango oscuros, y un halo detras; gira sobre su eje. */
public class ShadowDaggerRenderer extends EntityRenderer<ShadowDagger> {
    private static final ResourceLocation WHITE = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/white.png");
    private static final ResourceLocation GLOW = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/orb.png");

    public ShadowDaggerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0;
    }

    @Override
    public void render(ShadowDagger d, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = d.tickCount + pt;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(pt, d.yRotO, d.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, d.xRotO, d.getXRot())));
        pose.mulPose(Axis.ZP.rotationDegrees(t * 40.0F));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        // hoja: caja larga y fina hacia adelante (+Z), con la punta mas angosta
        box(vc, pose, 0, 0, 0.18F, 0.07F, 0.018F, 0.30F, 0.55F, 0.8F, 1.0F, 0.95F);
        box(vc, pose, 0, 0, 0.52F, 0.04F, 0.015F, 0.06F, 0.8F, 0.95F, 1.0F, 0.95F);
        box(vc, pose, 0, 0, 0.18F, 0.025F, 0.025F, 0.30F, 1.0F, 1.0F, 1.0F, 0.9F);
        // guarda y mango
        box(vc, pose, 0, 0, -0.14F, 0.16F, 0.03F, 0.03F, 0.25F, 0.2F, 0.6F, 1.0F);
        box(vc, pose, 0, 0, -0.27F, 0.03F, 0.03F, 0.11F, 0.08F, 0.06F, 0.2F, 1.0F);
        // halo
        pose.pushPose();
        pose.translate(0, 0, 0.1F);
        FxDraw.cube(buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW)), pose, 0.22F, 0.3F, 0.6F, 1.0F, 0.35F);
        pose.popPose();
        pose.popPose();
        super.render(d, yaw, pt, pose, buffers, light);
    }

    private static void box(VertexConsumer vc, PoseStack pose, float x, float y, float z, float hx, float hy, float hz,
                            float r, float g, float b, float a) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(hx, hy, hz);
        FxDraw.cube(vc, pose, 1.0F, r, g, b, a);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(ShadowDagger d) {
        return WHITE;
    }
}
