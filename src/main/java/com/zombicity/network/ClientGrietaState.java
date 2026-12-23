package com.zombicity.network;

/** Lo que el cliente sabe de su propia subida (para predecir el choque con los sellos). */
public final class ClientGrietaState {
    private static volatile int openStairFloor = -1;

    private static volatile int shards;
    /** Para el "+N" del contador: cuanto se gano hace poco y cuando. */
    private static volatile int gained;
    private static volatile long gainedAt = -1000;

    private ClientGrietaState() {}

    public static int shards() {
        return shards;
    }

    public static int gained() {
        return gained;
    }

    public static long gainedAt() {
        return gainedAt;
    }

    static void setShards(int value, long now) {
        if (value > shards) {
            gained = now - gainedAt < 40 ? gained + value - shards : value - shards;
            gainedAt = now;
        }
        shards = value;
    }

    public static int openStairFloor() {
        return openStairFloor;
    }

    static void setOpenStairFloor(int floor) {
        openStairFloor = floor;
    }
}
