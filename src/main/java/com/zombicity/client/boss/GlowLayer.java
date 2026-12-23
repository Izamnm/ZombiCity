package com.zombicity.client.boss;

import com.zombicity.ZombiCity;
import com.zombicity.client.GrietaZombieModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

/** Partes que brillan en la oscuridad (la sonrisa de la Sombra, las grietas de lava del Coloso, ojos...). */
public class GlowLayer<T extends Zombie> extends EyesLayer<T, GrietaZombieModel<T>> {
    private final RenderType type;

    public GlowLayer(RenderLayerParent<T, GrietaZombieModel<T>> parent, String texture) {
        super(parent);
        type = RenderType.eyes(new ResourceLocation(ZombiCity.MODID, "textures/entity/" + texture + ".png"));
    }

    @Override
    public RenderType renderType() {
        return type;
    }
}
