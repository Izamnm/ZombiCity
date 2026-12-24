package com.zombicity.magic;

import com.zombicity.entity.RuneCircle;
import com.zombicity.entity.SkillFx;
import com.zombicity.entity.boss.GrietaBoss;
import com.zombicity.entity.boss.Shockwave;
import com.zombicity.skill.ServerTasks;
import com.zombicity.skill.SkillCasts;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/** Las 5 runas nuevas: Rayo, Picos de Tierra, Vortice, Barrera y Meteoro. */
public final class RuneSpells {
    public static final float LIGHTNING_DAMAGE = 12.0F, SPIKE_DAMAGE = 9.0F, VORTEX_DAMAGE = 3.0F, METEOR_DAMAGE = 20.0F;
    public static final int VORTEX_TICKS = 80, BARRIER_TICKS = 160, METEOR_FALL = 20;
    public static final int LIGHTNING_COLOR = 0xFFE45A, EARTH_COLOR = 0xA0703A, VORTEX_COLOR = 0x9B30FF, BARRIER_COLOR = 0x3F86FF, METEOR_COLOR = 0xFF6A1A;

    private RuneSpells() {}

    /** Punto del piso al que mira el jugador (hasta {@code range} bloques). */
    public static Vec3 aimPoint(ServerLevel level, Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 p = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation().subtract(player.getLookAngle().scale(0.3D));
        return ground(level, p);
    }

    /** Baja el punto hasta pisar algo (como mucho 6 bloques). */
    public static Vec3 ground(ServerLevel level, Vec3 p) {
        BlockPos pos = BlockPos.containing(p);
        for (int i = 0; i < 6; i++) {
            if (!level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) return new Vec3(p.x, pos.getY(), p.z);
            pos = pos.below();
        }
        return p;
    }

    // ------------------------------------------------------------------ Rayo

    public static boolean lightning(ServerLevel level, Player player) {
        Vec3 aim = aimPoint(level, player, 16);
        List<LivingEntity> targets = SkillCasts.foes(level, player, player.position(), 14).stream()
                .sorted(Comparator.comparingDouble(e -> e.distanceToSqr(aim))).limit(5).toList();
        if (targets.isEmpty()) {
            player.displayClientMessage(Component.translatable("zombicity.rune.no_target").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity e = targets.get(i);
            ServerTasks.later(1 + i * 3, () -> {
                if (!e.isAlive()) return;
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(e.getX(), e.getY(), e.getZ());
                    bolt.setVisualOnly(true); // no quema la torre
                    level.addFreshEntity(bolt);
                }
                SkillCasts.hit(e, level.damageSources().indirectMagic(player, player), LIGHTNING_DAMAGE);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3));
                com.zombicity.fx.Particles.send(level, ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY(1.0D), e.getZ(), 25, 0.3D, 0.6D, 0.3D, 0.3D);
            });
        }
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.0F, 1.2F);
        return true;
    }

    // ------------------------------------------------------------------ Picos de Tierra

    public static boolean earth(ServerLevel level, Player player) {
        Vec3 dir = player.getLookAngle().multiply(1, 0, 1);
        if (dir.lengthSqr() < 1.0E-4) dir = Vec3.directionFromRotation(0, player.getYRot());
        dir = dir.normalize();
        Vec3 start = player.position();
        for (int i = 1; i <= 8; i++) {
            // el primero sale a 2.5 bloques: pegado a la cara tapaba la vista
            Vec3 at = ground(level, start.add(dir.scale(1.1D + i * 1.4D)).add(0, 1.0D, 0));
            ServerTasks.later(i * 2, () -> {
                SkillFx.spawn(level, SkillFx.SPIKE, at.x, at.y, at.z, 1.0F, EARTH_COLOR, 26);
                com.zombicity.fx.Particles.send(level, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                        level.getBlockState(BlockPos.containing(at).below())), at.x, at.y + 0.2D, at.z, 18, 0.4D, 0.2D, 0.4D, 0.2D);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.PLAYERS, 1.0F, 0.7F);
                for (LivingEntity e : SkillCasts.foes(level, player, at, 1.6D)) {
                    SkillCasts.hit(e, level.damageSources().indirectMagic(player, player), SPIKE_DAMAGE);
                    if (!(e instanceof GrietaBoss)) {
                        e.setDeltaMovement(e.getDeltaMovement().x, 0.9D, e.getDeltaMovement().z);
                        e.hurtMarked = true;
                    }
                }
            });
        }
        level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.6F, 1.5F);
        return true;
    }

    // ------------------------------------------------------------------ Vortice

    public static boolean vortex(ServerLevel level, Player player) {
        Vec3 c = aimPoint(level, player, 14);
        SkillFx.spawn(level, SkillFx.VORTEX, c.x, c.y + 1.2D, c.z, 5.0F, VORTEX_COLOR, VORTEX_TICKS).onServerTick(fx -> {
            Vec3 at = fx.position();
            for (LivingEntity e : SkillCasts.foes(level, player, at, 7.0D)) {
                if (!(e instanceof GrietaBoss)) {
                    Vec3 pull = at.subtract(e.position()).normalize().scale(0.13D);
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.7D).add(pull));
                    e.hurtMarked = true;
                }
                if (fx.tickCount % 10 == 0) SkillCasts.hit(e, level.damageSources().indirectMagic(player, player), VORTEX_DAMAGE);
            }
            if (fx.tickCount % 4 == 0) com.zombicity.fx.Particles.send(level, ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 10, 2.5D, 1.0D, 2.5D, 0.05D);
            if (fx.tickCount % 20 == 0) level.playSound(null, at.x, at.y, at.z, SoundEvents.PORTAL_AMBIENT, SoundSource.PLAYERS, 0.6F, 1.8F);
            if (fx.tickCount == VORTEX_TICKS) {
                // se cierra con una implosion
                for (LivingEntity e : SkillCasts.foes(level, player, at, 4.0D)) {
                    SkillCasts.hit(e, level.damageSources().indirectMagic(player, player), 8.0F);
                }
                Shockwave.visual(level, at.subtract(0, 1.2D, 0), 4.5F, VORTEX_COLOR, 0);
                com.zombicity.fx.Particles.send(level, ParticleTypes.PORTAL, at.x, at.y, at.z, 80, 0.5D, 0.5D, 0.5D, 1.5D);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8F, 1.6F);
            }
        });
        level.playSound(null, c.x, c.y, c.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.5F, 2.0F);
        return true;
    }

    // ------------------------------------------------------------------ Barrera

    public static boolean barrier(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, BARRIER_TICKS, 3, false, false, true));
        SkillFx.spawn(level, SkillFx.SPHERE, player.getX(), player.getY(), player.getZ(), 1.7F, BARRIER_COLOR, BARRIER_TICKS)
                .follow(player).onServerTick(fx -> {
                    if (!player.isAlive() || player.level() != level) {
                        fx.discard();
                        return;
                    }
                    fx.setPos(player.getX(), player.getY(), player.getZ());
                    Vec3 at = player.position().add(0, 0.9D, 0);
                    for (LivingEntity e : SkillCasts.foes(level, player, at, 2.6D)) SkillCasts.knock(e, at, 0.5D, 0.15D);
                    // rompe flechas y proyectiles enemigos que entran
                    for (Projectile pr : level.getEntitiesOfClass(Projectile.class, new AABB(at, at).inflate(2.4D),
                            pr -> !(pr.getOwner() instanceof Player) && !(pr.getOwner() instanceof com.zombicity.entity.Ally))) {
                        com.zombicity.fx.Particles.send(level, ParticleTypes.ELECTRIC_SPARK, pr.getX(), pr.getY(), pr.getZ(), 8, 0.1D, 0.1D, 0.1D, 0.2D);
                        pr.discard();
                    }
                });
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.6F);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    // ------------------------------------------------------------------ Meteoro

    public static boolean meteor(ServerLevel level, Player player) {
        Vec3 c = aimPoint(level, player, 24);
        Vec3 from = new Vec3(-5, 18, -5);
        SkillFx.spawn(level, SkillFx.METEOR, c.x, c.y, c.z, 1.0F, METEOR_COLOR, METEOR_FALL).delta(from);
        RuneCircle.spawn(level, c.x, c.y, c.z, 3.5F, 0xFF3A1A, METEOR_FALL + 4);
        level.playSound(null, c.x, c.y + 10, c.z, SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 1.0F, 0.5F);
        ServerTasks.later(METEOR_FALL, () -> {
            for (LivingEntity e : SkillCasts.foes(level, player, c, 5.0D)) {
                float k = (float) (1.0D - Math.sqrt(e.distanceToSqr(c)) / 6.0D);
                SkillCasts.hit(e, level.damageSources().indirectMagic(player, player), METEOR_DAMAGE * Math.max(0.4F, k));
                e.setSecondsOnFire(5);
                SkillCasts.knock(e, c, 1.0D, 0.5D);
            }
            Shockwave.visual(level, c, 5.5F, METEOR_COLOR, 0);
            Shockwave.visual(level, c, 3.5F, 0xFFD24A, 4);
            com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5D, c.z, 1, 0, 0, 0, 0);
            com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, c.x, c.y + 0.5D, c.z, 30, 1.5D, 0.5D, 1.5D, 0.2D);
            com.zombicity.fx.Particles.send(level, ParticleTypes.FLAME, c.x, c.y + 0.5D, c.z, 60, 2.0D, 0.5D, 2.0D, 0.1D);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.5F, 0.6F);
        });
        return true;
    }
}
