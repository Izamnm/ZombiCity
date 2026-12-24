package com.zombicity.tower;

import com.zombicity.ModConfigs;
import com.zombicity.ModEntities;
import com.zombicity.combo.ComboTracker;
import com.zombicity.entity.MiniBoss;
import com.zombicity.entity.RuneCircle;
import com.zombicity.entity.SealKeeper;
import com.zombicity.world.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Lo que pasa en los pisos con objetivo (ver {@link FloorObjective}). */
public final class Objectives {
    public static final String TAG_ELITE = "zombicity_elite";
    public static final String TAG_HUNTER = "zombicity_hunter";
    public static final String ELITE_TEAM = "zombicity_elite";
    public static final int ELITES = 3;
    private static final UUID ELITE_HP = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e06");
    private static final int KEEPER_COLOR = 0x4DA6FF;

    private Objectives() {}

    // ------------------------------------------------------------------ inicio

    /** Prepara el piso y devuelve cuantos enemigos salieron. */
    static int start(ServerLevel level, GrietaProgress team, int floor, List<ServerPlayer> players, FloorObjective objective) {
        int n = Math.max(1, players.size());
        switch (objective) {
            case SURVIVE -> {
                team.objTotal = team.objTimer = ModConfigs.i(ModConfigs.SURVIVE_SECONDS) * 20;
                return TowerManager.spawnWave(level, team, floor, players, 0.5D);
            }
            case ESCORT -> {
                SealKeeper keeper = ModEntities.SEAL_KEEPER.get().create(level);
                if (keeper != null) {
                    keeper.moveTo(team.originX() + 0.5D, TowerLayout.floorBaseY(floor) + 1, 0.5D, 0.0F, 0.0F);
                    keeper.setup(floor, n);
                    level.addFreshEntity(keeper);
                    team.objEntity = keeper.getUUID();
                }
                team.objTotal = team.objTimer = ModConfigs.i(ModConfigs.ESCORT_SECONDS) * 20;
                int count = TowerManager.spawnWave(level, team, floor, players, 0.4D);
                markHunters(level, team);
                return count;
            }
            case ELITES -> {
                int count = TowerManager.spawnWave(level, team, floor, players, 0.6D);
                List<EntityType<? extends Zombie>> strong = strongTypes(floor);
                int elites = 0;
                for (int i = 0; i < ELITES; i++) {
                    Zombie z = TowerManager.spawnZombie(level, team, floor, players, strong.get(level.random.nextInt(strong.size())));
                    if (z == null) continue;
                    makeElite(level, z);
                    elites++;
                }
                team.objLeft = team.objTotal = elites;
                return count + elites;
            }
            case LAVA -> {
                buildLava(level, team, floor);
                team.objLeft = team.objTotal = team.runes.size();
                return 0;
            }
            case MINIBOSS -> {
                int count = TowerManager.spawnWave(level, team, floor, players, 0.4D);
                MiniBoss boss = spawnMiniBoss(level, team, floor, players);
                return count + (boss != null ? 1 : 0);
            }
            default -> {
                return TowerManager.spawnWave(level, team, floor, players);
            }
        }
    }

    private static List<EntityType<? extends Zombie>> strongTypes(int floor) {
        List<EntityType<? extends Zombie>> list = new ArrayList<>(List.of(EntityType.ZOMBIE, EntityType.HUSK));
        if (floor >= 7) list.add(ModEntities.RUNNER_ZOMBIE.get());
        if (floor >= 10) list.add(ModEntities.HAMMER_ZOMBIE.get());
        if (floor >= 12) list.add(ModEntities.BRUTE_ZOMBIE.get());
        return list;
    }

    /** Elite: potenciado, con brillo dorado, su nombre a la vista, el triple de vida y mas pedazos. */
    public static void makeElite(ServerLevel level, Zombie z) {
        TowerManager.empower(z, level.random);
        z.getPersistentData().putBoolean(TAG_ELITE, true);
        net.minecraft.world.scores.Scoreboard board = level.getScoreboard();
        net.minecraft.world.scores.PlayerTeam team = board.getPlayerTeam(ELITE_TEAM);
        if (team == null) {
            team = board.addPlayerTeam(ELITE_TEAM);
            team.setColor(ChatFormatting.GOLD);
        }
        board.addPlayerToTeam(z.getStringUUID(), team);
        AttributeInstance hp = z.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && hp.getModifier(ELITE_HP) == null) {
            hp.addPermanentModifier(new AttributeModifier(ELITE_HP, "Grieta elite", 2.0D, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        z.setHealth(z.getMaxHealth());
        z.setCustomName(Component.translatable("zombicity.objective.elite_name").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        z.setCustomNameVisible(true);
    }

    public static boolean isElite(Entity e) {
        return e.getPersistentData().getBoolean(TAG_ELITE);
    }

    private static MiniBoss spawnMiniBoss(ServerLevel level, GrietaProgress team, int floor, List<ServerPlayer> players) {
        MiniBoss boss = ModEntities.MINI_BOSS.get().create(level);
        if (boss == null) return null;
        double y = TowerLayout.floorBaseY(floor) + 1;
        boss.moveTo(team.originX() + 0.5D, y, 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.EVENT, null, null);
        boss.setVariant(MiniBoss.Variant.forFloor(floor));
        TowerManager.prepare(boss, floor);
        boss.scaleHealth(ModConfigs.d(ModConfigs.MINI_BOSS_HP));
        boss.setEnraged(CorruptionRules.has(team, CorruptionRules.Rule.BOSS_PHASE_TWO));
        if (!players.isEmpty()) boss.setTarget(players.get(level.random.nextInt(players.size())));
        level.addFreshEntity(boss);
        team.wave.add(boss.getUUID());
        team.objEntity = boss.getUUID();
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(boss.getX(), y, boss.getZ());
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        com.zombicity.fx.Particles.send(level, ParticleTypes.EXPLOSION_EMITTER, boss.getX(), y + 1, boss.getZ(), 1, 0, 0, 0, 0);
        level.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.5F, 0.6F);
        return boss;
    }

    // ------------------------------------------------------------------ cada 5 ticks

    /** Devuelve true cuando el objetivo se cumplio (el piso se despeja). */
    static boolean tick(ServerLevel level, GrietaProgress team, List<ServerPlayer> players, int alive) {
        FloorObjective objective = FloorObjective.byId(team.objective);
        int floor = team.floor;
        switch (objective) {
            case SURVIVE -> {
                team.objTimer -= 5;
                team.setDirty();
                if (team.objTimer <= 0) return true;
                trickle(level, team, players, alive, Math.max(3, TowerManager.teamWave(floor, Math.max(1, players.size())) / 2), false);
                return false;
            }
            case ESCORT -> {
                Entity keeper = team.objEntity == null ? null : level.getEntity(team.objEntity);
                if (!(keeper instanceof SealKeeper k) || !k.isAlive()) {
                    escortFailed(level, team, players);
                    return false;
                }
                team.objTimer -= 5;
                team.setDirty();
                if (team.objTimer <= 0) return true;
                if (level.getGameTime() % 20 < 5) RuneCircle.spawn(level, k.getX(), k.getY(), k.getZ(), 2.6F, KEEPER_COLOR, 26);
                trickle(level, team, players, alive, Math.max(3, TowerManager.teamWave(floor, Math.max(1, players.size())) / 3), true);
                for (UUID id : team.wave) {
                    if (level.getEntity(id) instanceof Zombie z && z.isAlive() && z.getPersistentData().getBoolean(TAG_HUNTER)) z.setTarget(k);
                }
                return false;
            }
            case ELITES -> {
                int elites = 0;
                for (UUID id : team.wave) {
                    Entity e = level.getEntity(id);
                    if (e != null && e.isAlive() && isElite(e)) elites++;
                }
                if (elites != team.objLeft) {
                    team.objLeft = elites;
                    team.setDirty();
                }
                return elites == 0 || alive == 0;
            }
            case LAVA -> {
                LavaField.tick(level, team, players);
                return team.objLeft <= 0;
            }
            case MINIBOSS -> {
                Entity boss = team.objEntity == null ? null : level.getEntity(team.objEntity);
                return boss == null || !boss.isAlive() || alive == 0;
            }
            default -> {
                return alive == 0;
            }
        }
    }

    /** Oleadas sin fin: mientras haya menos de {@code cap} vivos, sale uno nuevo cada segundo y medio. */
    private static void trickle(ServerLevel level, GrietaProgress team, List<ServerPlayer> players, int alive, int cap, boolean hunters) {
        if (alive >= cap || level.getGameTime() % 30 >= 5) return;
        int count = players.size() > 2 ? 2 : 1;
        for (int i = 0; i < count; i++) {
            Zombie z = TowerManager.spawnZombie(level, team, team.floor, players, null);
            if (z == null) continue;
            if (hunters && level.random.nextBoolean()) z.getPersistentData().putBoolean(TAG_HUNTER, true);
            team.waveSize++;
            ComboTracker.addToPar(team.slot, z.getMaxHealth());
        }
        team.setDirty();
    }

    private static void markHunters(ServerLevel level, GrietaProgress team) {
        int i = 0;
        for (UUID id : team.wave) {
            if (level.getEntity(id) instanceof Zombie z && i++ % 2 == 0) z.getPersistentData().putBoolean(TAG_HUNTER, true);
        }
    }

    private static void escortFailed(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        team.objective = FloorObjective.KILL_ALL.ordinal();
        team.objEntity = null;
        team.objTimer = 0;
        int extra = TowerManager.spawnWave(level, team, team.floor, players, 0.3D);
        team.waveSize += extra;
        team.setDirty();
        for (ServerPlayer p : players) {
            p.displayClientMessage(Component.translatable("zombicity.objective.escort.failed").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
            level.playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 0.5F);
        }
    }

    // ------------------------------------------------------------------ fin

    /** El piso se despejo: los que queden se van, se deja todo como estaba y se paga el objetivo. */
    static void finish(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        FloorObjective objective = FloorObjective.byId(team.objective);
        if (objective == FloorObjective.KILL_ALL) {
            team.clearObjective();
            return;
        }
        int vanished = vanishWave(level, team);
        double rewardMult = 1.0D;
        String done = objective.key() + ".done";
        switch (objective) {
            case ESCORT -> {
                Entity keeper = team.objEntity == null ? null : level.getEntity(team.objEntity);
                if (keeper != null) {
                    com.zombicity.fx.Particles.send(level, ParticleTypes.TOTEM_OF_UNDYING, keeper.getX(), keeper.getY(1.0D), keeper.getZ(), 40, 0.4D, 0.8D, 0.4D, 0.3D);
                    keeper.discard();
                }
            }
            case LAVA -> {
                // La lava se enfria de golpe
                com.zombicity.fx.Particles.send(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, team.originX() + 0.5D, TowerLayout.floorBaseY(team.floor) + 2.2D, 0.5D, 60, 5.0D, 0.2D, 5.0D, 0.01D);
                level.playSound(null, team.originX(), TowerLayout.floorBaseY(team.floor) + 2, 0, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.5F, 0.6F);
                restoreBlocks(level, team);
                rewardMult = 1.5D;
            }
            case MINIBOSS -> rewardMult = 2.0D;
            default -> {
            }
        }
        int reward = reward(team.floor, rewardMult);
        for (ServerPlayer p : players) {
            p.displayClientMessage(Component.translatable(done).withStyle(ChatFormatting.GOLD), false);
            if (vanished > 0) p.displayClientMessage(Component.translatable("zombicity.objective.fled", vanished).withStyle(ChatFormatting.GRAY), false);
            if (reward > 0) {
                ShardWallet.add(p, reward);
                p.displayClientMessage(Component.translatable("zombicity.objective.reward", reward).withStyle(ChatFormatting.GREEN), false);
            }
            level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.2F);
        }
        team.clearObjective();
        team.setDirty();
    }

    /** Pedazos por cumplir el objetivo (por jugador). */
    public static int reward(int floor, double mult) {
        return (int) Math.round((4 + floor * 0.5D) * mult * ModConfigs.d(ModConfigs.SHARD_MULTIPLIER));
    }

    private static int vanishWave(ServerLevel level, GrietaProgress team) {
        int n = 0;
        for (UUID id : new ArrayList<>(team.wave)) {
            Entity e = level.getEntity(id);
            if (e == null || !e.isAlive()) continue;
            com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, e.getX(), e.getY(0.5D), e.getZ(), 10, 0.3D, 0.5D, 0.3D, 0.02D);
            com.zombicity.fx.Particles.send(level, ParticleTypes.POOF, e.getX(), e.getY(0.5D), e.getZ(), 6, 0.3D, 0.5D, 0.3D, 0.02D);
            TowerManager.leaveEmpoweredTeam(e);
            if (e instanceof com.zombicity.entity.ThiefZombie thief) thief.giveBack(); // (huye, pero sin lo robado)
            e.discard();
            n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ cruce de lava

    public static void buildLava(ServerLevel level, GrietaProgress team, int floor) {
        LavaField.build(level, team, floor);
    }

    /** Deja el piso como estaba antes de la lava. */
    public static void restoreBlocks(ServerLevel level, GrietaProgress team) {
        team.lava = null;
        if (team.savedBlocks.isEmpty()) return;
        var blocks = level.holderLookup(Registries.BLOCK);
        for (Tag t : team.savedBlocks) {
            CompoundTag tag = (CompoundTag) t;
            BlockPos pos = BlockPos.of(tag.getLong("pos"));
            level.setBlock(pos, NbtUtils.readBlockState(blocks, tag.getCompound("state")), Block.UPDATE_CLIENTS);
        }
        team.savedBlocks.clear();
        team.setDirty();
    }

    // ------------------------------------------------------------------ textos

    /** Lo que va en el subtitulo al entrar. */
    static Object describeArg(GrietaProgress team, FloorObjective objective) {
        return switch (objective) {
            case SURVIVE, ESCORT -> team.objTotal / 20;
            case ELITES -> team.objTotal;
            case LAVA -> team.runes.size();
            default -> "";
        };
    }

    static Component barName(ServerLevel level, GrietaProgress team, int alive) {
        FloorObjective objective = FloorObjective.byId(team.objective);
        String key = objective.key() + ".bar";
        return switch (objective) {
            case SURVIVE -> Component.translatable(key, team.floor, (team.objTimer + 19) / 20);
            case ESCORT -> {
                Entity keeper = team.objEntity == null ? null : level.getEntity(team.objEntity);
                int hp = keeper instanceof SealKeeper k ? Math.round(100 * k.getHealth() / k.getMaxHealth()) : 0;
                yield Component.translatable(key, team.floor, (team.objTimer + 19) / 20, hp);
            }
            case ELITES -> Component.translatable(key, team.floor, team.objLeft, team.objTotal);
            case LAVA -> Component.translatable(key, team.floor, team.objTotal - team.objLeft, team.objTotal);
            case MINIBOSS -> {
                Entity boss = team.objEntity == null ? null : level.getEntity(team.objEntity);
                Component name = boss instanceof MiniBoss m ? Component.translatable(m.variant().key()) : Component.literal("?");
                yield Component.translatable(key, team.floor, name, Math.max(0, alive - 1));
            }
            default -> Component.translatable("zombicity.tower.bar", team.floor, alive, Math.max(alive, team.waveSize));
        };
    }

    static float barProgress(ServerLevel level, GrietaProgress team, int alive) {
        FloorObjective objective = FloorObjective.byId(team.objective);
        return switch (objective) {
            case SURVIVE, ESCORT -> clamp(team.objTimer / (float) Math.max(1, team.objTotal));
            case ELITES, LAVA -> clamp(team.objLeft / (float) Math.max(1, team.objTotal));
            case MINIBOSS -> {
                Entity boss = team.objEntity == null ? null : level.getEntity(team.objEntity);
                yield boss instanceof MiniBoss m ? clamp(m.getHealth() / m.getMaxHealth()) : 0.0F;
            }
            default -> clamp(alive / (float) Math.max(1, team.waveSize));
        };
    }

    private static float clamp(float f) {
        return Math.max(0.0F, Math.min(1.0F, f));
    }
}
