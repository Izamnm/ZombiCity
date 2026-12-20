package com.zombicity.client;

import com.zombicity.entity.NecromancerZombie;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Zombie;

/** Modelo de jugador (para usar skins de 64x64 con capas) con los brazos de zombi. */
public class GrietaZombieModel<T extends Zombie> extends PlayerModel<T> {
    public GrietaZombieModel(ModelPart root) {
        super(root, false);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (entity instanceof NecromancerZombie necro && necro.isCasting()) {
            // Brazos arriba mientras invoca (como los conjuradores)
            float wave = Mth.cos(ageInTicks * 0.6662F) * 0.25F;
            rightArm.xRot = wave;
            leftArm.xRot = wave;
            rightArm.yRot = 0.0F;
            leftArm.yRot = 0.0F;
            rightArm.zRot = 2.3561945F;
            leftArm.zRot = -2.3561945F;
        } else {
            AnimationUtils.animateZombieArms(leftArm, rightArm, entity.isAggressive(), attackTime, ageInTicks);
        }
        leftSleeve.copyFrom(leftArm);
        rightSleeve.copyFrom(rightArm);
    }
}
