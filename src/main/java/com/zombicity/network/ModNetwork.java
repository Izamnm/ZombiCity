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
    private static final String VERSION = "1";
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
    }

    public static void sendOpenStair(ServerPlayer player, int stairFloor) {
        // Jugadores falsos (de pruebas o de otros mods) no tienen conexion real
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.connection == null
                || player.connection.connection.channel() == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenStairPacket(stairFloor));
    }

    public static void sendShards(ServerPlayer player, int shards) {
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.connection == null
                || player.connection.connection.channel() == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ShardsPacket(shards));
    }

    /** Cuantos Pedazos de Grieta (puntos) tiene el jugador. */
    public record ShardsPacket(int shards) {
        static void encode(ShardsPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.shards);
        }

        static ShardsPacket decode(FriendlyByteBuf buf) {
            return new ShardsPacket(buf.readVarInt());
        }

        static void handle(ShardsPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ClientGrietaState.setShards(msg.shards, System.currentTimeMillis() / 50L);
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
