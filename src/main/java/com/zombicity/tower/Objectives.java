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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Lo que pasa en los pisos con objetivo (ver {@link FloorObjective}). */
public final class Objectives {
    public static final String TAG_ELITE = "zombicity_elite";
    public static final String TAG_HUNTER = "zombicity_hunter";
    public static final String ELITE_TEAM = "zombicity_elite";
    public static final int ELITES = 3;
    public static final int RUNES = 3;
    /** Radio del lago de lava. */
    public static final int LAVA_R = 9;
    private static final UUID ELITE_HP = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e06");
    private static final int RUNE_TICKS = 20;
    private static final int KEEPER_COLOR = 0x4DA6FF, RUNE_COLOR = 0xFFAA33, TRAP_COLOR = 0xFF5A1A;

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
                    keeper.moveTo(0.5D, TowerLayout.floorBaseY(floor) + 1, 0.5D, 0.0F, 0.0F);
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
        boss.moveTo(0.5D, y, 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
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
                tickLava(level, team, players);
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
            ComboTracker.addToPar(z.getMaxHealth());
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
            e.discard();
            n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ cruce de lava

    public static void buildLava(ServerLevel level, GrietaProgress team, int floor) {
        RandomSource random = level.random;
        int y = TowerLayout.floorBaseY(floor) + 1;
        Set<Long> stones = new HashSet<>();
        double a0 = random.nextDouble() * Math.PI * 2;
        platform(stones, 0, 0);
        team.runes.clear();
        for (int k = 0; k < RUNES; k++) {
            double a = a0 + k * Math.PI * 2 / RUNES;
            int rx = (int) Math.round(Math.cos(a) * 6), rz = (int) Math.round(Math.sin(a) * 6);
            platform(stones, rx, rz);
            team.runes.add(new BlockPos(rx, y, rz));
            // desde la orilla hasta la runa, y de la runa al centro: piedras con un hueco para saltar
            line(stones, Math.cos(a) * (LAVA_R + 0.5D), Math.sin(a) * (LAVA_R + 0.5D), rx, rz);
            line(stones, rx, rz, 0, 0);
            // y una orilla mas, a media vuelta, para no hacer fila
            double b = a + Math.PI / RUNES;
            line(stones, Math.cos(b) * (LAVA_R + 0.5D), Math.sin(b) * (LAVA_R + 0.5D), 0, 0);
        }
        team.runeProgress = new int[team.runes.size()];
        team.savedBlocks.clear();
        BlockState stone = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState curb = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState lava = Blocks.LAVA.defaultBlockState();
        int r2 = LAVA_R * LAVA_R;
        for (int x = -LAVA_R - 1; x <= LAVA_R + 1; x++) {
            for (int z = -LAVA_R - 1; z <= LAVA_R + 1; z++) {
                int d2 = x * x + z * z;
                BlockPos pos = new BlockPos(x, y, z);
                if (d2 <= r2) {
                    boolean isStone = stones.contains(BlockPos.asLong(x, 0, z));
                    place(level, team, pos, isStone ? stone : lava);
                    for (int up = 1; up <= 2; up++) {
                        if (!level.getBlockState(pos.above(up)).isAir()) place(level, team, pos.above(up), Blocks.AIR.defaultBlockState());
                    }
                } else if (inDisk(x + 1, z, r2) || inDisk(x - 1, z, r2) || inDisk(x, z + 1, r2) || inDisk(x, z - 1, r2)) {
                    place(level, team, pos, curb);
                }
            }
        }
        for (BlockPos rune : team.runes) place(level, team, rune, Blocks.SHROOMLIGHT.defaultBlockState());
        team.setDirty();
    }

    private static boolean inDisk(int x, int z, int r2) {
        return x * x + z * z <= r2;
    }

    private static void platform(Set<Long> stones, int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) stones.add(BlockPos.asLong(cx + dx, 0, cz + dz));
    }

    private static void line(Set<Long> stones, double x0, double z0, double x1, double z1) {
        double len = Math.hypot(x1 - x0, z1 - z0);
        for (double t = 0; t <= len; t += 2.0D) {
            double f = t / Math.max(0.001D, len);
            stones.add(BlockPos.asLong((int) Math.round(x0 + (x1 - x0) * f), 0, (int) Math.round(z0 + (z1 - z0) * f)));
        }
    }

    private static void place(ServerLevel level, GrietaProgress team, BlockPos pos, BlockState state) {
        boolean known = false;
        long key = pos.asLong();
        for (Tag t : team.savedBlocks) {
            if (((CompoundTag) t).getLong("pos") == key) { known = true; break; }
        }
        if (!known) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("pos", key);
            tag.put("state", NbtUtils.writeBlockState(level.getBlockState(pos)));
            team.savedBlocks.add(tag);
        }
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    /** Deja el piso como estaba antes de la lava. */
    public static void restoreBlocks(ServerLevel level, GrietaProgress team) {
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

    private static void tickLava(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        long time = level.getGameTime();
        int floor = team.floor;
        // Runas: parate encima un segundo
        for (int i = 0; i < team.runes.size(); i++) {
            BlockPos rune = team.runes.get(i);
            if (team.runeProgress[i] >= RUNE_TICKS) continue;
            double cx = rune.getX() + 0.5D, cz = rune.getZ() + 0.5D;
            boolean on = false;
            for (ServerPlayer p : players) {
                double dx = p.getX() - cx, dz = p.getZ() - cz;
                if (dx * dx + dz * dz <= 2.6D && p.getY() >= rune.getY() + 0.5D && p.getY() <= rune.getY() + 3.0D) on = true;
            }
            if (on) {
                team.runeProgress[i] += 5;
                com.zombicity.fx.Particles.send(level, ParticleTypes.ENCHANT, cx, rune.getY() + 1.5D, cz, 10, 0.4D, 0.4D, 0.4D, 0.5D);
                if (team.runeProgress[i] >= RUNE_TICKS) {
                    team.objLeft--;
                    level.setBlock(rune, Blocks.VERDANT_FROGLIGHT.defaultBlockState(), Block.UPDATE_CLIENTS);
                    RuneCircle.spawn(level, cx, rune.getY() + 1, cz, 2.0F, 0x5CFF7A, 40);
                    com.zombicity.fx.Particles.send(level, ParticleTypes.HAPPY_VILLAGER, cx, rune.getY() + 1.5D, cz, 20, 0.6D, 0.6D, 0.6D, 0.0D);
                    level.playSound(null, rune, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.4F);
                    Component msg = Component.translatable("zombicity.objective.lava.rune", RUNES - team.objLeft, RUNES).withStyle(ChatFormatting.GOLD);
                    for (ServerPlayer p : players) p.displayClientMessage(msg, true);
                }
                team.setDirty();
            }
            if (time % 20 < 5) {
                RuneCircle.spawn(level, cx, rune.getY() + 1, cz, 1.5F, RUNE_COLOR, 24);
                com.zombicity.fx.Particles.send(level, ParticleTypes.END_ROD, cx, rune.getY() + 2.5D, cz, 3, 0.05D, 1.0D, 0.05D, 0.0D);
            }
        }
        // Chorros de fuego: al que esta cruzando, un poco adelante de donde va
        float damage = 3.0F + floor / 10.0F;
        if (time % 40 < 5) {
            for (ServerPlayer p : players) {
                double d2 = p.getX() * p.getX() + p.getZ() * p.getZ();
                if (d2 > (LAVA_R + 2) * (LAVA_R + 2)) continue;
                Vec3 lead = p.position().add(p.getDeltaMovement().multiply(8, 0, 8));
                Strikes.add(level, new Vec3(lead.x, TowerLayout.floorBaseY(floor) + 2, lead.z), 1.5F, 22, damage, TRAP_COLOR, Strikes.Style.FIRE, null,
                        pl -> pl.setSecondsOnFire(3));
            }
        }
        if (time % 30 < 5 && !team.runes.isEmpty()) {
            BlockPos r = team.runes.get(level.random.nextInt(team.runes.size()));
            double a = level.random.nextDouble() * Math.PI * 2;
            Strikes.add(level, new Vec3(r.getX() + 0.5D + Math.cos(a) * 2.5D, r.getY() + 1, r.getZ() + 0.5D + Math.sin(a) * 2.5D), 1.5F, 26, damage,
                    TRAP_COLOR, Strikes.Style.FIRE, null, pl -> pl.setSecondsOnFire(3));
        }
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
