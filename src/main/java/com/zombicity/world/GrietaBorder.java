package com.zombicity.world;

import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.border.WorldBorder;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * El borde del mundo (/worldborder) es del mundo normal, pero Minecraft lo copia a todas las dimensiones: en un servidor
 * con borde pequenno las torres de los equipos (a 1024 bloques una de otra) quedarian afuera y sus jugadores moririan.
 * En La Grieta no hay borde: se quita en el servidor y se le avisa a cada jugador al llegar.
 */
public final class GrietaBorder {
    private static final double SIZE = 5.9999968E7D;
    /** A quien ya se le mando el borde grande (en este viaje) y cual fue el del mundo normal en ese momento. */
    private static final Map<ServerPlayer, Double> SENT = new WeakHashMap<>();

    private GrietaBorder() {}

    public static void tick(ServerLevel grieta) {
        if (grieta.getGameTime() % 10 != 0) return;
        WorldBorder border = grieta.getWorldBorder();
        if (border.getSize() < SIZE || border.getCenterX() != 0 || border.getCenterZ() != 0) {
            border.setCenter(0, 0);
            border.setSize(SIZE);
        }
        WorldBorder normal = grieta.getServer().overworld().getWorldBorder();
        if (normal.getSize() >= SIZE && SENT.isEmpty()) return;
        // (si cambian el borde del mundo normal, el juego se lo manda a todos: hay que volver a avisar)
        double key = normal.getSize() * 31 + normal.getCenterX() + normal.getCenterZ() * 7;
        for (ServerPlayer p : grieta.players()) {
            Double before = SENT.get(p);
            if (before != null && before == key) continue;
            SENT.put(p, key);
            p.connection.send(new ClientboundInitializeBorderPacket(border));
        }
        SENT.keySet().removeIf(p -> p.level() != grieta);
    }
}
