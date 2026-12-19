package com.zombicity.tower;

import com.zombicity.ModEntities;
import com.zombicity.ModSounds;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.entity.ShopType;
import com.zombicity.network.ModNetwork;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reglas de la subida:
 * - Al llegar a un piso nuevo aparecen sus zombis (nunca antes).
 * - La escalera hacia arriba solo se abre cuando los matas a todos.
 * - Una vez arriba no puedes volver a bajar.
 * - Al morir o salir se reinicia la subida; los pisos ya superados tienen solo 1-3 zombis.
 * - Cada 5 pisos, al despejarlo, aparece un explorador con una tienda.
 */
public final class TowerManager {
    public static final String TAG_OWNER = "zombicity_owner";
    public static final String TAG_FLOOR = "zombicity_floor";
    private static final UUID HEALTH_ID = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e01");
    private static final UUID DAMAGE_ID = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e02");
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    private TowerManager() {}

    // ------------------------------------------------------------------ ciclo de vida

    public static void startRun(ServerPlayer player) {
        GrietaProgress data = GrietaProgress.get(player.server);
        removeOwned(player.server, player.getUUID());
        data.run(player.getUUID()).reset();
        data.setDirty();
        removeBar(player);
        sync(player);
    }

    public static void endRun(ServerPlayer player) {
        GrietaProgress data = GrietaProgress.get(player.server);
        removeOwned(player.server, player.getUUID());
        data.run(player.getUUID()).reset();
        data.setDirty();
        removeBar(player);
        ModNetwork.sendOpenStair(player, -1);
    }

    public static void onLogin(ServerPlayer player) {
        GrietaProgress.Run run = GrietaProgress.get(player.server).run(player.getUUID());
        sync(player);
        if (ModWorldGen.isGrieta(player.level()) && run.spawned && !run.cleared) {
            updateBar(player, run, countAlive(player.serverLevel(), run));
        }
    }

    public static void onLogout(ServerPlayer player) {
        removeBar(player);
    }

    public static void sync(ServerPlayer player) {
        ModNetwork.sendOpenStair(player, GrietaProgress.get(player.server).run(player.getUUID()).openStairFloor());
    }

    // ------------------------------------------------------------------ tick

    /** Se llama cada pocos ticks para cada jugador que esta en La Grieta. */
    public static void tick(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) return;
        ServerLevel level = player.serverLevel();
        GrietaProgress data = GrietaProgress.get(player.server);
        GrietaProgress.Run run = data.run(player.getUUID());

        if (TowerLayout.isInsideTower(player.getX(), player.getZ())) {
            int floor = TowerLayout.floorAt(player.getY());
            if (floor >= 1 && floor <= TowerLayout.FLOORS && floor != run.floor) {
                if (floor == run.floor + 1 && run.cleared) {
                    enterFloor(player, run, floor);
                    data.setDirty();
                } else {
                    // Atajos (perlas, coros...): de vuelta a su piso
                    Vec3 back = TowerLayout.arrival(Math.max(1, run.floor));
                    player.teleportTo(level, back.x, back.y, back.z, player.getYRot(), player.getXRot());
                    player.displayClientMessage(Component.translatable("zombicity.tower.blocked").withStyle(ChatFormatting.DARK_RED), true);
                }
            }
        }

        if (run.spawned && !run.cleared) {
            int alive = countAlive(level, run);
            if (alive == 0) {
                floorCleared(player, run);
                data.setDirty();
            } else {
                updateBar(player, run, alive);
            }
        }
    }

    private static void enterFloor(ServerPlayer player, GrietaProgress.Run run, int floor) {
        ServerLevel level = player.serverLevel();
        removeOwnedExplorers(level, player.getUUID());
        run.floor = floor;
        run.cleared = false;
        run.spawned = true;
        boolean beaten = floor <= run.maxCleared;
        int count = beaten ? 1 + level.random.nextInt(3) : Math.min(3 + floor, 20);
        run.wave.clear();
        run.waveSize = spawnWave(level, player, floor, count, run.wave);
        ModNetwork.sendOpenStair(player, -1);

        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 30, 10));
        player.connection.send(new ClientboundSetTitleTextPacket(
                Component.translatable("zombicity.floor", floor, TowerLayout.FLOORS).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(
                Component.translatable(beaten ? "zombicity.tower.revisit" : "zombicity.tower.clear_it").withStyle(ChatFormatting.GRAY)));
        if (run.waveSize == 0) floorCleared(player, run);
        else updateBar(player, run, run.waveSize);
    }

    private static void floorCleared(ServerPlayer player, GrietaProgress.Run run) {
        ServerLevel level = player.serverLevel();
        int floor = run.floor;
        boolean firstTime = floor > run.maxCleared;
        run.cleared = true;
        if (firstTime) run.maxCleared = floor;
        removeBar(player);
        sync(player);

        level.playSound(null, player.blockPosition(), ModSounds.FLOOR_CLEARED.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        if (floor >= TowerLayout.FLOORS) {
            player.displayClientMessage(Component.translatable("zombicity.tower.conquered").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        } else {
            player.displayClientMessage(Component.translatable("zombicity.tower.cleared", floor).withStyle(ChatFormatting.GREEN), false);
        }
        if (TowerLayout.isShopFloor(floor)) {
            spawnExplorer(level, player, floor, firstTime);
        }
    }

    // ------------------------------------------------------------------ zombis

    private static List<EntityType<? extends Zombie>> poolFor(int floor) {
        List<EntityType<? extends Zombie>> pool = new ArrayList<>(List.of(
                EntityType.ZOMBIE, EntityType.ZOMBIE, EntityType.HUSK, EntityType.ZOMBIE_VILLAGER));
        if (floor >= 6) { pool.add(ModEntities.SNOWY_ZOMBIE.get()); pool.add(ModEntities.SNOWY_ZOMBIE.get()); }
        if (floor >= 11) { pool.add(ModEntities.HAMMER_ZOMBIE.get()); pool.add(ModEntities.HAMMER_ZOMBIE.get()); }
        return pool;
    }

    private static int spawnWave(ServerLevel level, ServerPlayer player, int floor, int count, List<UUID> ids) {
        List<EntityType<? extends Zombie>> pool = poolFor(floor);
        RandomSource random = level.random;
        int y = TowerLayout.floorBaseY(floor) + 1;
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            BlockPos pos = findSpawn(level, player, y, random);
            if (pos == null) continue;
            Zombie zombie = pool.get(random.nextInt(pool.size())).create(level);
            if (zombie == null) continue;
            zombie.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
            zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
            if (zombie.isBaby()) zombie.setBaby(false);
            if (zombie.getVehicle() != null) {
                Entity vehicle = zombie.getVehicle();
                zombie.stopRiding();
                vehicle.discard();
            }
            prepare(zombie, player.getUUID(), floor);
            zombie.setTarget(player);
            level.addFreshEntity(zombie);
            ids.add(zombie.getUUID());
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 12, 0.3D, 0.5D, 0.3D, 0.02D);
            spawned++;
        }
        level.playSound(null, player.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 0.8F, 0.5F);
        return spawned;
    }

    private static void prepare(Zombie zombie, UUID owner, int floor) {
        CompoundTag tag = zombie.getPersistentData();
        tag.putUUID(TAG_OWNER, owner);
        tag.putInt(TAG_FLOOR, floor);
        zombie.setPersistenceRequired();
        zombie.setCanPickUpLoot(false);
        AttributeInstance reinforce = zombie.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (reinforce != null) reinforce.setBaseValue(0.0D);
        AttributeInstance follow = zombie.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) follow.setBaseValue(48.0D);
        // Mas arriba, mas fuertes
        AttributeInstance health = zombie.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && floor > 1) {
            health.addPermanentModifier(new AttributeModifier(HEALTH_ID, "Grieta floor health", (floor - 1) * 0.04D, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        AttributeInstance damage = zombie.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && floor > 1) {
            damage.addPermanentModifier(new AttributeModifier(DAMAGE_ID, "Grieta floor damage", (floor - 1) * 0.02D, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        zombie.setHealth(zombie.getMaxHealth());
    }

    @Nullable
    private static BlockPos findSpawn(ServerLevel level, ServerPlayer player, int y, RandomSource random) {
        for (int attempt = 0; attempt < 40; attempt++) {
            int x = random.nextInt(33) - 16, z = random.nextInt(33) - 16;
            if (x * x + z * z > 16 * 16) continue;
            BlockPos pos = new BlockPos(x, y, z);
            if (player.distanceToSqr(x + 0.5D, y, z + 0.5D) < 36.0D) continue;
            if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) continue;
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            return pos;
        }
        return null;
    }

    public static boolean isOwnedBy(Entity entity, UUID owner) {
        CompoundTag tag = entity.getPersistentData();
        return tag.hasUUID(TAG_OWNER) && tag.getUUID(TAG_OWNER).equals(owner);
    }

    private static int countAlive(ServerLevel level, GrietaProgress.Run run) {
        int alive = 0;
        for (UUID id : run.wave) {
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) alive++;
        }
        return alive;
    }

    /** Quita los zombis y exploradores de la subida de un jugador. */
    private static void removeOwned(MinecraftServer server, UUID owner) {
        ServerLevel level = server.getLevel(ModWorldGen.LA_GRIETA);
        if (level == null) return;
        List<Entity> toRemove = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (isOwnedBy(e, owner)) toRemove.add(e);
        }
        toRemove.forEach(Entity::discard);
    }

    private static void removeOwnedExplorers(ServerLevel level, UUID owner) {
        List<Entity> toRemove = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof ExplorerEntity && isOwnedBy(e, owner)) toRemove.add(e);
        }
        toRemove.forEach(Entity::discard);
    }

    // ------------------------------------------------------------------ tienda

    private static void spawnExplorer(ServerLevel level, ServerPlayer player, int floor, boolean open) {
        ExplorerEntity explorer = ModEntities.EXPLORER.get().create(level);
        if (explorer == null) return;
        Vec3 pos = TowerLayout.shopkeeper(floor);
        explorer.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        explorer.setup(ShopType.forFloor(floor), open);
        explorer.getPersistentData().putUUID(TAG_OWNER, player.getUUID());
        explorer.getPersistentData().putInt(TAG_FLOOR, floor);
        level.addFreshEntity(explorer);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y + 1.0D, pos.z, 20, 0.4D, 0.8D, 0.4D, 0.0D);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.WANDERING_TRADER_REAPPEARED, SoundSource.NEUTRAL, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable(open ? "zombicity.shop.arrived" : "zombicity.shop.arrived_closed",
                explorer.getShopType().displayName()).withStyle(ChatFormatting.GOLD), false);
    }

    // ------------------------------------------------------------------ barra

    private static void updateBar(ServerPlayer player, GrietaProgress.Run run, int alive) {
        ServerBossEvent bar = BARS.computeIfAbsent(player.getUUID(), id -> {
            ServerBossEvent b = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
            b.addPlayer(player);
            return b;
        });
        if (!bar.getPlayers().contains(player)) bar.addPlayer(player);
        bar.setName(Component.translatable("zombicity.tower.bar", run.floor, alive, Math.max(run.waveSize, alive)));
        bar.setProgress(Math.min(1.0F, alive / (float) Math.max(1, Math.max(run.waveSize, alive))));
    }

    private static void removeBar(ServerPlayer player) {
        ServerBossEvent bar = BARS.remove(player.getUUID());
        if (bar != null) bar.removeAllPlayers();
    }
}
