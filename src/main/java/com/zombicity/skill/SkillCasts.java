package com.zombicity.skill;

import com.zombicity.entity.RuneCircle;
import com.zombicity.entity.ShadowDagger;
import com.zombicity.entity.ShadowSoldier;
import com.zombicity.entity.SkillFx;
import com.zombicity.entity.SummonRise;
import com.zombicity.entity.boss.GrietaBoss;
import com.zombicity.entity.boss.Shockwave;
import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/** Lo que hace cada runa legendaria al apretar V (servidor). */
public final class SkillCasts {
    public enum Outcome { OK, SHORT, FAILED }

    public static final String TAG_STEALTH = "zombicity_stealth_until", TAG_STEALTH_MULT = "zombicity_stealth_mult";

    private SkillCasts() {}

    public static Outcome cast(ServerPlayer player, Skill skill, int l) {
        ServerLevel level = player.serverLevel();
        return switch (skill) {
            case SHADOW_STEP -> shadowStep(level, player, l);
            case DAGGER_RUSH -> daggers(level, player, l);
            case STEALTH -> stealth(level, player, l);
            case BLOODLUST -> bloodlust(level, player, l);
            case MUTILATION -> mutilation(level, player, l);
            case RULERS_AUTHORITY -> authority(level, player, l);
            case SHADOW_EXCHANGE -> exchange(level, player, l);
            case DRAGON_ROAR -> roar(level, player, l);
            case ARISE -> arise(level, player, l);
            case MONARCH_DOMAIN -> domain(level, player, l);
        };
    }

    // ------------------------------------------------------------------ ayudantes

    public static List<LivingEntity> foes(ServerLevel level, Player player, Vec3 center, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                e -> RiftSwordItem.isFoe(e, player) && e.distanceToSqr(center) <= radius * radius);
    }

    public static void hit(LivingEntity target, DamageSource source, float amount) {
        target.invulnerableTime = 0;
        target.hurt(source, amount);
    }

    public static DustParticleOptions dust(int color, float size) {
        return new DustParticleOptions(new Vector3f(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F), size);
    }

    public static void knock(LivingEntity target, Vec3 from, double strength, double up) {
        if (target instanceof GrietaBoss) return;
        Vec3 push = target.position().subtract(from).multiply(1, 0, 1);
        if (push.lengthSqr() < 1.0E-4) push = new Vec3(0, 0, 1);
        push = push.normalize().scale(strength);
        target.setDeltaMovement(target.getDeltaMovement().add(push.x, up, push.z));
        target.hurtMarked = true;
    }

    // ------------------------------------------------------------------ 1. Paso Sombrio

    /** Donde puede pararse el jugador mirando hacia adelante (sin atravesar paredes ni techos). */
    public static Vec3 stepDestination(ServerLevel level, Player player, float range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        var hitResult = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double reach = hitResult.getType() == HitResult.Type.MISS ? range : Math.max(0, eye.distanceTo(hitResult.getLocation()) - 0.6D);
        double eyeH = player.getEyeHeight();
        for (double d = reach; d >= 1.5D; d -= 0.5D) {
            Vec3 p = eye.add(look.scale(d));
            for (double dy : new double[]{-eyeH, -1.0D, -0.5D, 0.0D}) {
                Vec3 feet = new Vec3(p.x, p.y + dy, p.z);
                AABB box = player.getBoundingBox().move(feet.subtract(player.position()));
                if (!level.noCollision(player, box) || dangerous(level, box)) continue;
                // que el camino hasta ahi este libre (nada de pasar al piso de abajo o de arriba)
                Vec3 newEye = feet.add(0, eyeH, 0);
                if (level.clip(new ClipContext(eye, newEye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
                return feet;
            }
        }
        return null;
    }

    /** Lava, fuego o un portal: el paso nunca te deja ahi (por ejemplo, el portal de salida de la azotea). */
    private static boolean dangerous(ServerLevel level, AABB box) {
        return level.getBlockStates(box.inflate(0.2D)).anyMatch(st -> st.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)
                || st.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock
                || st.getBlock() instanceof com.zombicity.block.GrietaExitPortalBlock
                || st.getBlock() instanceof com.zombicity.block.GrietaPortalBlock
                || st.getBlock() instanceof com.zombicity.block.RiftWarpBlock
                || st.getBlock() instanceof net.minecraft.world.level.block.NetherPortalBlock
                || st.getBlock() instanceof net.minecraft.world.level.block.EndPortalBlock);
    }

    private static Outcome shadowStep(ServerLevel level, ServerPlayer player, int l) {
        Vec3 from = player.position();
        Vec3 to = stepDestination(level, player, Skill.stepRange(l));
        if (to == null || to.distanceToSqr(from) < 2.0D) {
            player.displayClientMessage(Component.translatable("zombicity.skill.blocked").withStyle(ChatFormatting.GRAY), true);
            return Outcome.FAILED;
        }
        int color = Skill.SHADOW_STEP.color;
        RuneCircle.spawn(level, from.x, from.y, from.z, 1.1F, color, 20);
        SkillFx.trail(level, from.add(0, 0.9D, 0), to.add(0, 0.9D, 0), color, 14);
        com.zombicity.fx.Particles.send(level, ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1, from.z, 30, 0.3D, 0.6D, 0.3D, 0.05D);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 0.6F);
        player.teleportTo(to.x, to.y, to.z);
        player.resetFallDistance();
        com.zombicity.fx.Particles.send(level, dust(color, 1.4F), to.x, to.y + 1, to.z, 30, 0.4D, 0.7D, 0.4D, 0);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 0.8F);
        if (l >= 5) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1, false, false, true));
        if (l >= 10) {
            // Corta a todos los que estaban en el camino y alrededor de donde aparece
            Vec3 a = from.add(0, 0.9D, 0), b = to.add(0, 0.9D, 0);
            AABB path = new AABB(a, b).inflate(2.0D);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, e -> RiftSwordItem.isFoe(e, player))) {
                if (distToSegment(e.position().add(0, e.getBbHeight() / 2, 0), a, b) < 2.0D || e.distanceToSqr(to) < 2.5D * 2.5D) {
                    hit(e, level.damageSources().playerAttack(player), Skill.stepDamage(l));
                    com.zombicity.fx.Particles.send(level, ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY(0.6D), e.getZ(), 1, 0, 0, 0, 0);
                }
            }
            SkillFx.spawn(level, SkillFx.SLASH, to.x, to.y + 0.9D, to.z, 2.6F, color, 8).facing(player.getYRot());
            level.playSound(null, to.x, to.y, to.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.7F);
        }
        return Outcome.OK;
    }

    static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = ab.lengthSqr() < 1.0E-6 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / ab.lengthSqr()));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    // ------------------------------------------------------------------ 2. Rafaga de Dagas

    private static Outcome daggers(ServerLevel level, ServerPlayer player, int l) {
        int n = Skill.daggerCount(l);
        int pierce = l >= 10 ? 99 : l >= 5 ? 1 : 0;
        for (int i = 0; i < n; i++) {
            float yaw = player.getYRot() + (i - (n - 1) / 2.0F) * 7.0F;
            ShadowDagger dagger = new ShadowDagger(level, player, Skill.daggerDamage(l), pierce, l >= 10);
            dagger.setPos(player.getX(), player.getEyeY() - 0.2D, player.getZ());
            dagger.shootFromRotation(player, player.getXRot(), yaw, 0.0F, 2.2F, 0.0F);
            level.addFreshEntity(dagger);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 1.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.6F, 1.6F);
        return Outcome.OK;
    }

    // ------------------------------------------------------------------ 3. Sigilo

    public static boolean inStealth(Player player) {
        return player.getPersistentData().getLong(TAG_STEALTH) > player.level().getGameTime();
    }

    public static void endStealth(Player player) {
        player.getPersistentData().remove(TAG_STEALTH);
        player.removeEffect(MobEffects.INVISIBILITY);
    }

    private static Outcome stealth(ServerLevel level, ServerPlayer player, int l) {
        int ticks = Skill.stealthTicks(l);
        player.getPersistentData().putLong(TAG_STEALTH, level.getGameTime() + ticks);
        player.getPersistentData().putFloat(TAG_STEALTH_MULT, Skill.stealthMultiplier(l));
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false, true));
        if (l >= 5) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 0, false, false, true));
        // los que ya te perseguian te pierden
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(40), m -> m.getTarget() == player)) {
            mob.setTarget(null);
        }
        SkillFx.spawn(level, SkillFx.PILLAR, player.getX(), player.getY(), player.getZ(), 1.0F, Skill.STEALTH.color, 18);
        com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, player.getX(), player.getY(0.35D), player.getZ(), 18, 0.5D, 0.4D, 0.5D, 0.02D);
        com.zombicity.fx.Particles.send(level, ParticleTypes.SQUID_INK, player.getX(), player.getY(0.35D), player.getZ(), 15, 0.4D, 0.5D, 0.4D, 0.05D);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 0.8F);
        return Outcome.OK;
    }

    // ------------------------------------------------------------------ 4. Sed de Sangre

    private static Outcome bloodlust(ServerLevel level, ServerPlayer player, int l) {
        float r = Skill.bloodRadius(l);
        int ticks = Skill.bloodTicks(l);
        int color = Skill.BLOODLUST.color;
        for (LivingEntity e : foes(level, player, player.position(), r)) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 2));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1));
            if (l >= 5) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0));
            if (l >= 10) e.addEffect(new MobEffectInstance(MobEffects.WITHER, ticks, 1));
            com.zombicity.fx.Particles.send(level, dust(color, 1.2F), e.getX(), e.getY(1.0D), e.getZ(), 12, 0.3D, 0.5D, 0.3D, 0);
        }
        Shockwave.visual(level, player.position(), r, color, 0);
        RuneCircle.spawn(level, player.getX(), player.getY(), player.getZ(), r * 0.6F, color, 30);
        com.zombicity.fx.Particles.send(level, dust(color, 2.0F), player.getX(), player.getY(0.3D), player.getZ(), 40, r * 0.4D, 0.5D, r * 0.4D, 0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 0.7F, 1.4F);
        return Outcome.OK;
    }

    // ------------------------------------------------------------------ 5. Mutilacion

    private static Outcome mutilation(ServerLevel level, ServerPlayer player, int l) {
        int hits = Skill.mutilationHits(l);
        float r = Skill.mutilationRadius(l);
        for (int i = 0; i < hits; i++) {
            final int n = i;
            final boolean last = i == hits - 1;
            ServerTasks.later(1 + i * 4, () -> {
                if (!player.isAlive() || player.level() != level) return;
                float dmg = Skill.mutilationDamage(l) * (last && l >= 10 ? 2.0F : 1.0F);
                for (LivingEntity e : foes(level, player, player.position(), r)) {
                    hit(e, level.damageSources().playerAttack(player), dmg);
                    if (l >= 10) knock(e, player.position(), last ? 1.0D : 0.3D, last ? 0.4D : 0.1D);
                    com.zombicity.fx.Particles.send(level, ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY(0.6D), e.getZ(), 1, 0, 0, 0, 0);
                }
                SkillFx.spawn(level, SkillFx.SLASH, player.getX(), player.getY() + 0.9D + (n % 2) * 0.3D, player.getZ(), r, Skill.MUTILATION.color, 8)
                        .facing(player.getYRot() + n * 70.0F);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.8F + 0.12F * n);
            });
        }
        return Outcome.OK;
    }

    // ------------------------------------------------------------------ 6. Autoridad del Soberano

    private static Outcome authority(ServerLevel level, ServerPlayer player, int l) {
        float range = Skill.authorityRange(l);
        Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
        int color = Skill.RULERS_AUTHORITY.color;
        List<LivingEntity> lifted = foes(level, player, player.position(), range).stream().filter(e -> {
            if (l >= 5) return true; // desde el nivel 5, todo alrededor
            Vec3 dir = e.position().subtract(player.position()).multiply(1, 0, 1);
            return dir.lengthSqr() < 1 || dir.normalize().dot(look) > 0.35D;
        }).toList();
        for (LivingEntity e : lifted) {
            if (!(e instanceof GrietaBoss)) {
                Vec3 pull = l >= 10 ? player.position().subtract(e.position()).multiply(1, 0, 1).scale(0.12D) : Vec3.ZERO;
                e.setDeltaMovement(pull.x, 1.05D, pull.z);
                e.hurtMarked = true;
            }
            SkillFx.spawn(level, SkillFx.PILLAR, e.getX(), e.getY(), e.getZ(), 0.8F, color, 24);
        }
        RuneCircle.spawn(level, player.getX(), player.getY(), player.getZ(), 2.4F, color, 30);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 0.7F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.4F);
        float dmg = Skill.authorityDamage(l) * (l >= 10 ? 1.5F : 1.0F);
        ServerTasks.later(16, () -> {
            for (LivingEntity e : lifted) {
                if (!e.isAlive() || e.level() != level) continue;
                if (!(e instanceof GrietaBoss)) {
                    e.setDeltaMovement(0, -2.6D, 0);
                    e.hurtMarked = true;
                }
                hit(e, level.damageSources().indirectMagic(player, player), dmg);
                com.zombicity.fx.Particles.send(level, dust(color, 1.5F), e.getX(), e.getY(0.5D), e.getZ(), 14, 0.3D, 0.5D, 0.3D, 0);
            }
            if (!lifted.isEmpty()) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 0.5F);
            }
        });
        return Outcome.OK;
    }

    // ------------------------------------------------------------------ 7. Intercambio de Sombras

    private static Outcome exchange(ServerLevel level, ServerPlayer player, int l) {
        CompoundTag data = player.getPersistentData();
        int color = Skill.SHADOW_EXCHANGE.color;
        CompoundTag mark = data.getCompound(PlayerSkills.TAG_MARK);
        boolean hasMark = data.contains(PlayerSkills.TAG_MARK) && mark.getLong("Until") > level.getGameTime();
        if (!hasMark) {
            // Primera vez: deja tu sombra marcada en el piso
            data.remove(PlayerSkills.TAG_MARK);
            CompoundTag m = new CompoundTag();
            m.putDouble("X", player.getX());
            m.putDouble("Y", player.getY());
            m.putDouble("Z", player.getZ());
            m.putLong("Until", level.getGameTime() + Skill.exchangeMarkTicks(l));
            data.put(PlayerSkills.TAG_MARK, m);
            SkillFx.spawn(level, SkillFx.PILLAR, player.getX(), player.getY(), player.getZ(), 0.7F, color, Skill.exchangeMarkTicks(l));
            RuneCircle.spawn(level, player.getX(), player.getY(), player.getZ(), 1.2F, color, Skill.exchangeMarkTicks(l));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.8F, 1.3F);
            player.displayClientMessage(Component.translatable("zombicity.skill.exchange_marked").withStyle(s -> s.withColor(color)), true);
            return Outcome.SHORT;
        }
        Vec3 to = new Vec3(mark.getDouble("X"), mark.getDouble("Y"), mark.getDouble("Z"));
        if (to.distanceTo(player.position()) > Skill.exchangeRange(l)) {
            player.displayClientMessage(Component.translatable("zombicity.skill.exchange_far", Skill.fmt(Skill.exchangeRange(l))).withStyle(ChatFormatting.GRAY), true);
            return Outcome.FAILED;
        }
        Vec3 from = player.position();
        data.remove(PlayerSkills.TAG_MARK);
        for (SkillFx fx : level.getEntitiesOfClass(SkillFx.class, new AABB(to, to).inflate(1.5D), f -> f.getColor() == color)) fx.discard();
        for (RuneCircle c : level.getEntitiesOfClass(RuneCircle.class, new AABB(to, to).inflate(1.5D), c -> c.getColor() == color)) c.discard();
        SkillFx.trail(level, from.add(0, 0.9D, 0), to.add(0, 0.9D, 0), color, 16);
        com.zombicity.fx.Particles.send(level, ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1, from.z, 30, 0.3D, 0.6D, 0.3D, 0.05D);
        player.teleportTo(to.x, to.y, to.z);
        player.resetFallDistance();
        com.zombicity.fx.Particles.send(level, dust(color, 1.5F), to.x, to.y + 1, to.z, 40, 0.4D, 0.8D, 0.4D, 0);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), SoundSource.PLAYERS, 0.9F, 1.2F);
        if (l >= 5) player.heal(Skill.exchangeHeal(l));
        if (l >= 10) {
            for (LivingEntity e : foes(level, player, to, 4.0D)) {
                hit(e, level.damageSources().indirectMagic(player, player), 10 + l);
                knock(e, to, 0.9D, 0.4D);
            }
            Shockwave.visual(level, to, 4.5F, color, 0);
            level.playSound(null, to.x, to.y, to.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.7F, 1.3F);
        }
        return Outcome.OK;
    }

    // ------------------------------------------------------------------ 8. Rugido del Dragon

    private static Outcome roar(ServerLevel level, ServerPlayer player, int l) {
        float r = Skill.roarRadius(l);
        int color = Skill.DRAGON_ROAR.color;
        float dmg = Skill.roarDamage(l) * (l >= 10 ? 1.5F : 1.0F);
        for (LivingEntity e : foes(level, player, player.position(), r)) {
            hit(e, level.damageSources().indirectMagic(player, player), dmg);
            knock(e, player.position(), 1.2D, 0.45D);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Skill.roarStunTicks(l), 6));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Skill.roarStunTicks(l), 2));
            if (l >= 5) e.setSecondsOnFire(4);
        }
        Shockwave.visual(level, player.position(), r, color, 0);
        Shockwave.visual(level, player.position(), r * 0.7F, 0xFFD24A, 5);
        RuneCircle.spawn(level, player.getX(), player.getY(), player.getZ(), 2.5F, color, 30);
        Vec3 look = player.getLookAngle();
        for (int i = 1; i <= 6; i++) {
            Vec3 p = player.getEyePosition().add(look.scale(i * 0.9D));
            com.zombicity.fx.Particles.send(level, ParticleTypes.FLAME, p.x, p.y, p.z, 6, 0.15D * i, 0.15D * i, 0.15D * i, 0.02D);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 1.2F, 1.0F);
        return Outcome.OK;
    }

    // ------------------------------------------------------------------ 9. Levantate

    private static Outcome arise(ServerLevel level, ServerPlayer player, int l) {
        int n = Skill.ariseCount(l) + (l >= 10 ? 1 : 0);
        int color = Skill.ARISE.color;
        for (int i = 0; i < n; i++) {
            ShadowSoldier soldier = com.zombicity.ModEntities.SHADOW_SOLDIER.get().create(level);
            if (soldier == null) continue;
            boolean knight = l >= 10 && i == n - 1;
            double a = Math.toRadians(player.getYRot() + 90 + (i - (n - 1) / 2.0D) * 50);
            double x = player.getX() + Math.cos(a) * 2.2D, z = player.getZ() + Math.sin(a) * 2.2D;
            soldier.moveTo(x, player.getY(), z, player.getYRot(), 0);
            if (!level.noCollision(soldier) || level.getBlockState(soldier.blockPosition().below()).isAir()) {
                soldier.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
            }
            soldier.setup(player, Skill.ariseHealth(l), Skill.ariseDamage(l), Skill.ariseTicks(l) + SummonRise.RISE_TICKS, knight);
            double groundY = soldier.getY();
            RuneCircle.spawn(level, soldier.getX(), groundY, soldier.getZ(), knight ? 1.4F : 1.0F, color, SummonRise.RISE_TICKS + 10);
            SummonRise.start(soldier, groundY);
            level.addFreshEntity(soldier);
        }
        player.displayClientMessage(Component.translatable("zombicity.skill.arise.shout").withStyle(s -> s.withColor(color).withBold(true)), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 1.0F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.6F, 0.6F);
        return Outcome.OK;
    }

    // ------------------------------------------------------------------ 10. Dominio del Monarca

    private static Outcome domain(ServerLevel level, ServerPlayer player, int l) {
        float r = Skill.domainRadius(l);
        int color = Skill.MONARCH_DOMAIN.color;
        Vec3 c = player.position();
        SkillFx.spawn(level, SkillFx.DOME, c.x, c.y, c.z, r, color, Skill.domainTicks(l)).onServerTick(fx -> {
            if (fx.tickCount % 20 != 1) return;
            Vec3 at = fx.position();
            for (Player p : level.getEntitiesOfClass(Player.class, new AABB(at, at).inflate(r), p -> p.isAlive() && p.distanceToSqr(at) <= r * r)) {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, l >= 5 ? 1 : 0, true, true, true));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 0, true, true, true));
                if (l >= 10) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 1, true, true, true));
            }
            for (LivingEntity e : foes(level, player, at, r)) {
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                if (l >= 10 && player.isAlive()) hit(e, level.damageSources().indirectMagic(player, player), 2.0F);
            }
            com.zombicity.fx.Particles.send(level, dust(color, 1.6F), at.x, at.y + 0.3D, at.z, 30, r * 0.5D, 0.2D, r * 0.5D, 0);
        });
        RuneCircle.spawn(level, c.x, c.y, c.z, r, color, Skill.domainTicks(l));
        Shockwave.visual(level, c, r, color, 0);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 0.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.5F, 1.4F);
        return Outcome.OK;
    }
}
