package com.zombicity.magic;

import com.zombicity.ModEntities;
import com.zombicity.ModItems;
import com.zombicity.entity.ExplorerEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Bola de fuego o proyectil de hielo de las runas. Vuela recto, no rompe bloques y
 * atraviesa a los jugadores (el juego es en equipo). El fuego quema; el hielo congela 2 segundos.
 */
public class SpellBolt extends ThrowableItemProjectile {
    public static final int FREEZE_TICKS = 40;
    private static final int MAX_AGE = 60;
    private boolean ice;
    private float damage = 6.0F;

    public SpellBolt(EntityType<? extends SpellBolt> type, Level level) {
        super(type, level);
    }

    public SpellBolt(Level level, LivingEntity owner, boolean ice, float damage) {
        super(ModEntities.SPELL_BOLT.get(), owner, level);
        this.ice = ice;
        this.damage = damage;
        setItem(new ItemStack(ice ? ModItems.FROST_CHARGE.get() : Items.FIRE_CHARGE));
    }

    public boolean isIce() {
        return ice || getItem().is(ModItems.FROST_CHARGE.get());
    }

    public float getDamage() {
        return damage;
    }

    @Override
    protected Item getDefaultItem() {
        return Items.FIRE_CHARGE;
    }

    @Override
    protected float getGravity() {
        return 0.0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (isIce()) {
                level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.15D, getZ(), 0.0D, 0.0D, 0.0D);
                level().addParticle(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + 0.15D, getZ(), 0.0D, 0.0D, 0.0D);
            } else {
                level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.15D, getZ(), 0.0D, 0.0D, 0.0D);
                level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.15D, getZ(), 0.0D, 0.0D, 0.0D);
            }
        } else if (tickCount > MAX_AGE) {
            discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof Player) && !(entity instanceof ExplorerEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel server) || !(result.getEntity() instanceof LivingEntity target)) return;
        Entity owner = getOwner();
        DamageSource source = new DamageSource(server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(isIce() ? DamageTypes.INDIRECT_MAGIC : DamageTypes.FIREBALL), this, owner);
        target.invulnerableTime = 0;
        target.hurt(source, damage);
        if (isIce()) {
            Freeze.apply(target, FREEZE_TICKS);
        } else {
            target.setSecondsOnFire(damage > 6.0F ? 6 : 4);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            if (isIce()) {
                com.zombicity.fx.Particles.send(server, ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 25, 0.3D, 0.3D, 0.3D, 0.08D);
                server.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.3F);
            } else {
                com.zombicity.fx.Particles.send(server, ParticleTypes.FLAME, getX(), getY(), getZ(), 25, 0.3D, 0.3D, 0.3D, 0.06D);
                com.zombicity.fx.Particles.send(server, ParticleTypes.LAVA, getX(), getY(), getZ(), 4, 0.2D, 0.2D, 0.2D, 0.0D);
                server.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 1.0F);
            }
            discard();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Ice", ice);
        tag.putFloat("Damage", damage);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ice = tag.getBoolean("Ice");
        damage = tag.getFloat("Damage");
    }
}
