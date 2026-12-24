package com.zombicity.client.sword;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.SpectralBlade;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Espada espectral: la Hoja Soberana en 3D, brillando, apuntando hacia donde vuela (deja chispas doradas). */
public class SpectralBladeRenderer extends EntityRenderer<SpectralBlade> {
    private static final ResourceLocation ORB = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/orb.png");
    private final ItemRenderer items;
    private ItemStack stack;

    public SpectralBladeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        items = ctx.getItemRenderer();
        shadowRadius = 0;
    }

    @Override
    public void render(SpectralBlade b, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        if (stack == null) stack = new ItemStack(ModItems.SOVEREIGN_BLADE.get());
        pose.pushPose();
        pose.translate(0, 0.2F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(pt, b.yRotO, b.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, b.xRotO, b.getXRot())));
        // la textura tiene la hoja en diagonal: se endereza para que la punta vaya hacia adelante
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(-45.0F));
        pose.scale(1.8F, 1.8F, 1.8F);
        items.renderStatic(stack, ItemDisplayContext.FIXED, FxDraw.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, b.level(), b.getId());
        pose.popPose();
        super.render(b, yaw, pt, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(SpectralBlade b) {
        return ORB;
    }
}
