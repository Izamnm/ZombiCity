package com.zombicity.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import com.zombicity.client.fx.FxDraw;
import com.zombicity.entity.boss.CelestialBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bloques celestes en 3D:
 * - Lava: un cubo de lava de verdad (la textura animada), con un halo naranja; al caer, un charco que burbujea.
 * - Piedra: un pedrusco hecho de tres bloques que gira.
 * - Luna: una esfera de crateres palida con halo azul.
 * - Sol: una esfera de fuego con rayos que giran y un resplandor que late.
 */
public class CelestialBlockRenderer extends EntityRenderer<CelestialBlock> {
    private static final ResourceLocation MOON = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/moon.png");
    private static final ResourceLocation SUN = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/sun.png");
    private static final ResourceLocation RAY = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/sun_ray.png");
    private static final ResourceLocation GLOW = new ResourceLocation(ZombiCity.MODID, "textures/entity/fx/orb.png");
    private static final BlockState[] ROCK = {Blocks.COBBLESTONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.STONE.defaultBlockState()};
    private final BlockRenderDispatcher blocks;

    public CelestialBlockRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        blocks = ctx.getBlockRenderDispatcher();
        shadowRadius = 0.5F;
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation(name));
    }

    @Override
    public void render(CelestialBlock e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = e.tickCount + pt;
        float s = e.getSize();
        if (e.getState() == CelestialBlock.POOL) {
            renderPool(e, t, s, pose, buffers);
            return;
        }
        pose.pushPose();
        pose.translate(0, 0.5F * s, 0);
        switch (e.getKind()) {
            case LAVA -> {
                pose.mulPose(Axis.YP.rotationDegrees(t * 7));
                pose.mulPose(Axis.XP.rotationDegrees(t * 5));
                TextureAtlasSprite lava = sprite("block/lava_still");
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS));
                FxDraw.cube(vc, pose, 0.5F * s, 1, 1, 1, 1, lava.getU0(), lava.getV0(), lava.getU1(), lava.getV1());
                VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
                FxDraw.cube(glow, pose, 0.68F * s, 1.0F, 0.45F, 0.05F, 0.3F);
            }
            case STONE -> {
                pose.mulPose(Axis.YP.rotationDegrees(t * 9));
                pose.mulPose(Axis.ZP.rotationDegrees(t * 6));
                pose.scale(s, s, s);
                rock(pose, buffers, light, 0, 0, 0, 1.0F, ROCK[0]);
                rock(pose, buffers, light, 0.45F, 0.3F, 0.1F, 0.65F, ROCK[1]);
                rock(pose, buffers, light, -0.35F, -0.35F, 0.3F, 0.55F, ROCK[2]);
                rock(pose, buffers, light, 0.1F, -0.2F, -0.5F, 0.5F, ROCK[1]);
            }
            case MOON -> {
                pose.mulPose(Axis.YP.rotationDegrees(t * 2));
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(MOON));
                sphere(vc, pose, 0.7F * s, 0.92F, 0.95F, 1.0F, 1.0F);
                VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
                float pulse = 1.0F + Mth.sin(t * 0.3F) * 0.05F;
                FxDraw.cube(glow, pose, 0.95F * s * pulse, 0.55F, 0.7F, 1.0F, 0.22F);
                FxDraw.cube(glow, pose, 1.2F * s * pulse, 0.45F, 0.6F, 1.0F, 0.1F);
            }
            case SUN -> {
                // Rayos mirando siempre a la camara
                pose.pushPose();
                pose.mulPose(entityRenderDispatcher.cameraOrientation());
                VertexConsumer rays = buffers.getBuffer(RenderType.entityTranslucentEmissive(RAY));
                for (int i = 0; i < 12; i++) {
                    pose.pushPose();
                    pose.mulPose(Axis.ZP.rotationDegrees(i * 30 + t * 2.5F));
                    float len = (1.5F + 0.35F * Mth.sin(t * 0.4F + i * 1.7F)) * s;
                    FxDraw.quad(rays, pose, -0.18F * s, 0.5F * s, 0.18F * s, len, 1.0F, 0.75F, 0.2F, 0.8F);
                    pose.popPose();
                }
                pose.popPose();
                pose.mulPose(Axis.YP.rotationDegrees(t * 4));
                pose.mulPose(Axis.XP.rotationDegrees(t * 3));
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(SUN));
                sphere(vc, pose, 0.8F * s, 1.0F, 0.95F, 0.8F, 1.0F);
                VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
                float pulse = 1.0F + Mth.sin(t * 0.5F) * 0.08F;
                FxDraw.cube(glow, pose, 1.05F * s * pulse, 1.0F, 0.6F, 0.1F, 0.3F);
                FxDraw.cube(glow, pose, 1.35F * s * pulse, 1.0F, 0.35F, 0.05F, 0.14F);
            }
        }
        pose.popPose();
        super.render(e, yaw, pt, pose, buffers, light);
    }

    /** Tres cubos girados se ven casi como una esfera. */
    private static void sphere(VertexConsumer vc, PoseStack pose, float r, float cr, float cg, float cb, float a) {
        FxDraw.cube(vc, pose, r, cr, cg, cb, a);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(45));
        FxDraw.cube(vc, pose, r * 0.97F, cr, cg, cb, a);
        pose.mulPose(Axis.XP.rotationDegrees(45));
        FxDraw.cube(vc, pose, r * 0.95F, cr, cg, cb, a);
        pose.popPose();
    }

    private void rock(PoseStack pose, MultiBufferSource buffers, int light, float x, float y, float z, float size, BlockState state) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(size, size, size);
        pose.translate(-0.5F, -0.5F, -0.5F);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private void renderPool(CelestialBlock e, float t, float s, PoseStack pose, MultiBufferSource buffers) {
        float age = e.getStateAge();
        float a = Mth.clamp((CelestialBlock.POOL_TICKS - age) / 20.0F, 0.0F, 1.0F);
        float grow = Mth.clamp(age / 6.0F + 0.4F, 0.0F, 1.0F);
        TextureAtlasSprite lava = sprite("block/lava_still");
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS));
        pose.pushPose();
        float r = 2.0F * s * grow;
        // Charco: varios cuadros de lava girados, para que el borde no sea cuadrado
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 30));
            pose.scale(r, 0.05F, r);
            FxDraw.cube(vc, pose, 0.5F, 1, 1, 1, a, lava.getU0(), lava.getV0(), lava.getU1(), lava.getV1());
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(CelestialBlock e) {
        return MOON;
    }
}
