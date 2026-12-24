package com.zombicity.network;

import com.zombicity.ZombiCity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class ModNetwork {
    private static final String VERSION = "7";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ZombiCity.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(OpenStairPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenStairPacket::encode)
                .decoder(OpenStairPacket::decode)
                .consumerMainThread(OpenStairPacket::handle)
                .add();
        CHANNEL.messageBuilder(TeamPacket.class, 7, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TeamPacket::encode)
                .decoder(TeamPacket::decode)
                .consumerMainThread(TeamPacket::handle)
                .add();
        CHANNEL.messageBuilder(TeamActionPacket.class, 8, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TeamActionPacket::encode)
                .decoder(TeamActionPacket::decode)
                .consumerMainThread(TeamActionPacket::handle)
                .add();
        CHANNEL.messageBuilder(ShardsPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShardsPacket::encode)
                .decoder(ShardsPacket::decode)
                .consumerMainThread(ShardsPacket::handle)
                .add();
        CHANNEL.messageBuilder(PrefsPacket.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PrefsPacket::encode)
                .decoder(PrefsPacket::decode)
                .consumerMainThread(PrefsPacket::handle)
                .add();
        CHANNEL.messageBuilder(ComboPacket.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ComboPacket::encode)
                .decoder(ComboPacket::decode)
                .consumerMainThread(ComboPacket::handle)
                .add();
        CHANNEL.messageBuilder(KillCountPacket.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(KillCountPacket::encode)
                .decoder(KillCountPacket::decode)
                .consumerMainThread(KillCountPacket::handle)
                .add();
        CHANNEL.messageBuilder(SkillsPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SkillsPacket::encode)
                .decoder(SkillsPacket::decode)
                .consumerMainThread(SkillsPacket::handle)
                .add();
        CHANNEL.messageBuilder(SkillActionPacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SkillActionPacket::encode)
                .decoder(SkillActionPacket::decode)
                .consumerMainThread(SkillActionPacket::handle)
                .add();
    }

    public static void sendTeam(ServerPlayer player, TeamPacket packet) {
        if (canSend(player)) CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    /** El cliente pide algo de la pantalla de equipo. */
    public static void sendTeamAction(int action, @javax.annotation.Nullable java.util.UUID target, String name) {
        CHANNEL.sendToServer(new TeamActionPacket(action, target == null ? new java.util.UUID(0, 0) : target, name));
    }

    /** Lo que muestra la pantalla de equipo: tu equipo, los demas jugadores del mundo y tus invitaciones. */
    /** {@code entered}: ya entro alguna vez a La Grieta. Si no, la pantalla solo habla de "equipo" (sin spoilers). */
    public record TeamPacket(boolean entered, boolean shared, int max, String leader, boolean isLeader, int maxCleared, int corruption, int floor,
                             java.util.List<Member> members, java.util.List<Member> others, java.util.List<Pending> invites) {
        /** {@code teamSize}: cuantos son en el equipo de ese jugador (solo importa en {@code others}). */
        public record Member(java.util.UUID id, String name, boolean online, boolean leader, boolean inside, int teamSize, boolean invited) {
            static void encode(FriendlyByteBuf buf, Member m) {
                buf.writeUUID(m.id);
                buf.writeUtf(m.name, 64);
                buf.writeByte((m.online ? 1 : 0) | (m.leader ? 2 : 0) | (m.inside ? 4 : 0) | (m.invited ? 8 : 0));
                buf.writeVarInt(m.teamSize);
            }

            static Member decode(FriendlyByteBuf buf) {
                java.util.UUID id = buf.readUUID();
                String name = buf.readUtf(64);
                int flags = buf.readByte();
                return new Member(id, name, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, buf.readVarInt(), (flags & 8) != 0);
            }
        }

        /** Invitacion pendiente: quien, cuantos son y ticks que le quedan. */
        public record Pending(String from, int size, int left) {
            static void encode(FriendlyByteBuf buf, Pending p) {
                buf.writeUtf(p.from, 64);
                buf.writeVarInt(p.size);
                buf.writeVarInt(p.left);
            }

            static Pending decode(FriendlyByteBuf buf) {
                return new Pending(buf.readUtf(64), buf.readVarInt(), buf.readVarInt());
            }
        }

        static void encode(TeamPacket msg, FriendlyByteBuf buf) {
            buf.writeBoolean(msg.entered);
            buf.writeBoolean(msg.shared);
            buf.writeVarInt(msg.max);
            buf.writeUtf(msg.leader, 64);
            buf.writeBoolean(msg.isLeader);
            buf.writeVarInt(msg.maxCleared);
            buf.writeVarInt(msg.corruption);
            buf.writeVarInt(msg.floor);
            buf.writeCollection(msg.members, Member::encode);
            buf.writeCollection(msg.others, Member::encode);
            buf.writeCollection(msg.invites, Pending::encode);
        }

        static TeamPacket decode(FriendlyByteBuf buf) {
            return new TeamPacket(buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readUtf(64), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readList(Member::decode), buf.readList(Member::decode), buf.readList(Pending::decode));
        }

        static void handle(TeamPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setTeam(msg);
            ctx.get().setPacketHandled(true);
        }
    }

    public record TeamActionPacket(int action, java.util.UUID target, String name) {
        public static final int REFRESH = 0, INVITE = 1, ACCEPT = 2, DECLINE = 3, LEAVE = 4, KICK = 5;

        static void encode(TeamActionPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.action);
            buf.writeUUID(msg.target);
            buf.writeUtf(msg.name, 64);
        }

        static TeamActionPacket decode(FriendlyByteBuf buf) {
            return new TeamActionPacket(buf.readVarInt(), buf.readUUID(), buf.readUtf(64));
        }

        static void handle(TeamActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            ctx.get().setPacketHandled(true);
            if (player == null) return;
            var teams = com.zombicity.tower.GrietaTeams.get(player.server);
            switch (msg.action) {
                case REFRESH -> teams.sync(player);
                case INVITE -> teams.invite(player, player.server.getPlayerList().getPlayer(msg.target));
                case ACCEPT -> teams.accept(player, msg.name.isEmpty() ? null : msg.name);
                case DECLINE -> teams.decline(player, msg.name.isEmpty() ? null : msg.name);
                case LEAVE -> teams.leave(player);
                case KICK -> teams.kick(player, msg.target);
                default -> {}
            }
        }
    }

    public static void sendOpenStair(ServerPlayer player, int stairFloor) {
        // Jugadores falsos (de pruebas o de otros mods) no tienen conexion real
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.connection == null
                || player.connection.connection.channel() == null) return;
        int corruption = player.server == null ? 0 : com.zombicity.tower.GrietaProgress.of(player).corruption;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenStairPacket(stairFloor, corruption));
    }

    public static void sendShards(ServerPlayer player, int shards) {
        // los niveles y, al final, 1 si las mejoras ya van al doble (2 si completo la Grieta Corrupta pero le falta maxear algo)
        int n = com.zombicity.stats.PlayerStats.Stat.values().length;
        int[] stats = new int[n + 1];
        for (var stat : com.zombicity.stats.PlayerStats.Stat.values()) stats[stat.ordinal()] = com.zombicity.stats.PlayerStats.level(player, stat);
        stats[n] = com.zombicity.stats.PlayerStats.doubled(player) ? 1 : com.zombicity.stats.PlayerStats.ascended(player) ? 2 : 0;
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.connection == null
                || player.connection.connection.channel() == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ShardsPacket(shards, stats));
    }

    public static void sendSkills(ServerPlayer player, int[] levels, int equipped, int best, boolean awake, int cooldown, int total, boolean mark, boolean locked) {
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.connection == null
                || player.connection.connection.channel() == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SkillsPacket(levels, equipped, best, awake, cooldown, total, mark, locked));
    }

    private static boolean canSend(ServerPlayer player) {
        return !(player instanceof net.minecraftforge.common.util.FakePlayer) && player.connection != null
                && player.connection.connection.channel() != null;
    }

    public static void sendCombo(ServerPlayer player, int combo, int points, int rank, int left, int finalRank, int maxCombo) {
        if (canSend(player)) CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ComboPacket(combo, points, rank, left, finalRank, maxCombo));
    }

    public static void sendKillCount(ServerPlayer player, int kills, boolean heart) {
        if (canSend(player)) CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new KillCountPacket(kills, heart, com.zombicity.event.HeartCounter.goal()));
    }

    /** El cliente avisa su configuracion de accesibilidad (menos particulas, oscuridad suave). */
    public record PrefsPacket(boolean reducedParticles, boolean softDarkness) {
        static void encode(PrefsPacket msg, FriendlyByteBuf buf) {
            buf.writeBoolean(msg.reducedParticles);
            buf.writeBoolean(msg.softDarkness);
        }

        static PrefsPacket decode(FriendlyByteBuf buf) {
            return new PrefsPacket(buf.readBoolean(), buf.readBoolean());
        }

        static void handle(PrefsPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sender = ctx.get().getSender();
            if (sender != null) com.zombicity.fx.Particles.setPrefs(sender.getUUID(), msg.reducedParticles, msg.softDarkness);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Combo actual, puntos del piso, rango en vivo, ticks que le quedan al combo y (si >= 0) el rango final del piso. */
    public record ComboPacket(int combo, int points, int rank, int left, int finalRank, int maxCombo) {
        static void encode(ComboPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.combo);
            buf.writeVarInt(msg.points);
            buf.writeVarInt(msg.rank);
            buf.writeVarInt(msg.left);
            buf.writeVarInt(msg.finalRank + 1);
            buf.writeVarInt(msg.maxCombo);
        }

        static ComboPacket decode(FriendlyByteBuf buf) {
            return new ComboPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt() - 1, buf.readVarInt());
        }

        static void handle(ComboPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setCombo(msg.combo, msg.points, msg.rank, msg.left, msg.finalRank, msg.maxCombo);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Zombis que llevas en el mundo normal hacia el corazon seguro (100). */
    public record KillCountPacket(int kills, boolean heart, int goal) {
        static void encode(KillCountPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.kills);
            buf.writeBoolean(msg.heart);
            buf.writeVarInt(msg.goal);
        }

        static KillCountPacket decode(FriendlyByteBuf buf) {
            return new KillCountPacket(buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
        }

        static void handle(KillCountPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setKills(msg.kills, msg.heart, msg.goal);
            ctx.get().setPacketHandled(true);
        }
    }

    /** El cliente pide algo de la rama de habilidades. */
    public static void sendSkillAction(int action, int skill) {
        CHANNEL.sendToServer(new SkillActionPacket(action, skill));
    }

    /** Lo que sabe el jugador de la rama de habilidades (niveles, equipada, espera...). */
    public record SkillsPacket(int[] levels, int equipped, int best, boolean awake, int cooldown, int total, boolean mark, boolean locked) {
        static void encode(SkillsPacket msg, FriendlyByteBuf buf) {
            buf.writeVarIntArray(msg.levels);
            buf.writeVarInt(msg.equipped + 1);
            buf.writeVarInt(msg.best);
            buf.writeBoolean(msg.awake);
            buf.writeVarInt(msg.cooldown);
            buf.writeVarInt(msg.total);
            buf.writeBoolean(msg.mark);
            buf.writeBoolean(msg.locked);
        }

        static SkillsPacket decode(FriendlyByteBuf buf) {
            return new SkillsPacket(buf.readVarIntArray(32), buf.readVarInt() - 1, buf.readVarInt(), buf.readBoolean(),
                    buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean());
        }

        static void handle(SkillsPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setSkills(msg.levels, msg.equipped, msg.best, msg.awake, msg.cooldown, msg.total, msg.mark, msg.locked);
            ctx.get().setPacketHandled(true);
        }
    }

    /** 0 = usar la runa equipada (tecla V), 1 = aprender / mejorar, 2 = equipar. */
    public record SkillActionPacket(int action, int skill) {
        public static final int USE = 0, UPGRADE = 1, EQUIP = 2;

        static void encode(SkillActionPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.action);
            buf.writeVarInt(msg.skill + 1);
        }

        static SkillActionPacket decode(FriendlyByteBuf buf) {
            return new SkillActionPacket(buf.readVarInt(), buf.readVarInt() - 1);
        }

        static void handle(SkillActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            ctx.get().setPacketHandled(true);
            if (player == null) return;
            var skill = com.zombicity.skill.Skill.byIndex(msg.skill);
            switch (msg.action) {
                case USE -> com.zombicity.skill.PlayerSkills.use(player);
                case UPGRADE -> {
                    if (skill != null) com.zombicity.skill.PlayerSkills.upgrade(player, skill);
                }
                case EQUIP -> {
                    if (skill != null) com.zombicity.skill.PlayerSkills.equip(player, skill);
                }
                default -> {}
            }
        }
    }

    /** Cuantos Pedazos de Grieta (puntos) tiene el jugador, y sus niveles de mejora. */
    public record ShardsPacket(int shards, int[] stats) {
        static void encode(ShardsPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.shards);
            buf.writeVarIntArray(msg.stats);
        }

        static ShardsPacket decode(FriendlyByteBuf buf) {
            return new ShardsPacket(buf.readVarInt(), buf.readVarIntArray(16));
        }

        static void handle(ShardsPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setShards(msg.shards, System.currentTimeMillis() / 50L);
            ClientGrietaState.setStats(msg.stats);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Le dice al cliente que escalera puede atravesar (-1 = ninguna). */
    public record OpenStairPacket(int stairFloor, int corruption) {
        static void encode(OpenStairPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.stairFloor + 1);
            buf.writeVarInt(msg.corruption);
        }

        static OpenStairPacket decode(FriendlyByteBuf buf) {
            return new OpenStairPacket(buf.readVarInt() - 1, buf.readVarInt());
        }

        static void handle(OpenStairPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setOpenStairFloor(msg.stairFloor);
            ClientGrietaState.setCorruption(msg.corruption);
            ctx.get().setPacketHandled(true);
        }
    }
}
