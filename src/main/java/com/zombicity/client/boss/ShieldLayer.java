package com.zombicity.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.GrietaZombieModel;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.boss.ArchNecroBoss;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Burbuja de almas alrededor del Archinigromante mientras sus cristales siguen vivos. */
public class ShieldLayer extends RenderLayer<ArchNecroBoss, GrietaZombieModel<ArchNecroBoss>> {
    private static final ResourceLocation TEX = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/shield.png");

    public ShieldLayer(RenderLayerParent<ArchNecroBoss, GrietaZombieModel<ArchNecroBoss>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, ArchNecroBoss boss, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float netHeadYaw, float headPitch) {
        if (!boss.isShielded()) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEX));
        float a = 0.28F + Mth.sin(age * 0.15F) * 0.06F;
        pose.pushPose();
        pose.translate(0, 0.45F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(age * 2.0F));
        FxDraw.cube(vc, pose, 1.05F, 0.65F, 0.35F, 1.0F, a);
        pose.mulPose(Axis.XP.rotationDegrees(45));
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        FxDraw.cube(vc, pose, 1.0F, 0.55F, 0.25F, 1.0F, a * 0.8F);
        pose.popPose();
    }
}
