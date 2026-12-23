package com.zombicity.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.boss.SoulPylon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Cristal de almas: un octaedro morado que gira y flota, unido al jefe por un rayo de almas. */
public class SoulPylonRenderer extends EntityRenderer<SoulPylon> {
    private static final ResourceLocation CRYSTAL = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/pylon.png");
    private static final ResourceLocation BEAM = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/beam.png");
    private static final ResourceLocation GLOW = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/orb.png");

    public SoulPylonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.4F;
    }

    @Override
    public void render(SoulPylon p, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = p.tickCount + pt;
        float bob = Mth.sin(t * 0.1F) * 0.15F;
        boolean hurt = p.hurtTime > 0;
        float w = hurt ? 1.0F : 0.0F;
        pose.pushPose();
        pose.translate(0, 0.8F + bob, 0);
        pose.mulPose(Axis.YP.rotationDegrees(t * 3));
        pose.pushPose();
        pose.scale(1.0F, 1.6F, 1.0F);
        pose.mulPose(Axis.XP.rotationDegrees(45));
        pose.mulPose(Axis.ZP.rotationDegrees(35.26F));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(CRYSTAL));
        FxDraw.cube(vc, pose, 0.32F, 0.75F + w * 0.25F, 0.45F + w * 0.55F, 1.0F, 0.95F);
        pose.popPose();
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
        FxDraw.cube(glow, pose, 0.6F + Mth.sin(t * 0.25F) * 0.05F, 0.55F, 0.25F, 1.0F, 0.18F);
        pose.popPose();

        Entity boss = p.getBoss();
        if (boss != null) {
            Vec3 from = new Vec3(Mth.lerp(pt, p.xo, p.getX()), Mth.lerp(pt, p.yo, p.getY()) + 0.8D + bob, Mth.lerp(pt, p.zo, p.getZ()));
            Vec3 to = new Vec3(Mth.lerp(pt, boss.xo, boss.getX()), Mth.lerp(pt, boss.yo, boss.getY()) + boss.getBbHeight() * 0.6D, Mth.lerp(pt, boss.zo, boss.getZ()));
            Vec3 d = to.subtract(from);
            float len = (float) d.length();
            pose.pushPose();
            pose.translate(0, 0.8F + bob, 0);
            pose.mulPose(Axis.YP.rotation((float) Mth.atan2(d.x, d.z)));
            pose.mulPose(Axis.XP.rotation((float) -Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
            VertexConsumer bv = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM));
            Matrix4f m = pose.last().pose();
            Matrix3f n = pose.last().normal();
            float scroll = -t * 0.08F, wd = 0.14F + Mth.sin(t * 0.6F) * 0.03F;
            for (int k = 0; k < 2; k++) {
                float ax = k == 0 ? wd : 0, ay = k == 0 ? 0 : wd;
                beam(bv, m, n, -ax, -ay, 0, scroll, ax, ay, len, scroll + len * 0.5F);
            }
            pose.popPose();
        }
        super.render(p, yaw, pt, pose, buffers, light);
    }

    private static void beam(VertexConsumer vc, Matrix4f m, Matrix3f n, float x0, float y0, float z0, float v0, float x1, float y1, float len, float v1) {
        float[][] pts = {{x0, y0, 0, 0, v0}, {x1, y1, 0, 1, v0}, {x1, y1, len, 1, v1}, {x0, y0, len, 0, v1}};
        for (float[] q : pts) {
            vc.vertex(m, q[0], q[1], q[2]).color(0.7F, 0.4F, 1.0F, 0.8F).uv(q[3], q[4]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(FxDraw.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(SoulPylon p) {
        return CRYSTAL;
    }
}
