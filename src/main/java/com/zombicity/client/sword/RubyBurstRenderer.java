package com.zombicity.client.sword;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.entity.RubyBurst;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Random;

/** Explosion de rubi: esquirlas de cristal que salen volando girando y dos anillos de energia que se abren. */
public class RubyBurstRenderer extends EntityRenderer<RubyBurst> {
    public static final ModelLayerLocation SHARD_LAYER = new ModelLayerLocation(new ResourceLocation(ZombiCity.MODID, "ruby_shard"), "main");
    private static final ResourceLocation RING = new ResourceLocation(ZombiCity.MODID, "textures/entity/sword/ruby_ring.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final int SHARDS = 26;
    private final ModelPart shard;

    public RubyBurstRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shard = ctx.bakeLayer(SHARD_LAYER);
        shadowRadius = 0.0F;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("shard", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -3.0F, 3, 3, 6), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(RubyBurst burst, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = burst.tickCount + partialTick;
        float life = age / RubyBurst.LIFE;
        if (life >= 1) return;
        float size = burst.getSize();
        Random rnd = new Random(burst.getId() * 31L);
        VertexConsumer crystal = buffers.getBuffer(RenderType.entityTranslucentEmissive(RubyCrystalRenderer.TEX));
        for (int i = 0; i < SHARDS; i++) {
            double th = rnd.nextDouble() * Math.PI * 2, ph = Math.acos(rnd.nextDouble() * 1.6 - 0.6);
            float speed = (0.18F + rnd.nextFloat() * 0.22F) * size;
            float dx = (float) (Math.sin(ph) * Math.cos(th)), dy = (float) Math.cos(ph), dz = (float) (Math.sin(ph) * Math.sin(th));
            float dist = speed * age * (1.0F - life * 0.45F);
            pose.pushPose();
            pose.translate(dx * dist, dy * dist - 0.015F * age * age, dz * dist);
            pose.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(th) + age * 25));
            pose.mulPose(Axis.XP.rotationDegrees(age * (20 + i * 7)));
            float s = (0.6F + rnd.nextFloat() * 0.7F) * (1.0F - life * 0.7F) * size;
            pose.scale(s, s, s);
            shard.render(pose, crystal, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 0.9F * (1 - life * life));
            pose.popPose();
        }
        // Anillos: uno acostado y otro inclinado
        VertexConsumer ring = buffers.getBuffer(RenderType.entityTranslucentEmissive(RING));
        float r = (0.6F + age * 0.38F) * size;
        float a = (1 - life) * 0.9F;
        ringQuad(pose, ring, r, a, 0);
        ringQuad(pose, ring, r * 0.8F, a * 0.7F, 60);
        ringQuad(pose, ring, r * 0.65F, a * 0.6F, -60);
        super.render(burst, yaw, partialTick, pose, buffers, light);
    }

    private static void ringQuad(PoseStack pose, VertexConsumer vc, float r, float a, float tilt) {
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        put(vc, m, n, -r, -r, 0, 0, a);
        put(vc, m, n, -r, r, 0, 1, a);
        put(vc, m, n, r, r, 1, 1, a);
        put(vc, m, n, r, -r, 1, 0, a);
        pose.popPose();
    }

    private static void put(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float z, float u, float v, float a) {
        vc.vertex(m, x, 0, z).color(1.0F, 1.0F, 1.0F, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT)
                .normal(n, 0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(RubyBurst burst) {
        return RING;
    }
}
