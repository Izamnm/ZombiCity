package com.zombicity.client.sword;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.SpellBoltRenderer;
import com.zombicity.entity.LifeOrb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Orbe de vida: nucleo rosa brillante, dos capas carmesi que giran, un aura que late y una cola de sangre. */
public class LifeOrbRenderer extends EntityRenderer<LifeOrb> {
    private static final ResourceLocation CORE = tex("life_core"), SHELL = tex("life_shell"), AURA = tex("life_aura");
    private static final int FULL_BRIGHT = 0xF000F0;
    private final ModelPart model;

    public LifeOrbRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        model = ctx.bakeLayer(SpellBoltRenderer.FIRE_LAYER);
        shadowRadius = 0.0F;
    }

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(ZombiCity.MODID, "textures/entity/sword/" + name + ".png");
    }

    @Override
    public void render(LifeOrb orb, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = orb.tickCount + partialTick;
        pose.pushPose();
        pose.translate(0.0D, orb.getBbHeight() / 2.0F, 0.0D);
        // La cola apunta hacia atras del vuelo
        Vec3 v = orb.getDeltaMovement();
        if (v.lengthSqr() > 1.0E-4) {
            float ry = (float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG);
            float rx = (float) (Mth.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)) * Mth.RAD_TO_DEG);
            pose.mulPose(Axis.YP.rotationDegrees(ry));
            pose.mulPose(Axis.XP.rotationDegrees(-rx));
        }
        float s = 0.8F + Mth.sin(t * 0.6F) * 0.1F;
        pose.scale(s, s, s);
        ModelPart core = model.getChild("core"), a = model.getChild("shell_a"), b = model.getChild("shell_b"), aura = model.getChild("aura");
        a.xRot = t * 0.4F;
        a.yRot = t * 0.3F;
        b.yRot = -t * 0.35F;
        b.zRot = t * 0.25F;
        aura.xRot = -t * 0.15F;
        aura.zRot = t * 0.18F;
        float beat = 0.35F + 0.2F * Math.max(0, Mth.sin(t * 0.8F));
        draw(core, pose, buffers, CORE, 1.0F);
        draw(a, pose, buffers, SHELL, 0.85F);
        draw(b, pose, buffers, SHELL, 0.85F);
        draw(aura, pose, buffers, AURA, beat);
        draw(model.getChild("trail_1"), pose, buffers, SHELL, 0.7F);
        draw(model.getChild("trail_2"), pose, buffers, AURA, 0.55F);
        draw(model.getChild("trail_3"), pose, buffers, AURA, 0.35F);
        pose.popPose();
        super.render(orb, yaw, partialTick, pose, buffers, light);
    }

    private static void draw(ModelPart part, PoseStack pose, MultiBufferSource buffers, ResourceLocation texture, float alpha) {
        part.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(texture)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                1.0F, 1.0F, 1.0F, alpha);
    }

    @Override
    public ResourceLocation getTextureLocation(LifeOrb orb) {
        return CORE;
    }
}
