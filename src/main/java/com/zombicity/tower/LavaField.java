package com.zombicity.tower;

import com.zombicity.entity.RuneCircle;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * El cruce de lava, que cambia mientras lo cruzas:
 * - Las piedras del camino se agrietan si te quedas parado y se hunden; vuelven a salir a los 3 segundos.
 *   El centro, las plataformas de las runas y la orilla son firmes.
 * - Con cada runa activada la lava se enoja: su plataforma se hunde y el camino cambia de forma. Con 1 runa empiezan
 *   los geiseres; con 2, un brazo de fuego que gira alrededor del centro.
 * - De vez en cuando aparece una brasa dorada en una piedra: quien la pise gana pedazos para todo el equipo.
 * - Caer no es la muerte: la lava te quita vida una vez y te escupe a la orilla (ni la resistencia al fuego sirve para nadar).
 * Con 3 o mas jugadores son 4 runas.
 */
public final class LavaField {
    /** Radio del lago. */
    public static final int R = 9;
    public static final int RUNE_TICKS = 20;
    /** Ticks parado en una piedra antes de que empiece a agrietarse, lo que tarda en hundirse y en volver. */
    public static final int STAND = 15, CRACK = 20, SUNK = 60;
    private static final double RUNE_DIST = 6.0D;
    private static final int RUNE_COLOR = 0xFFAA33, TRAP_COLOR = 0xFF5A1A, EMBER_COLOR = 0xFFD24A;
    private static final BlockState STONE = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState CRACKED = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();

    public enum Phase { FIRM, CRACKING, SUNK }

    /** Una piedra del camino. */
    static final class Stone {
        final BlockPos pos;
        Phase phase = Phase.FIRM;
        int timer;
        int stood;
        /** El camino cambio: cuando se hunda ya no vuelve. */
        boolean leaving;

        Stone(BlockPos pos) {
            this.pos = pos;
        }
    }

    private final int ox, y;
    private final Map<Long, Stone> stones = new HashMap<>();
    /** Centro y plataformas de runas: no se hunden por pisarlas. */
    private final Set<Long> firm = new HashSet<>();
    private final Set<Long> saved = new HashSet<>();
    private final Map<UUID, Integer> spat = new HashMap<>();
    private double arm;
    @Nullable
    private BlockPos ember;
    private int emberLeft, embersFound, embersSpawned;

    private LavaField(GrietaProgress team, int floor) {
        ox = team.originX();
        y = TowerLayout.floorBaseY(floor) + 1;
    }

    // ------------------------------------------------------------------ armar el lago

    /** Llena de lava el centro del piso y pone el camino y las runas. Todo lo que cambia queda apuntado para restaurarlo. */
    static void build(ServerLevel level, GrietaProgress team, int floor) {
        LavaField f = new LavaField(team, floor);
        RandomSource random = level.random;
        team.lava = f;
        team.savedBlocks.clear();
        team.runes.clear();
        int n = team.teamSize >= 3 ? 4 : 3;
        double a0 = random.nextDouble() * Math.PI * 2;
        f.platform(0, 0);
        for (int k = 0; k < n; k++) {
            double a = a0 + k * Math.PI * 2 / n;
            int rx = (int) Math.round(Math.cos(a) * RUNE_DIST), rz = (int) Math.round(Math.sin(a) * RUNE_DIST);
            f.platform(rx, rz);
            team.runes.add(new BlockPos(f.ox + rx, f.y, rz));
        }
        team.runeProgress = new int[n];
        Set<Long> path = f.path(team, 0.0D, 2.0D);

        BlockState curb = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = -R - 1; x <= R + 1; x++) {
            for (int z = -R - 1; z <= R + 1; z++) {
                BlockPos pos = new BlockPos(f.ox + x, f.y, z);
                if (inside(x, z)) {
                    long key = pos.asLong();
                    boolean stone = path.contains(key) && !f.firm.contains(key);
                    if (stone) f.stones.put(key, new Stone(pos));
                    f.place(level, team, pos, stone || f.firm.contains(key) ? STONE : LAVA);
                    for (int up = 1; up <= 2; up++) {
                        if (!level.getBlockState(pos.above(up)).isAir()) f.place(level, team, pos.above(up), air);
                    }
                } else if (inside(x + 1, z) || inside(x - 1, z) || inside(x, z + 1) || inside(x, z - 1)) {
                    f.place(level, team, pos, curb);
                }
            }
        }
        for (BlockPos rune : team.runes) f.place(level, team, rune, Blocks.SHROOMLIGHT.defaultBlockState());
        team.setDirty();
    }

    private static boolean inside(int x, int z) {
        return x * x + z * z <= R * R;
    }

    private long key(int x, int z) {
        return BlockPos.asLong(ox + x, y, z);
    }

    private void platform(int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) firm.add(key(cx + dx, cz + dz));
    }

    /**
     * El camino: de la orilla a cada runa, de cada runa al centro, y otra entrada desde la orilla a media vuelta.
     * {@code turn}: cuanto gira la entrada; {@code gap}: distancia entre piedras.
     */
    private Set<Long> path(GrietaProgress team, double turn, double gap) {
        Set<Long> set = new HashSet<>();
        int n = team.runes.size();
        for (int k = 0; k < n; k++) {
            double rx = team.runes.get(k).getX() - ox, rz = team.runes.get(k).getZ();
            double a = Math.atan2(rz, rx);
            line(set, Math.cos(a + turn) * (R + 0.5D), Math.sin(a + turn) * (R + 0.5D), rx, rz, gap);
            line(set, rx, rz, 0, 0, gap);
            double b = a + turn + Math.PI / n;
            line(set, Math.cos(b) * (R + 0.5D), Math.sin(b) * (R + 0.5D), 0, 0, gap);
        }
        return set;
    }

    private void line(Set<Long> set, double x0, double z0, double x1, double z1, double gap) {
        double len = Math.hypot(x1 - x0, z1 - z0);
        for (double t = 0; t <= len; t += gap) {
            double f = t / Math.max(0.001D, len);
            int x = (int) Math.round(x0 + (x1 - x0) * f), z = (int) Math.round(z0 + (z1 - z0) * f);
            if (inside(x, z)) set.add(key(x, z));
        }
    }

    private void place(ServerLevel level, GrietaProgress team, BlockPos pos, BlockState state) {
        if (saved.add(pos.asLong())) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("pos", pos.asLong());
            tag.put("state", NbtUtils.writeBlockState(level.getBlockState(pos)));
            team.savedBlocks.add(tag);
            team.setDirty();
        }
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    // ------------------------------------------------------------------ cada 5 ticks

    static void tick(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        if (team.lava == null) {
            // El servidor se reinicio a medio cruce: se deja el piso como estaba y se empieza de nuevo
            Objectives.restoreBlocks(level, team);
            build(level, team, team.floor);
            team.objLeft = team.objTotal = team.runes.size();
            team.setDirty();
        }
        LavaField f = team.lava;
        f.tickStones(level, team, players);
        f.tickRunes(level, team, players);
        if (team.objLeft <= 0) return;
        f.tickEmber(level, team, players);
        f.tickTraps(level, team, players);
    }

    @Nullable
    private Stone under(ServerPlayer p) {
        if (p.getY() < y + 0.5D || p.getY() > y + 1.6D) return null;
        return stones.get(BlockPos.asLong(Mth.floor(p.getX()), y, Mth.floor(p.getZ())));
    }

    private void tickStones(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        Set<Stone> stood = new HashSet<>();
        for (ServerPlayer p : players) {
            Stone s = under(p);
            if (s != null && p.onGround()) stood.add(s);
        }
        List<Long> gone = new ArrayList<>();
        for (Map.Entry<Long, Stone> e : stones.entrySet()) {
            Stone s = e.getValue();
            double cx = s.pos.getX() + 0.5D, cz = s.pos.getZ() + 0.5D;
            switch (s.phase) {
                case FIRM -> {
                    if (stood.contains(s)) s.stood += 5;
                    else s.stood = Math.max(0, s.stood - 5);
                    if (s.stood >= STAND || s.leaving && s.timer-- <= 0) {
                        s.phase = Phase.CRACKING;
                        s.timer = CRACK;
                        place(level, team, s.pos, CRACKED);
                        level.playSound(null, s.pos, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.BLOCKS, 0.8F, 0.7F);
                    }
                }
                case CRACKING -> {
                    com.zombicity.fx.Particles.send(level, ParticleTypes.SMOKE, cx, y + 1.05D, cz, 3, 0.3D, 0.02D, 0.3D, 0.01D);
                    com.zombicity.fx.Particles.send(level, ParticleTypes.FLAME, cx, y + 1.02D, cz, 1, 0.4D, 0.0D, 0.4D, 0.0D);
                    if ((s.timer -= 5) <= 0) {
                        s.phase = Phase.SUNK;
                        s.timer = SUNK;
                        place(level, team, s.pos, LAVA);
                        com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, cx, y + 1.0D, cz, 3, 0.2D, 0.0D, 0.2D, 0.0D);
                        level.playSound(null, s.pos, SoundEvents.BUCKET_FILL_LAVA, SoundSource.BLOCKS, 0.7F, 0.8F);
                        if (s.leaving) gone.add(e.getKey());
                    }
                }
                case SUNK -> {
                    if ((s.timer -= 5) <= 0) {
                        s.phase = Phase.FIRM;
                        s.stood = 0;
                        place(level, team, s.pos, STONE);
                        com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, cx, y + 1.1D, cz, 4, 0.2D, 0.1D, 0.2D, 0.01D);
                    }
                }
            }
        }
        gone.forEach(stones::remove);
        if (ember != null && !isFirmStone(ember)) ember = null;
    }

    private boolean isFirmStone(BlockPos pos) {
        Stone s = stones.get(pos.asLong());
        return s != null && s.phase != Phase.SUNK;
    }

    /** Runas: parate encima un segundo. */
    private void tickRunes(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        long time = level.getGameTime();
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
                if (team.runeProgress[i] >= RUNE_TICKS) activated(level, team, players, rune, cx, cz);
                team.setDirty();
            }
            if (time % 20 < 5) {
                RuneCircle.spawn(level, cx, rune.getY() + 1, cz, 1.5F, RUNE_COLOR, 24);
                com.zombicity.fx.Particles.send(level, ParticleTypes.END_ROD, cx, rune.getY() + 2.5D, cz, 3, 0.05D, 1.0D, 0.05D, 0.0D);
            }
        }
    }

    private void activated(ServerLevel level, GrietaProgress team, List<ServerPlayer> players, BlockPos rune, double cx, double cz) {
        team.objLeft--;
        place(level, team, rune, Blocks.VERDANT_FROGLIGHT.defaultBlockState());
        RuneCircle.spawn(level, cx, rune.getY() + 1, cz, 2.0F, 0x5CFF7A, 40);
        com.zombicity.fx.Particles.send(level, ParticleTypes.HAPPY_VILLAGER, cx, rune.getY() + 1.5D, cz, 20, 0.6D, 0.6D, 0.6D, 0.0D);
        level.playSound(null, rune, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.4F);
        int done = team.objTotal - team.objLeft;
        Component msg = Component.translatable("zombicity.objective.lava.rune", done, team.objTotal).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : players) p.displayClientMessage(msg, true);
        if (team.objLeft <= 0) return;

        // La lava se enoja: el camino cambia de forma. Primero sale el nuevo y despues se va el viejo
        String angry = done == 1 ? "zombicity.objective.lava.geysers" : done == 2 ? "zombicity.objective.lava.arm" : null;
        for (ServerPlayer p : players) {
            if (angry != null) p.displayClientMessage(Component.translatable(angry).withStyle(ChatFormatting.RED), false);
            level.playSound(null, p.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
        double turn = (level.random.nextBoolean() ? 1 : -1) * (0.35D + level.random.nextDouble() * 0.35D);
        Set<Long> next = path(team, turn, team.floor >= 30 ? 2.5D : 2.0D);
        for (Stone s : stones.values()) {
            boolean stays = next.contains(s.pos.asLong());
            s.leaving = !stays;
            if (!stays) s.timer = s.phase == Phase.FIRM ? 8 + level.random.nextInt(6) : s.timer;
        }
        stones.values().removeIf(s -> s.leaving && s.phase == Phase.SUNK);
        for (long key : next) {
            if (firm.contains(key) || stones.containsKey(key)) continue;
            Stone s = new Stone(BlockPos.of(key));
            stones.put(key, s);
            place(level, team, s.pos, STONE);
            com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, s.pos.getX() + 0.5D, y + 1.1D, s.pos.getZ() + 0.5D, 3, 0.2D, 0.1D, 0.2D, 0.01D);
        }
        // La plataforma de la runa ya usada tambien se hunde, menos lo que es del camino nuevo
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = rune.offset(dx, 0, dz);
                long key = pos.asLong();
                if (sharedPlatform(team, key, rune)) continue;
                firm.remove(key);
                Stone s = new Stone(pos);
                s.leaving = !next.contains(key);
                s.timer = 12;
                stones.put(key, s);
            }
        }
    }

    /** Ese bloque tambien es del centro o de otra runa que falta: no se toca. */
    private boolean sharedPlatform(GrietaProgress team, long key, BlockPos used) {
        BlockPos p = BlockPos.of(key);
        if (Math.abs(p.getX() - ox) <= 1 && Math.abs(p.getZ()) <= 1) return true;
        for (int i = 0; i < team.runes.size(); i++) {
            BlockPos r = team.runes.get(i);
            if (r.equals(used) || team.runeProgress[i] >= RUNE_TICKS) continue;
            if (Math.abs(p.getX() - r.getX()) <= 1 && Math.abs(p.getZ() - r.getZ()) <= 1) return true;
        }
        return false;
    }

    /** Brasa dorada: aparece en una piedra del camino y dura 10 s. Quien la pise gana pedazos para todos. */
    private void tickEmber(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        if (ember == null) {
            if (embersSpawned >= 4 + team.teamSize || level.getGameTime() % 120 >= 5) return;
            List<Stone> options = new ArrayList<>();
            for (Stone s : stones.values()) if (s.phase == Phase.FIRM && !s.leaving && s.stood == 0) options.add(s);
            if (options.isEmpty()) return;
            ember = options.get(level.random.nextInt(options.size())).pos;
            emberLeft = 200;
            embersSpawned++;
            level.playSound(null, ember, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 1.2F);
        }
        double cx = ember.getX() + 0.5D, cz = ember.getZ() + 0.5D;
        if (emberLeft % 20 == 0) RuneCircle.spawn(level, cx, y + 1, cz, 0.7F, EMBER_COLOR, 24);
        com.zombicity.fx.Particles.send(level, ParticleTypes.WAX_ON, cx, y + 1.5D, cz, 3, 0.2D, 0.3D, 0.2D, 0.0D);
        for (ServerPlayer p : players) {
            double dx = p.getX() - cx, dz = p.getZ() - cz;
            if (dx * dx + dz * dz > 0.9D || p.getY() < y + 0.5D || p.getY() > y + 2.2D) continue;
            embersFound++;
            int n = emberValue(team.floor);
            for (ServerPlayer o : players) {
                ShardWallet.add(o, n);
                o.displayClientMessage(Component.translatable("zombicity.objective.lava.ember", n).withStyle(ChatFormatting.GOLD), true);
            }
            com.zombicity.fx.Particles.send(level, ParticleTypes.TOTEM_OF_UNDYING, cx, y + 1.5D, cz, 14, 0.3D, 0.3D, 0.3D, 0.15D);
            level.playSound(null, ember, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.6F);
            ember = null;
            return;
        }
        if ((emberLeft -= 5) <= 0) ember = null;
    }

    /** Pedazos por brasa: un 15% de lo que paga el piso. */
    public static int emberValue(int floor) {
        return Math.max(1, Math.round(Objectives.reward(floor, 1.5D) * 0.15F));
    }

    private void tickTraps(ServerLevel level, GrietaProgress team, List<ServerPlayer> players) {
        long time = level.getGameTime();
        int done = team.objTotal - team.objLeft;
        float damage = 3.0F + team.floor / 10.0F;
        // Siempre: un chorro de fuego un poco adelante de quien esta cruzando
        if (time % 50 < 5) {
            for (ServerPlayer p : players) {
                if (!overLake(p)) continue;
                Vec3 lead = p.position().add(p.getDeltaMovement().multiply(8, 0, 8));
                Strikes.add(level, new Vec3(lead.x, y + 1, lead.z), 1.5F, 22, damage, TRAP_COLOR, Strikes.Style.FIRE, null, pl -> pl.setSecondsOnFire(3));
            }
        }
        // 1 runa: geiseres por todo el lago (lanzan hacia arriba)
        if (done >= 1 && time % 25 < 5) {
            for (int i = 0; i < 1 + team.teamSize / 2; i++) {
                double a = level.random.nextDouble() * Math.PI * 2, r = 2.8D + level.random.nextDouble() * (R - 3.3D);
                Vec3 at = new Vec3(ox + 0.5D + Math.cos(a) * r, y + 1, 0.5D + Math.sin(a) * r);
                com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, at.x, at.y, at.z, 4, 0.4D, 0.1D, 0.4D, 0.0D);
                Strikes.add(level, at, 1.4F, 26, damage, TRAP_COLOR, Strikes.Style.FIRE, null, pl -> {
                    pl.setSecondsOnFire(2);
                    pl.setDeltaMovement(pl.getDeltaMovement().add(0, 0.55D, 0));
                    pl.hurtMarked = true;
                });
            }
        }
        // 2 runas: un brazo de fuego gira alrededor del centro (dos, desde el piso 60)
        if (done >= 2 && time % 10 < 5) {
            arm += 0.22D;
            for (int k = 0; k < (team.floor >= 60 ? 2 : 1); k++) {
                double a = arm + k * Math.PI;
                for (double r = 3.4D; r < R; r += 1.9D) {
                    Strikes.add(level, new Vec3(ox + 0.5D + Math.cos(a) * r, y + 1, 0.5D + Math.sin(a) * r), 1.1F, 20, damage * 0.7F, TRAP_COLOR,
                            Strikes.Style.FIRE, null, pl -> pl.setSecondsOnFire(2));
                }
            }
        }
    }

    private boolean overLake(ServerPlayer p) {
        double dx = p.getX() - ox - 0.5D, dz = p.getZ() - 0.5D;
        return dx * dx + dz * dz <= (R + 1) * (R + 1);
    }

    // ------------------------------------------------------------------ caer

    /** El jugador esta sobre el lago de su equipo. */
    public static boolean covers(ServerPlayer p) {
        if (!ModWorldGen.isGrieta(p.level())) return false;
        LavaField f = GrietaProgress.of(p).lava;
        return f != null && f.overLake(p) && p.getY() > f.y - 1 && p.getY() < f.y + 8;
    }

    /** Cada tick: a quien toque la lava, un golpe y a la orilla. */
    public static void tickPlayers(ServerLevel level) {
        for (ServerPlayer p : List.copyOf(level.players())) {
            if (!TowerManager.plays(p) || !p.isAlive() || !covers(p)) continue;
            if (!p.isInLava() && !level.getFluidState(p.blockPosition()).is(net.minecraft.tags.FluidTags.LAVA)) continue;
            GrietaProgress team = GrietaProgress.of(p);
            team.lava.spit(level, team, p);
        }
    }

    private void spit(ServerLevel level, GrietaProgress team, ServerPlayer p) {
        com.zombicity.fx.Particles.send(level, ParticleTypes.LAVA, p.getX(), y + 1, p.getZ(), 12, 0.4D, 0.2D, 0.4D, 0.0D);
        level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.PLAYERS, 0.8F, 0.8F);
        Vec3 shore = shore(level, p.getX() - ox - 0.5D, p.getZ() - 0.5D);
        p.teleportTo(level, shore.x, shore.y, shore.z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        p.clearFire();
        level.playSound(null, p.blockPosition(), SoundEvents.LAVA_POP, SoundSource.PLAYERS, 1.0F, 0.7F);
        int now = level.getServer().getTickCount();
        Integer last = spat.put(p.getUUID(), now);
        if (last != null && now - last < 20) return;
        p.displayClientMessage(Component.translatable("zombicity.objective.lava.spit").withStyle(ChatFormatting.RED), true);
        p.invulnerableTime = 0;
        p.hurt(level.damageSources().magic(), fallDamage(team.floor));
    }

    /** 4 de vida al principio y hasta 14 en el piso 100: duele, pero no mata de un golpe. */
    public static float fallDamage(int floor) {
        return 4.0F + floor / 10.0F;
    }

    /** El punto de la orilla mas cercano donde cabe un jugador. */
    private Vec3 shore(ServerLevel level, double dx, double dz) {
        double a = Math.atan2(dz, dx);
        for (int i = 0; i < 24; i++) {
            double b = a + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 12;
            double x = ox + 0.5D + Math.cos(b) * (R + 2.6D), z = 0.5D + Math.sin(b) * (R + 2.6D);
            BlockPos at = BlockPos.containing(x, y, z);
            if (level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()
                    && level.getFluidState(at).isEmpty()) {
                return new Vec3(at.getX() + 0.5D, y, at.getZ() + 0.5D);
            }
        }
        // (no deberia pasar) el centro, que siempre es firme
        return new Vec3(ox + 0.5D, y + 1, 0.5D);
    }

    // ------------------------------------------------------------------ para las pruebas

    public int stoneCount(Phase phase) {
        return (int) stones.values().stream().filter(s -> s.phase == phase).count();
    }

    /** Una piedra firme del camino (null si no hay). */
    @Nullable
    public BlockPos anyStone() {
        for (Stone s : stones.values()) if (s.phase == Phase.FIRM && !s.leaving) return s.pos;
        return null;
    }
}
