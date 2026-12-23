package com.zombicity.client.sword;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.entity.FlameWave;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Onda de llamas: tres cortinas de fuego en forma de media luna (la de adelante amarilla, la de atras roja)
 * que se abren mientras avanzan. Las llamas suben y bajan y la textura se desliza para que parezcan vivas.
 */
public class FlameWaveRenderer extends EntityRenderer<FlameWave> {
    private static final ResourceLocation TEX = new ResourceLocation(ZombiCity.MODID, "textures/entity/sword/flame_wave.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final int SEGMENTS = 18;
    // adelante/atras, alto, ancho, alfa, r, g, b
    private static final float[][] LAYERS = {
            {-0.35F, 2.3F, 1.08F, 0.55F, 1.0F, 0.45F, 0.3F},
            {0.0F, 1.7F, 1.0F, 0.85F, 1.0F, 0.8F, 0.55F},
            {0.3F, 1.1F, 0.86F, 1.0F, 1.0F, 1.0F, 0.85F},
    };

    public FlameWaveRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(FlameWave wave, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = wave.tickCount + partialTick;
        float w = FlameWave.halfWidth(age);
        float fade = Mth.clamp(Math.min(0.4F + age * 0.3F, (FlameWave.LIFE + 1 - age) / 6.0F), 0.0F, 1.0F);
        if (fade <= 0) return;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-wave.getYRot()));
        Matrix4f mat = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEX));
        for (int l = 0; l < LAYERS.length; l++) {
            float[] L = LAYERS[l];
            float scroll = age * 0.07F * (l + 1);
            for (int i = 0; i < SEGMENTS; i++) {
                float t0 = -1 + 2.0F * i / SEGMENTS, t1 = -1 + 2.0F * (i + 1) / SEGMENTS;
                vertexPair(vc, mat, normal, L, t0, w, age, l, scroll, fade, true);
                vertexPair(vc, mat, normal, L, t1, w, age, l, scroll, fade, false);
            }
        }
        pose.popPose();
        super.render(wave, yaw, partialTick, pose, buffers, light);
    }

    /** Dos vertices (arriba y abajo) de la cortina en la posicion t (-1 izquierda, 1 derecha). */
    private static void vertexPair(VertexConsumer vc, Matrix4f mat, Matrix3f normal, float[] L, float t, float w, float age,
                                   int layer, float scroll, float fade, boolean first) {
        float x = t * w * L[2];
        float z = L[0] - t * t * w * 0.38F;
        float flicker = 0.82F + 0.18F * Mth.sin(age * 0.9F + t * 5.0F + layer * 1.7F);
        float h = L[1] * (1.0F - 0.6F * t * t) * flicker * (0.75F + 0.25F * Math.min(1.0F, age / 4.0F));
        float edge = 1.0F - Math.max(0, Math.abs(t) - 0.75F) * 4.0F;
        float a = L[3] * fade * Mth.clamp(edge, 0.0F, 1.0F);
        float u = (t + 1) * w * 0.35F + scroll;
        // Orden: abajo-izq, arriba-izq, arriba-der, abajo-der (un quad por par de llamadas)
        if (first) {
            put(vc, mat, normal, x, 0.0F, z, u, 1.0F, L, a);
            put(vc, mat, normal, x, h, z, u, 0.0F, L, a);
        } else {
            put(vc, mat, normal, x, h, z, u, 0.0F, L, a);
            put(vc, mat, normal, x, 0.0F, z, u, 1.0F, L, a);
        }
    }

    private static void put(VertexConsumer vc, Matrix4f mat, Matrix3f normal, float x, float y, float z, float u, float v, float[] L, float a) {
        vc.vertex(mat, x, y, z).color(L[4], L[5], L[6], a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(FULL_BRIGHT).normal(normal, 0.0F, 1.0F, 0.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(FlameWave wave) {
        return TEX;
    }
}
