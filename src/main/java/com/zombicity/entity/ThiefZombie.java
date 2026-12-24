package com.zombicity.entity;

import com.zombicity.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Zombi ladron: rapido y fragil. Si te pega, te roba hasta 5 Pedazos de Grieta y sale corriendo.
 * Si lo matas, suelta todo lo que robo (en equipo vuelve directo a quien se lo quito).
 */
public class ThiefZombie extends Zombie {
    public static final int STEAL = 5;
    public static final int FLEE_TICKS = 200;
    private int stolen;
    private int flee;
    /** Lo que le quito a cada uno. */
    private final java.util.Map<java.util.UUID, Integer> victims = new java.util.HashMap<>();

    /** Devuelve lo robado a sus duennos conectados. Lo que sobre (duennos que ya no estan) es lo que queda en {@link #getStolen}. */
    public void giveBack() {
        if (!(level() instanceof ServerLevel server)) return;
        victims.forEach((id, n) -> {
            if (!(server.getPlayerByUUID(id) instanceof net.minecraft.server.level.ServerPlayer p) || n > stolen) return;
            com.zombicity.tower.ShardWallet.add(p, n);
            p.displayClientMessage(Component.translatable("zombicity.thief.returned", n).withStyle(ChatFormatting.GREEN), true);
            stolen -= n;
        });
        victims.clear();
    }

    public ThiefZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 16.0D).add(Attributes.MOVEMENT_SPEED, 0.33D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D);
    }

    public int getStolen() {
        return stolen;
    }

    public boolean isFleeing() {
        return flee > 0;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof Player p && !p.isCreative()) {
            int n = com.zombicity.tower.ShardWallet.take(p, STEAL);
            if (n > 0) {
                stolen += n;
                victims.merge(p.getUUID(), n, Integer::sum);
                flee = FLEE_TICKS;
                setTarget(null);
                p.displayClientMessage(Component.translatable("zombicity.thief.stole", n).withStyle(ChatFormatting.GOLD), true);
                playSound(SoundEvents.ITEM_PICKUP, 1.0F, 0.6F);
                playSound(SoundEvents.WITCH_CELEBRATE, 1.0F, 1.3F);
            }
        }
        return hit;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return flee <= 0 && super.canAttack(target);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (flee > 0) {
            flee--;
            setTarget(null);
            if (flee % 10 == 0) {
                Player near = level().getNearestPlayer(this, 16);
                if (near != null) {
                    Vec3 away = DefaultRandomPos.getPosAway(this, 12, 4, near.position());
                    if (away != null) getNavigation().moveTo(away.x, away.y, away.z, 1.5D);
                }
            }
        }
        if (stolen > 0 && tickCount % 8 == 0) {
            com.zombicity.fx.Particles.send((ServerLevel) level(), ParticleTypes.WAX_ON, getX(), getY(1.1D), getZ(), 1, 0.2D, 0.1D, 0.2D, 0);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Stolen", stolen);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        victims.forEach((id, n) -> {
            CompoundTag v = new CompoundTag();
            v.putUUID("Id", id);
            v.putInt("N", n);
            list.add(v);
        });
        tag.put("Victims", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stolen = tag.getInt("Stolen");
        victims.clear();
        for (net.minecraft.nbt.Tag t : tag.getList("Victims", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            if (t instanceof CompoundTag v && v.hasUUID("Id")) victims.put(v.getUUID("Id"), v.getInt("N"));
        }
    }
}
