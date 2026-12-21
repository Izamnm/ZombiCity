package com.zombicity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.magic.SpellBolt;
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

/**
 * Modelos 3D de los hechizos de las runas (brillan en la oscuridad):
 * - Bola de fuego: nucleo incandescente, dos capas que giran, aura de llamas y una cola.
 * - Hielo: un cristal alargado con punta y esquirlas, que gira sobre si mismo.
 */
public class SpellBoltRenderer extends EntityRenderer<SpellBolt> {
    public static final ModelLayerLocation FIRE_LAYER = new ModelLayerLocation(new ResourceLocation(ZombiCity.MODID, "spell_fire"), "main");
    public static final ModelLayerLocation ICE_LAYER = new ModelLayerLocation(new ResourceLocation(ZombiCity.MODID, "spell_ice"), "main");
    private static final ResourceLocation FIRE_CORE = tex("fire_core"), FIRE_SHELL = tex("fire_shell"), FIRE_AURA = tex("fire_aura");
    private static final ResourceLocation ICE_CORE = tex("ice_core"), ICE_AURA = tex("ice_aura");
    private static final int FULL_BRIGHT = 0xF000F0;

    private final ModelPart fire;
    private final ModelPart ice;

    public SpellBoltRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.fire = ctx.bakeLayer(FIRE_LAYER);
        this.ice = ctx.bakeLayer(ICE_LAYER);
        this.shadowRadius = 0.0F;
    }

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(ZombiCity.MODID, "textures/entity/spell/" + name + ".png");
    }

    public static LayerDefinition createFireLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -2.0F, -2.0F, 4, 4, 4), PartPose.ZERO);
        root.addOrReplaceChild("shell_a", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6, 6, 6), PartPose.ZERO);
        root.addOrReplaceChild("shell_b", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6, 6, 6),
                PartPose.rotation(0.785F, 0.785F, 0.0F));
        root.addOrReplaceChild("aura", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -4.5F, -4.5F, 9, 9, 9), PartPose.ZERO);
        // Cola hacia atras (-Z), cada vez mas chica
        root.addOrReplaceChild("trail_1", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -2.0F, -2.0F, 4, 4, 4), PartPose.offset(0, 0, -5.0F));
        root.addOrReplaceChild("trail_2", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3), PartPose.offset(0, 0, -8.5F));
        root.addOrReplaceChild("trail_3", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -1.0F, -1.0F, 2, 2, 2), PartPose.offset(0, 0, -11.5F));
        return LayerDefinition.create(mesh, 32, 32);
    }

    public static LayerDefinition createIceLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition spin = root.addOrReplaceChild("spin", CubeListBuilder.create(), PartPose.ZERO);
        // Cristal principal (seccion de rombo) y su punta
        spin.addOrReplaceChild("crystal", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -6.0F, 3, 3, 10),
                PartPose.rotation(0.0F, 0.0F, 0.785F));
        spin.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -1.0F, 4.0F, 2, 2, 3),
                PartPose.rotation(0.0F, 0.0F, 0.785F));
        // Esquirlas que salen hacia atras
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI;
            spin.addOrReplaceChild("shard_" + i, CubeListBuilder.create().texOffs(0, 16).addBox(-0.5F, -0.5F, -5.0F, 1, 1, 5),
                    PartPose.offsetAndRotation(Mth.cos(a) * 1.6F, Mth.sin(a) * 1.6F, -1.0F, -Mth.sin(a) * 0.45F, Mth.cos(a) * 0.45F, 0.0F));
        }
        root.addOrReplaceChild("aura", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -4.0F, 6, 6, 8), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void render(SpellBolt bolt, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.0D, bolt.getBbHeight() / 2.0F, 0.0D);
        // El modelo apunta a +Z: se gira hacia donde vuela
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, bolt.yRotO, bolt.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTick, bolt.xRotO, bolt.getXRot())));
        float t = bolt.tickCount + partialTick;
        if (bolt.isIce()) renderIce(t, pose, buffers);
        else renderFire(t, pose, buffers);
        pose.popPose();
        super.render(bolt, entityYaw, partialTick, pose, buffers, light);
    }

    private void renderFire(float t, PoseStack pose, MultiBufferSource buffers) {
        ModelPart core = fire.getChild("core"), a = fire.getChild("shell_a"), b = fire.getChild("shell_b"), aura = fire.getChild("aura");
        a.xRot = t * 0.31F;
        a.yRot = t * 0.23F;
        b.yRot = -t * 0.27F;
        b.zRot = t * 0.19F;
        aura.xRot = -t * 0.11F;
        aura.zRot = t * 0.13F;
        float pulse = 1.0F + Mth.sin(t * 0.9F) * 0.08F;
        float flicker = 0.85F + Mth.sin(t * 2.3F) * 0.15F;
        draw(core, pose, buffers, FIRE_CORE, 1.0F);
        pose.pushPose();
        pose.scale(pulse, pulse, pulse);
        draw(a, pose, buffers, FIRE_SHELL, 0.85F);
        draw(b, pose, buffers, FIRE_SHELL, 0.85F);
        draw(aura, pose, buffers, FIRE_AURA, 0.45F * flicker);
        pose.popPose();
        draw(fire.getChild("trail_1"), pose, buffers, FIRE_SHELL, 0.7F);
        draw(fire.getChild("trail_2"), pose, buffers, FIRE_AURA, 0.55F);
        draw(fire.getChild("trail_3"), pose, buffers, FIRE_AURA, 0.35F);
    }

    private void renderIce(float t, PoseStack pose, MultiBufferSource buffers) {
        ModelPart spin = ice.getChild("spin");
        spin.zRot = t * 0.35F;
        ModelPart aura = ice.getChild("aura");
        aura.zRot = -t * 0.2F;
        draw(spin, pose, buffers, ICE_CORE, 0.95F);
        float pulse = 0.35F + Mth.sin(t * 0.7F) * 0.1F;
        draw(aura, pose, buffers, ICE_AURA, pulse);
    }

    private static void draw(ModelPart part, PoseStack pose, MultiBufferSource buffers, ResourceLocation texture, float alpha) {
        part.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(texture)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                1.0F, 1.0F, 1.0F, alpha);
    }

    @Override
    public ResourceLocation getTextureLocation(SpellBolt bolt) {
        return bolt.isIce() ? ICE_CORE : FIRE_CORE;
    }
}
