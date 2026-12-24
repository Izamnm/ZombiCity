package com.zombicity.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

/**
 * Cielo de La Grieta: fondo rojo, estrellas rojizas y una luna de sangre enorme
 * que da vueltas sin parar alrededor del jugador.
 */
public class GrietaSkyEffects extends DimensionSpecialEffects {
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");
    /** Ticks que tarda la luna en dar una vuelta completa (2 minutos). */
    private static final float MOON_PERIOD = 2400.0F;
    private static final float MOON_SIZE = 34.0F;

    @Nullable
    private VertexBuffer stars;

    public GrietaSkyEffects() {
        super(Float.NaN, true, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor;
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    @Nullable
    @Override
    public float[] getSunriseColor(float timeOfDay, float partialTicks) {
        return null;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, Camera camera,
                             Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        setupFog.run();
        float spin = ((level.getGameTime() % (long) MOON_PERIOD) + partialTick) / MOON_PERIOD * 360.0F;

        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE,
                com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO);

        poseStack.pushPose();
        // Estrellas: giran despacio
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(spin * 0.15F));
        if (stars == null) stars = buildStars();
        boolean corrupt = com.zombicity.network.ClientGrietaState.corruption() > 0;
        if (corrupt) RenderSystem.setShaderColor(0.8F, 0.5F, 1.0F, 0.85F);
        else RenderSystem.setShaderColor(1.0F, 0.45F, 0.4F, 0.8F);
        stars.bind();
        stars.drawWithShader(poseStack.last().pose(), projectionMatrix, GameRenderer.getPositionShader());
        VertexBuffer.unbind();
        poseStack.popPose();

        // Luna de sangre: da una vuelta completa cada MOON_PERIOD ticks
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(20.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(spin));
        Matrix4f m = poseStack.last().pose();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, MOON);
        float u0 = 0.0F, v0 = 0.0F, u1 = 0.25F, v1 = 0.5F; // fase 0 = luna llena
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        for (int pass = 0; pass < 2; pass++) {
            // primera pasada: halo grande y tenue; segunda: la luna
            float size = pass == 0 ? MOON_SIZE * 1.6F : MOON_SIZE;
            // En la Grieta Corrupta la luna es morada
            if (pass == 0) RenderSystem.setShaderColor(corrupt ? 0.4F : 0.6F, 0.05F, corrupt ? 0.65F : 0.05F, 0.5F);
            else if (corrupt) RenderSystem.setShaderColor(0.75F, 0.32F, 1.0F, 1.0F);
            else RenderSystem.setShaderColor(1.0F, 0.22F, 0.18F, 1.0F);
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            bb.vertex(m, -size, -100.0F, size).uv(u1, v1).endVertex();
            bb.vertex(m, size, -100.0F, size).uv(u0, v1).endVertex();
            bb.vertex(m, size, -100.0F, -size).uv(u0, v0).endVertex();
            bb.vertex(m, -size, -100.0F, -size).uv(u1, v0).endVertex();
            BufferUploader.drawWithShader(bb.end());
        }
        poseStack.popPose();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        return true;
    }

    private static VertexBuffer buildStars() {
        RandomSource random = RandomSource.create(6121L);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int i = 0; i < 1200; i++) {
            double x = random.nextFloat() * 2.0F - 1.0F;
            double y = random.nextFloat() * 2.0F - 1.0F;
            double z = random.nextFloat() * 2.0F - 1.0F;
            double size = 0.15F + random.nextFloat() * 0.12F;
            double len = x * x + y * y + z * z;
            if (len < 1.0D && len > 0.01D) {
                len = 1.0D / Math.sqrt(len);
                x *= len; y *= len; z *= len;
                double px = x * 100.0D, py = y * 100.0D, pz = z * 100.0D;
                double yaw = Math.atan2(x, z);
                double sinYaw = Math.sin(yaw), cosYaw = Math.cos(yaw);
                double pitch = Math.atan2(Math.sqrt(x * x + z * z), y);
                double sinPitch = Math.sin(pitch), cosPitch = Math.cos(pitch);
                double roll = random.nextDouble() * Math.PI * 2.0D;
                double sinRoll = Math.sin(roll), cosRoll = Math.cos(roll);
                for (int c = 0; c < 4; c++) {
                    double a = ((c & 2) - 1) * size;
                    double b = ((c + 1 & 2) - 1) * size;
                    double ry = a * cosRoll - b * sinRoll;
                    double rz = b * cosRoll + a * sinRoll;
                    double ty = ry * sinPitch;
                    double tw = -ry * cosPitch;
                    double ox = tw * sinYaw - rz * cosYaw;
                    double oz = rz * sinYaw + tw * cosYaw;
                    bb.vertex(px + ox, py + ty, pz + oz).endVertex();
                }
            }
        }
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(bb.end());
        VertexBuffer.unbind();
        return buffer;
    }
}
