package com.zombicity.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zombicity.ZombiCity;
import com.zombicity.client.GrietaZombieModel;
import com.zombicity.entity.MiniBoss;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Ojos y marcas que brillan de cada minijefe. */
public class MiniBossGlowLayer extends RenderLayer<MiniBoss, GrietaZombieModel<MiniBoss>> {
    private static final RenderType[] TYPES = new RenderType[MiniBoss.Variant.values().length];

    static {
        for (MiniBoss.Variant v : MiniBoss.Variant.values()) {
            TYPES[v.ordinal()] = RenderType.eyes(new ResourceLocation(ZombiCity.MODID, "textures/entity/miniboss_" + v.id + "_glow.png"));
        }
    }

    public MiniBossGlowLayer(RenderLayerParent<MiniBoss, GrietaZombieModel<MiniBoss>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, MiniBoss boss, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        VertexConsumer vc = buffers.getBuffer(TYPES[boss.variant().ordinal()]);
        getParentModel().renderToBuffer(pose, vc, 15728640, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
