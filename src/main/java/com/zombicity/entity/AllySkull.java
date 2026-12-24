package com.zombicity.entity;

import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Calavera de un wither aliado: atraviesa jugadores y aliados, marchita a los monstruos y no explota. */
public class AllySkull extends WitherSkull {
    public static final float DAMAGE = 7.0F;

    public AllySkull(EntityType<? extends AllySkull> type, Level level) {
        super(type, level);
    }

    public void setup(LivingEntity shooter, double x, double y, double z, double dx, double dy, double dz) {
        setOwner(shooter);
        moveTo(x, y, z, getYRot(), getXRot());
        reapplyPosition();
        Vec3 dir = new Vec3(dx, dy, dz).normalize();
        xPower = dir.x * 0.12D;
        yPower = dir.y * 0.12D;
        zPower = dir.z * 0.12D;
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        Entity owner = getOwner();
        Entity master = owner instanceof AllyWither w ? w.getOwner() : null;
        return super.canHitEntity(e) && RiftSwordItem.isFoe(e, master);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (level().isClientSide) return;
        Entity e = result.getEntity();
        Entity owner = getOwner();
        if (!(e instanceof LivingEntity living)) return;
        living.hurt(damageSources().witherSkull(this, owner), DAMAGE);
        living.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1), owner);
    }

    @Override
    protected void onHit(HitResult result) {
        if (result.getType() == HitResult.Type.ENTITY) onHitEntity((EntityHitResult) result);
        if (level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.SMOKE, getX(), getY(), getZ(), 8, 0.15D, 0.15D, 0.15D, 0.02D);
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 4, 0.1D, 0.1D, 0.1D, 0.02D);
            discard();
        }
    }
}
