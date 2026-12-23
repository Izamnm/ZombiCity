package com.zombicity.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.GrietaZombieModel;
import com.zombicity.entity.Caster;
import com.zombicity.entity.SnowyZombie;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Zombie;

/**
 * Efectos 3D pegados a los zombis especiales:
 * - Los que conjuran (nigromante, momia): un orbe de energia que gira en cada mano mientras lanzan el hechizo.
 * - El zombi nevado: tres esquirlas de hielo que flotan dando vueltas a su alrededor.
 */
public class ZombieFxLayer<T extends Zombie> extends RenderLayer<T, GrietaZombieModel<T>> {
    private static final ResourceLocation ORB = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/orb.png");
    private static final ResourceLocation ICE = new ResourceLocation(ZombiCity.MODID, "textures/entity/spell/ice_core.png");

    public ZombieFxLayer(RenderLayerParent<T, GrietaZombieModel<T>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T zombie, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (zombie.isInvisible()) return;
        if (zombie instanceof Caster caster && caster.isCasting()) {
            int c = caster.spellColor();
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(ORB));
            handOrb(pose, vc, getParentModel().rightArm, ageInTicks, c, 1);
            handOrb(pose, vc, getParentModel().leftArm, ageInTicks, c, -1);
        }
        if (zombie instanceof SnowyZombie) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(ICE));
            for (int i = 0; i < 3; i++) {
                float a = ageInTicks * 0.08F + i * Mth.TWO_PI / 3;
                pose.pushPose();
                pose.translate(Mth.cos(a) * 0.65F, 0.35F + Mth.sin(ageInTicks * 0.1F + i * 2) * 0.12F, Mth.sin(a) * 0.65F);
                pose.mulPose(Axis.YP.rotation(-a));
                pose.mulPose(Axis.ZP.rotationDegrees(25));
                pose.scale(0.6F, 2.0F, 0.6F);
                FxDraw.cube(vc, pose, 0.06F, 0.85F, 0.95F, 1.0F, 0.8F);
                pose.popPose();
            }
        }
    }

    private static void handOrb(PoseStack pose, VertexConsumer vc, ModelPart arm, float t, int color, int side) {
        float r = FxDraw.red(color), g = FxDraw.green(color), b = FxDraw.blue(color);
        pose.pushPose();
        arm.translateAndRotate(pose);
        // La mano esta 10 pixeles abajo del hombro (el brazo esta levantado, asi que queda arriba)
        pose.translate(side * 0.06F, 0.72F, 0.0F);
        pose.mulPose(Axis.YP.rotation(t * 0.3F * side));
        pose.mulPose(Axis.XP.rotation(t * 0.21F));
        FxDraw.cube(vc, pose, 0.07F, Math.min(1, r + 0.4F), Math.min(1, g + 0.4F), Math.min(1, b + 0.4F), 1.0F);
        float pulse = 0.13F + Mth.sin(t * 0.7F) * 0.025F;
        pose.mulPose(Axis.ZP.rotation(0.785F));
        FxDraw.cube(vc, pose, pulse, r, g, b, 0.45F);
        FxDraw.cube(vc, pose, pulse * 1.6F, r, g, b, 0.18F);
        pose.popPose();
    }
}
