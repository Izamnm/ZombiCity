package com.zombicity.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.entity.RuneCircle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Circulo magico: anillo de runas grande y otro chico girando al reves, y un velo de luz que sube del borde. */
public class RuneCircleRenderer extends EntityRenderer<RuneCircle> {
    private static final ResourceLocation RUNES = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/rune_circle.png");
    private static final ResourceLocation INNER = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/rune_circle_inner.png");
    private static final ResourceLocation GLOW = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/circle_glow.png");
    private static final int SEGMENTS = 24;

    public RuneCircleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(RuneCircle c, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = c.tickCount + partialTick;
        float life = c.getLife();
        float in = Mth.clamp(t / 6.0F, 0.0F, 1.0F), out = Mth.clamp((life - t) / 6.0F, 0.0F, 1.0F);
        float a = Math.min(in, out);
        if (a <= 0) return;
        int col = c.getColor();
        float r = FxDraw.red(col), g = FxDraw.green(col), b = FxDraw.blue(col);
        float rad = c.getRadius() * (0.6F + 0.4F * in);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(c.getYRot() + t * 4.0F));
        FxDraw.flat(buffers.getBuffer(RenderType.entityTranslucentEmissive(RUNES)), pose, rad, 0.01F, r, g, b, 0.9F * a);
        pose.mulPose(Axis.YP.rotationDegrees(-t * 9.0F));
        FxDraw.flat(buffers.getBuffer(RenderType.entityTranslucentEmissive(INNER)), pose, rad * 0.62F, 0.02F, Math.min(1, r + 0.3F),
                Math.min(1, g + 0.3F), Math.min(1, b + 0.3F), 0.85F * a);
        pose.popPose();
        // Velo de luz: un cilindro que se desvanece hacia arriba y late
        float h = (0.5F + 0.35F * Mth.sin(t * 0.5F)) * c.getRadius() * in;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float wr = rad * 0.95F;
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = Mth.TWO_PI * i / SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / SEGMENTS;
            float x0 = Mth.cos(a0) * wr, z0 = Mth.sin(a0) * wr, x1 = Mth.cos(a1) * wr, z1 = Mth.sin(a1) * wr;
            float u0 = (float) i / SEGMENTS * 4 + t * 0.02F, u1 = (float) (i + 1) / SEGMENTS * 4 + t * 0.02F;
            put(vc, m, n, x0, 0, z0, u0, 1, r, g, b, 0.7F * a);
            put(vc, m, n, x0, h, z0, u0, 0, r, g, b, 0.0F);
            put(vc, m, n, x1, h, z1, u1, 0, r, g, b, 0.0F);
            put(vc, m, n, x1, 0, z1, u1, 1, r, g, b, 0.7F * a);
        }
        super.render(c, yaw, partialTick, pose, buffers, light);
    }

    private static void put(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FxDraw.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(RuneCircle c) {
        return RUNES;
    }
}
