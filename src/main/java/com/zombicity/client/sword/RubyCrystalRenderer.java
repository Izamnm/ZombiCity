package com.zombicity.client.sword;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.entity.RubyCrystal;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Cristal de rubi: un prisma girado 45 grados con punta, rodeado de cristales que salen en angulo,
 * semitransparente (se ve al zombi adentro). Crece desde el piso al aparecer y parpadea antes de romperse.
 * Mide 1 bloque de ancho por 2 de alto y se estira al tamano de la presa.
 */
public class RubyCrystalRenderer extends EntityRenderer<RubyCrystal> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(ZombiCity.MODID, "ruby_crystal"), "main");
    public static final ResourceLocation TEX = new ResourceLocation(ZombiCity.MODID, "textures/entity/sword/ruby_crystal.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    private final ModelPart model;

    public RubyCrystalRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        model = ctx.bakeLayer(LAYER);
        shadowRadius = 0.5F;
    }

    /** Y hacia arriba (no se voltea como los mobs). 16 = un bloque. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        float r45 = Mth.PI / 4;
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-5, 0, -5, 10, 28, 10), PartPose.rotation(0, r45, 0));
        root.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 38).addBox(-3.5F, -3.5F, -3.5F, 7, 7, 7),
                PartPose.offsetAndRotation(0, 28, 0, r45, r45, 0));
        // Cristales de alrededor: (angulo, altura, largo, inclinacion)
        float[][] spikes = {{0.3F, 0, 16, 0.45F}, {1.9F, 2, 12, 0.6F}, {3.4F, 0, 18, 0.35F}, {4.6F, 4, 10, 0.7F},
                {5.6F, 1, 14, 0.5F}, {2.6F, 14, 9, 0.9F}, {0.9F, 16, 8, 1.0F}, {5.0F, 18, 7, 0.95F}};
        for (int i = 0; i < spikes.length; i++) {
            float[] s = spikes[i];
            float a = s[0];
            int len = (int) s[2];
            root.addOrReplaceChild("spike_" + i, CubeListBuilder.create().texOffs(40, 0).addBox(-1.5F, 0, -1.5F, 3, len, 3),
                    PartPose.offsetAndRotation(Mth.cos(a) * 4.5F, s[1], Mth.sin(a) * 4.5F,
                            Mth.sin(a) * s[3], a, -Mth.cos(a) * s[3]));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(RubyCrystal crystal, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        LivingEntity target = crystal.getTarget();
        float t = crystal.tickCount + partialTick;
        float bw = target != null ? target.getBbWidth() : 0.6F, bh = target != null ? target.getBbHeight() : 1.95F;
        pose.pushPose();
        if (target != null) {
            // Pegado a la presa (sin el retraso de la red)
            pose.translate(Mth.lerp(partialTick, target.xo, target.getX()) - Mth.lerp(partialTick, crystal.xo, crystal.getX()),
                    Mth.lerp(partialTick, target.yo, target.getY()) - Mth.lerp(partialTick, crystal.yo, crystal.getY()),
                    Mth.lerp(partialTick, target.zo, target.getZ()) - Mth.lerp(partialTick, crystal.zo, crystal.getZ()));
        }
        float grow = Mth.clamp(t / 5.0F, 0.0F, 1.0F);
        grow = 1 - (1 - grow) * (1 - grow);
        float sxz = (bw + 0.35F) / 0.9F, sy = (bh + 0.2F) / 2.0F;
        pose.mulPose(Axis.YP.rotationDegrees(crystal.getId() * 37 % 360));
        pose.scale(sxz * (0.6F + 0.4F * grow), sy * grow, sxz * (0.6F + 0.4F * grow));
        int left = crystal.getLife() - crystal.tickCount;
        float blink = left < 20 ? 0.6F + 0.4F * Mth.sin(t * 1.6F) : 1.0F;
        RenderType type = RenderType.entityTranslucentEmissive(TEX);
        model.render(pose, buffers.getBuffer(type), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 0.55F * blink);
        // Brillo de afuera: un poco mas grande y mas tenue
        pose.scale(1.08F, 1.03F, 1.08F);
        model.render(pose, buffers.getBuffer(type), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 0.6F, 0.7F, 0.18F * blink);
        pose.popPose();
        super.render(crystal, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(RubyCrystal crystal) {
        return TEX;
    }
}
