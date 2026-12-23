package com.zombicity.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Ayudantes para dibujar efectos sueltos (cubos y cuadrados que brillan). */
public final class FxDraw {
    public static final int FULL_BRIGHT = 0xF000F0;

    private FxDraw() {}

    /** Cubo centrado de lado 2*half (en bloques), con la textura entera en cada cara. */
    public static void cube(VertexConsumer vc, PoseStack pose, float half, float r, float g, float b, float a) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float h = half;
        float[][] faces = {
                {-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0, 0, 1},
                {h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0, 0, -1},
                {-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1, 0, 0},
                {h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1, 0, 0},
                {-h, h, h, h, h, h, h, h, -h, -h, h, -h, 0, 1, 0},
                {-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0, -1, 0},
        };
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (float[] f : faces) {
            for (int i = 0; i < 4; i++) {
                vc.vertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).color(r, g, b, a).uv(uv[i][0], uv[i][1])
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT).normal(n, f[12], f[13], f[14]).endVertex();
            }
        }
    }

    /** Cubo con una parte de una textura (un sprite del atlas de bloques, por ejemplo la lava). */
    public static void cube(VertexConsumer vc, PoseStack pose, float half, float r, float g, float b, float a,
                            float u0, float v0, float u1, float v1) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float h = half;
        float[][] faces = {
                {-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0, 0, 1},
                {h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0, 0, -1},
                {-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1, 0, 0},
                {h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1, 0, 0},
                {-h, h, h, h, h, h, h, h, -h, -h, h, -h, 0, 1, 0},
                {-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0, -1, 0},
        };
        float[][] uv = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
        for (float[] f : faces) {
            for (int i = 0; i < 4; i++) {
                vc.vertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).color(r, g, b, a).uv(uv[i][0], uv[i][1])
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT).normal(n, f[12], f[13], f[14]).endVertex();
            }
        }
    }

    /** Quad vertical (plano XY) centrado, de ancho w y alto h. */
    public static void quad(VertexConsumer vc, PoseStack pose, float x0, float y0, float x1, float y1, float r, float g, float b, float a) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float[][] p = {{x0, y0, 0, 1}, {x1, y0, 1, 1}, {x1, y1, 1, 0}, {x0, y1, 0, 0}};
        for (float[] v : p) {
            vc.vertex(m, v[0], v[1], 0).color(r, g, b, a).uv(v[2], v[3]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(FULL_BRIGHT).normal(n, 0, 0, 1).endVertex();
        }
    }

    /** Cuadrado acostado (plano XZ) de lado 2*r. */
    public static void flat(VertexConsumer vc, PoseStack pose, float r, float y, float cr, float cg, float cb, float a) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float[][] p = {{-r, -r, 0, 0}, {-r, r, 0, 1}, {r, r, 1, 1}, {r, -r, 1, 0}};
        for (float[] v : p) {
            vc.vertex(m, v[0], y, v[1]).color(cr, cg, cb, a).uv(v[2], v[3]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        }
    }

    public static float red(int c) { return ((c >> 16) & 0xFF) / 255.0F; }
    public static float green(int c) { return ((c >> 8) & 0xFF) / 255.0F; }
    public static float blue(int c) { return (c & 0xFF) / 255.0F; }
}
