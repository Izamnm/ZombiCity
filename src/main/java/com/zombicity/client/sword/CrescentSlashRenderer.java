package com.zombicity.client.sword;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.CrescentSlash;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Tajo Carmesi: media luna roja con el centro blanco, curvada hacia adelante, que vuela en la direccion de la mirada. */
public class CrescentSlashRenderer extends EntityRenderer<CrescentSlash> {
    private static final ResourceLocation TEX = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/slash.png");

    public CrescentSlashRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0;
    }

    @Override
    public void render(CrescentSlash s, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = s.tickCount + pt;
        float k = Mth.clamp(t / CrescentSlash.LIFE, 0.0F, 1.0F);
        float fade = 1.0F - k * k * k;
        float w = s.halfWidth() * (0.8F + 0.3F * k);
        pose.pushPose();
        // (el cliente ya mueve la entidad cada tick; esto suaviza entre ticks)
        pose.mulPose(Axis.YP.rotationDegrees(-s.getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(s.getXRot()));
        pose.mulPose(Axis.ZP.rotationDegrees(14.0F));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEX));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int seg = 20;
        float span = 75.0F * Mth.DEG_TO_RAD;
        for (int layer = 0; layer < 2; layer++) {
            float thick = layer == 0 ? 0.75F : 0.32F;
            float r = layer == 0 ? 0.9F : 1.0F, g = layer == 0 ? 0.05F : 0.85F, b = layer == 0 ? 0.12F : 0.85F;
            float a = (layer == 0 ? 0.95F : 0.9F) * fade;
            for (int i = 0; i < seg; i++) {
                float a0 = -span + 2 * span * i / seg, a1 = -span + 2 * span * (i + 1) / seg;
                float u0 = Math.abs(a0) / span, u1 = Math.abs(a1) / span;
                float x0 = Mth.sin(a0) * w, z0 = (Mth.cos(a0) - 1) * w * 0.7F;
                float x1 = Mth.sin(a1) * w, z1 = (Mth.cos(a1) - 1) * w * 0.7F;
                float th0 = thick * (1.0F - u0 * 0.8F), th1 = thick * (1.0F - u1 * 0.8F);
                put(vc, m, n, x0, 0, z0, u0, 0, r, g, b, a);
                put(vc, m, n, x1, 0, z1, u1, 0, r, g, b, a);
                put(vc, m, n, x1, 0, z1 - th1, u1, 1, r, g, b, a);
                put(vc, m, n, x0, 0, z0 - th0, u0, 1, r, g, b, a);
            }
        }
        pose.popPose();
        super.render(s, yaw, pt, pose, buffers, light);
    }

    private static void put(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FxDraw.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(CrescentSlash s) {
        return TEX;
    }
}
