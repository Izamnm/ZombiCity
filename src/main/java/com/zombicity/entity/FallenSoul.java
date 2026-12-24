package com.zombicity.entity;

import com.zombicity.ModEntities;
import com.zombicity.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Alma caida: cuando un jugador muere en La Grieta y su equipo sigue adentro, queda su alma flotando 30 segundos
 * con los pedazos que perdio. Si un companero le da click, el caido vuelve a la torre con su equipo y recupera sus pedazos.
 */
public class FallenSoul extends Entity {
    public static final int LIFETIME = 3600; // 3 minutos
    public static final String TAG_REVIVE = "zombicity_revive_shards";
    @Nullable
    private UUID owner;
    private int shards;

    public FallenSoul(EntityType<? extends FallenSoul> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public java.util.UUID getOwner() {
        return owner;
    }

    public static void spawn(ServerPlayer dead, int shards) {
        FallenSoul soul = ModEntities.FALLEN_SOUL.get().create(dead.serverLevel());
        if (soul == null) return;
        soul.owner = dead.getUUID();
        soul.shards = shards;
        double x = dead.getX(), y = dead.getY() + 0.6D, z = dead.getZ();
        // Si cayo al vacio (o murio fuera de la torre), el alma aparece en el piso del equipo, donde se puede alcanzar
        if (!com.zombicity.world.TowerLayout.isInsideTower(x, z) || y < com.zombicity.world.TowerLayout.BASE_Y) {
            com.zombicity.tower.GrietaProgress team = com.zombicity.tower.GrietaProgress.of(dead);
            net.minecraft.world.phys.Vec3 at = team.arrival(Math.max(1, team.floor));
            x = at.x;
            y = at.y + 0.6D;
            z = at.z;
        }
        soul.moveTo(x, y, z, 0, 0);
        soul.setCustomName(Component.translatable("zombicity.soul.name", dead.getDisplayName()).withStyle(ChatFormatting.AQUA));
        soul.setCustomNameVisible(true);
        dead.serverLevel().addFreshEntity(soul);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (tickCount % 4 == 0) com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, getX(), getY() + 0.5D, getZ(), 1, 0.2D, 0.3D, 0.2D, 0.01D);
            // Se toca al pasar: el dueno la recupera, un companero lo rescata
            if (tickCount % 5 == 0 && tickCount > 20) {
                for (ServerPlayer p : server.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(0.4D),
                        p -> p.isAlive() && !p.isSpectator())) {
                    touch(server, p);
                    if (isRemoved()) return;
                }
            }
            if (tickCount > LIFETIME) {
                com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, getX(), getY() + 0.5D, getZ(), 20, 0.3D, 0.5D, 0.3D, 0.05D);
                discard();
            }
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!(level() instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        return touch(server, player);
    }

    /** El dueno recupera sus pedazos; otro jugador lo rescata (lo trae de vuelta a la torre con ellos). */
    public InteractionResult touch(ServerLevel server, Player player) {
        if (owner == null || isRemoved()) return InteractionResult.PASS;
        if (player.getUUID().equals(owner)) {
            com.zombicity.tower.ShardWallet.add(player, shards);
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, getX(), getY() + 0.5D, getZ(), 30, 0.3D, 0.5D, 0.3D, 0.08D);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.0F, 1.2F);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 0.8F);
            player.displayClientMessage(Component.translatable("zombicity.soul.recovered", shards).withStyle(ChatFormatting.AQUA), false);
            discard();
            return InteractionResult.CONSUME;
        }
        if (!(player instanceof ServerPlayer) || ((ServerPlayer) player).isSpectator()) return InteractionResult.PASS;
        ServerPlayer dead = server.getServer().getPlayerList().getPlayer(owner);
        if (dead == null) {
            player.displayClientMessage(Component.translatable("zombicity.soul.offline").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        if (com.zombicity.tower.GrietaProgress.of(dead) != com.zombicity.tower.GrietaProgress.at(this)) {
            // Ya cambio de equipo: recupera sus pedazos, pero no vuelve a esta torre
            com.zombicity.tower.ShardWallet.add(dead, shards);
            dead.displayClientMessage(Component.translatable("zombicity.soul.recovered", shards).withStyle(ChatFormatting.AQUA), false);
            com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, getX(), getY() + 0.5D, getZ(), 20, 0.3D, 0.5D, 0.3D, 0.05D);
            discard();
            return InteractionResult.CONSUME;
        }
        if (dead.isAlive()) {
            // Ya habia reaparecido: vuelve a La Grieta (si no esta ya ahi) con sus pedazos
            bringBack(dead, shards);
        } else {
            // Todavia esta en la pantalla de muerte: vuelve al reaparecer
            // (en la parte de los datos que pasa al cuerpo nuevo al reaparecer; el resto se pierde)
            net.minecraft.nbt.CompoundTag persisted = dead.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            persisted.putInt(TAG_REVIVE, shards + 1);
            dead.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        }
        com.zombicity.fx.Particles.send(server, ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 0.5D, getZ(), 40, 0.4D, 0.6D, 0.4D, 0.3D);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8F, 1.2F);
        Component msg = Component.translatable("zombicity.soul.revived", player.getDisplayName(), dead.getDisplayName()).withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : com.zombicity.tower.GrietaTeams.get(server.getServer()).online(com.zombicity.tower.GrietaProgress.of(dead).slot)) p.displayClientMessage(msg, false);
        if (player instanceof ServerPlayer sp) com.zombicity.ModAdvancements.award(sp, "revive");
        discard();
        return InteractionResult.CONSUME;
    }

    /** Lo devuelve a La Grieta (el equipo lo pone en su piso) con sus pedazos. */
    public static void bringBack(ServerPlayer dead, int shards) {
        com.zombicity.tower.ShardWallet.add(dead, shards);
        if (!com.zombicity.world.ModWorldGen.isGrieta(dead.level())) com.zombicity.world.GrietaTravel.enter(dead);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 64 * 64;
    }

    /** Se guarda con el mundo: si alguien sale y vuelve a entrar, el alma (y sus pedazos) siguen ahi. */
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        shards = tag.getInt("Shards");
        tickCount = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Shards", shards);
        tag.putInt("Age", tickCount);
    }
}
