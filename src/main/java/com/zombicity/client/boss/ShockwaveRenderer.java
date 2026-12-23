package com.zombicity.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zombicity.ZombiCity;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.boss.Shockwave;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Anillo de la onda de choque: una pared baja de energia que se abre y se desvanece. */
public class ShockwaveRenderer extends EntityRenderer<Shockwave> {
    private static final ResourceLocation TEX = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/shockwave.png");
    private static final int SEG = 48;

    public ShockwaveRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(Shockwave w, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float r = w.getRadius();
        if (r < 0) return;
        r = Math.min(w.getMax(), r + Shockwave.SPEED * pt);
        float a = Mth.clamp(1.0F - r / w.getMax(), 0.0F, 1.0F) * 0.9F + 0.1F;
        int c = w.getColor();
        float cr = FxDraw.red(c), cg = FxDraw.green(c), cb = FxDraw.blue(c);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEX));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float h = 1.3F;
        float t = w.tickCount + pt;
        for (int i = 0; i < SEG; i++) {
            float a0 = Mth.TWO_PI * i / SEG, a1 = Mth.TWO_PI * (i + 1) / SEG;
            float x0 = Mth.cos(a0), z0 = Mth.sin(a0), x1 = Mth.cos(a1), z1 = Mth.sin(a1);
            float u0 = i / 8.0F + t * 0.05F, u1 = (i + 1) / 8.0F + t * 0.05F;
            // pared
            put(vc, m, n, x0 * r, 0, z0 * r, u0, 1, cr, cg, cb, a);
            put(vc, m, n, x0 * r, h, z0 * r, u0, 0, cr, cg, cb, 0);
            put(vc, m, n, x1 * r, h, z1 * r, u1, 0, cr, cg, cb, 0);
            put(vc, m, n, x1 * r, 0, z1 * r, u1, 1, cr, cg, cb, a);
            // nucleo blanco y caliente en la base
            put(vc, m, n, x0 * r, 0, z0 * r, u0, 1, 1, 1, 1, a);
            put(vc, m, n, x0 * r, 0.35F, z0 * r, u0, 0.6F, 1, 1, 1, 0);
            put(vc, m, n, x1 * r, 0.35F, z1 * r, u1, 0.6F, 1, 1, 1, 0);
            put(vc, m, n, x1 * r, 0, z1 * r, u1, 1, 1, 1, 1, a);
            // suelo agrietado (franja por dentro del anillo)
            float ri = Math.max(0, r - 1.2F);
            put(vc, m, n, x0 * ri, 0.03F, z0 * ri, u0, 0.5F, cr, cg, cb, 0);
            put(vc, m, n, x0 * r, 0.03F, z0 * r, u0, 1, cr, cg, cb, a * 0.8F);
            put(vc, m, n, x1 * r, 0.03F, z1 * r, u1, 1, cr, cg, cb, a * 0.8F);
            put(vc, m, n, x1 * ri, 0.03F, z1 * ri, u1, 0.5F, cr, cg, cb, 0);
        }
        super.render(w, yaw, pt, pose, buffers, light);
    }

    private static void put(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FxDraw.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
    }

    /** El anillo es mucho mas grande que la entidad: se dibuja aunque el centro quede fuera de la vista. */
    @Override
    public boolean shouldRender(Shockwave w, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return w.distanceToSqr(x, y, z) < 64 * 64;
    }

    @Override
    public ResourceLocation getTextureLocation(Shockwave w) {
        return TEX;
    }
}
