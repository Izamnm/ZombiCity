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
    private static final String VERSION = "3";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ZombiCity.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(OpenStairPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenStairPacket::encode)
                .decoder(OpenStairPacket::decode)
                .consumerMainThread(OpenStairPacket::handle)
                .add();
        CHANNEL.messageBuilder(ShardsPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShardsPacket::encode)
                .decoder(ShardsPacket::decode)
                .consumerMainThread(ShardsPacket::handle)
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

    public static void sendOpenStair(ServerPlayer player, int stairFloor) {
        // Jugadores falsos (de pruebas o de otros mods) no tienen conexion real
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.connection == null
                || player.connection.connection.channel() == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenStairPacket(stairFloor));
    }

    public static void sendShards(ServerPlayer player, int shards) {
        int[] stats = new int[com.zombicity.stats.PlayerStats.Stat.values().length];
        for (var stat : com.zombicity.stats.PlayerStats.Stat.values()) stats[stat.ordinal()] = com.zombicity.stats.PlayerStats.level(player, stat);
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.connection == null
                || player.connection.connection.channel() == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ShardsPacket(shards, stats));
    }

    public static void sendSkills(ServerPlayer player, int[] levels, int equipped, int best, boolean awake, int cooldown, int total, boolean mark) {
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.connection == null
                || player.connection.connection.channel() == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SkillsPacket(levels, equipped, best, awake, cooldown, total, mark));
    }

    /** El cliente pide algo de la rama de habilidades. */
    public static void sendSkillAction(int action, int skill) {
        CHANNEL.sendToServer(new SkillActionPacket(action, skill));
    }

    /** Lo que sabe el jugador de la rama de habilidades (niveles, equipada, espera...). */
    public record SkillsPacket(int[] levels, int equipped, int best, boolean awake, int cooldown, int total, boolean mark) {
        static void encode(SkillsPacket msg, FriendlyByteBuf buf) {
            buf.writeVarIntArray(msg.levels);
            buf.writeVarInt(msg.equipped + 1);
            buf.writeVarInt(msg.best);
            buf.writeBoolean(msg.awake);
            buf.writeVarInt(msg.cooldown);
            buf.writeVarInt(msg.total);
            buf.writeBoolean(msg.mark);
        }

        static SkillsPacket decode(FriendlyByteBuf buf) {
            return new SkillsPacket(buf.readVarIntArray(32), buf.readVarInt() - 1, buf.readVarInt(), buf.readBoolean(),
                    buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
        }

        static void handle(SkillsPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setSkills(msg.levels, msg.equipped, msg.best, msg.awake, msg.cooldown, msg.total, msg.mark);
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
    public record OpenStairPacket(int stairFloor) {
        static void encode(OpenStairPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.stairFloor + 1);
        }

        static OpenStairPacket decode(FriendlyByteBuf buf) {
            return new OpenStairPacket(buf.readVarInt() - 1);
        }

        static void handle(OpenStairPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setOpenStairFloor(msg.stairFloor);
            ctx.get().setPacketHandled(true);
        }
    }
}
