package com.zombicity.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zombicity.client.GrietaZombieRenderer;
import com.zombicity.entity.ExplosiveZombie;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** El zombi explosivo se hincha y parpadea en blanco antes de explotar (como un creeper). */
public class ExplosiveZombieRenderer extends GrietaZombieRenderer<ExplosiveZombie> {
    public ExplosiveZombieRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, "explosive_zombie");
    }

    @Override
    protected void scale(ExplosiveZombie z, PoseStack pose, float pt) {
        float f = Mth.clamp(z.getSwell(pt), 0.0F, 1.0F);
        float wobble = 1.0F + Mth.sin(f * 100.0F) * f * 0.02F;
        f = f * f * f * f;
        float xz = (1.0F + f * 0.4F) * wobble, y = (1.0F + f * 0.1F) / wobble;
        pose.scale(xz, y, xz);
    }

    @Override
    protected float getWhiteOverlayProgress(ExplosiveZombie z, float pt) {
        float f = z.getSwell(pt);
        return (int) (f * 10.0F) % 2 == 0 ? 0.0F : Mth.clamp(f, 0.5F, 1.0F);
    }
}
