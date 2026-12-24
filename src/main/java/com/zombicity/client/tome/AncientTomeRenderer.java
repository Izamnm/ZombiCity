package com.zombicity.client.tome;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zombicity.ZombiCity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Dibuja el codice en 3D cuando esta en la mano (en el inventario se usa el icono plano).
 * Usa el modelo del libro de la mesa de encantamientos con una textura de cuero viejo.
 */
public class AncientTomeRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ResourceLocation TEXTURE = new ResourceLocation(ZombiCity.MODID, "textures/entity/ancient_tome.png");
    public static final ResourceLocation LORE_TEXTURE = new ResourceLocation(ZombiCity.MODID, "textures/entity/lore_book.png");
    private static AncientTomeRenderer instance, lore;
    private final ResourceLocation texture;
    private BookModel model;

    private AncientTomeRenderer(ResourceLocation texture) {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        this.texture = texture;
    }

    public static AncientTomeRenderer get() {
        if (instance == null) instance = new AncientTomeRenderer(TEXTURE);
        return instance;
    }

    /** La Cronica de la Grieta (libro de lore): el mismo libro con cuero verde. */
    public static AncientTomeRenderer lore() {
        if (lore == null) lore = new AncientTomeRenderer(LORE_TEXTURE);
        return lore;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        if (model == null) model = new BookModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.BOOK));
        float partial = Minecraft.getInstance().getFrameTime();
        boolean firstPerson = context.firstPerson();
        float open = firstPerson || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? TomeClient.openness(partial) : 0.0F;
        float time = TomeClient.time(partial);
        // Las hojas se mueven solas, como si un viento de la grieta las pasara
        float flipA = Mth.clamp((Mth.sin(time * 0.045F) + 1.0F) * 0.5F, 0.0F, 1.0F);
        float flipB = Mth.clamp((Mth.sin(time * 0.045F - 0.9F) + 1.0F) * 0.5F, 0.0F, 1.0F);

        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (firstPerson) {
            // Libro abierto frente a la camara, con la parte de arriba inclinada hacia adelante
            // para que las paginas miren al jugador, como si lo estuviera leyendo
            float o = Math.min(open, 1.0F);
            pose.translate(left ? 0.3F : -0.3F, -0.05F + Mth.sin(time * 0.08F) * 0.01F, -0.15F);
            pose.mulPose(Axis.YP.rotationDegrees(-90.0F + (left ? 12.0F : -12.0F)));
            pose.mulPose(Axis.ZP.rotationDegrees(25.0F + 30.0F * o));
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(30.0F));
        }
        float size = firstPerson ? 0.85F : 1.4F;
        pose.scale(size, size, size);
        model.setupAnim(time, flipA, flipB, open);
        VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(texture));
        model.renderToBuffer(pose, vc, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
    }
}
