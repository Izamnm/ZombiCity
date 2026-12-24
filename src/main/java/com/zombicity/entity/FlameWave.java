package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.item.sword.RiftSwordItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Onda de llamas del Filo de Obsidiana Ignea: una media luna de fuego que avanza en linea recta,
 * se abre mientras viaja y quema a cada monstruo que toca (una vez a cada uno).
 * Se mueve igual en el cliente y en el servidor (solo depende de la direccion y la edad), asi se ve suave.
 */
public class FlameWave extends Entity {
    public static final int LIFE = 18;
    public static final double SPEED = 0.85D;
    public static final float DAMAGE = 8.0F;

    @Nullable private UUID owner;
    private final Set<Integer> hit = new HashSet<>();

    public FlameWave(EntityType<? extends FlameWave> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void launch(Level level, Player player) {
        launch(level, player, 0.0F);
    }

    public static void launch(Level level, Player player, float yawOffset) {
        FlameWave wave = ModEntities.FLAME_WAVE.get().create(level);
        if (wave == null) return;
        float yaw = player.getYRot() + yawOffset;
        Vec3 look = Vec3.directionFromRotation(0.0F, yaw);
        wave.moveTo(player.getX() + look.x * 0.8D, player.getY() + 0.1D, player.getZ() + look.z * 0.8D, yaw, 0.0F);
        wave.owner = player.getUUID();
        level.addFreshEntity(wave);
    }

    /** Media anchura de la onda segun su edad: empieza en 1 bloque y llega a 3.5. */
    /** Onda enemiga (la lanza un jefe): quema a los jugadores en vez de a los monstruos. */
    public static void launchHostile(Level level, LivingEntity caster, float yaw) {
        FlameWave wave = ModEntities.FLAME_WAVE.get().create(level);
        if (wave == null) return;
        Vec3 look = Vec3.directionFromRotation(0.0F, yaw);
        wave.moveTo(caster.getX() + look.x * 1.2D, caster.getY() + 0.1D, caster.getZ() + look.z * 1.2D, yaw, 0.0F);
        wave.owner = caster.getUUID();
        wave.hostile = true;
        level.addFreshEntity(wave);
    }

    private boolean hostile;

    private static boolean hurtsPlayer(LivingEntity e) {
        return e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    public static float halfWidth(float age) {
        return 1.0F + 2.5F * Mth.clamp(age / LIFE, 0.0F, 1.0F);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        Vec3 dir = Vec3.directionFromRotation(0.0F, getYRot());
        setPos(getX() + dir.x * SPEED, getY(), getZ() + dir.z * SPEED);
        if (level() instanceof ServerLevel server) {
            if (tickCount > LIFE) {
                discard();
                return;
            }
            float w = halfWidth(tickCount);
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            // Llamas a lo largo del frente
            for (int i = 0; i < 4; i++) {
                double t = server.random.nextDouble() * 2 - 1;
                Vec3 p = position().add(side.scale(t * w)).add(dir.scale(-t * t * w * 0.35D));
                com.zombicity.fx.Particles.send(server, server.random.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME,
                        p.x, p.y + server.random.nextDouble() * 1.2D, p.z, 1, 0.05D, 0.05D, 0.05D, 0.02D);
            }
            Entity ownerEntity = owner == null ? null : server.getEntity(owner);
            AABB box = new AABB(getX() - w, getY() - 0.5D, getZ() - w, getX() + w, getY() + 2.0D, getZ() + w);
            for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, box, e -> hostile ? hurtsPlayer(e) : RiftSwordItem.isFoe(e, ownerEntity))) {
                // Solo los que estan cerca del frente (no los que quedan detras en la esquina de la caja)
                Vec3 rel = e.position().subtract(position());
                double along = rel.dot(dir), across = Math.abs(rel.dot(side));
                if (across > w + e.getBbWidth() / 2 || along < -1.6D || along > 1.2D) continue;
                if (!hit.add(e.getId())) continue;
                e.invulnerableTime = 0;
                e.hurt(ownerEntity instanceof LivingEntity src ? damageSources().indirectMagic(this, src) : damageSources().inFire(), hostile ? 6.0F : DAMAGE);
                e.setSecondsOnFire(5);
                e.push(dir.x * 0.6D, 0.25D, dir.z * 0.6D);
            }
        }
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 96 * 96;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
