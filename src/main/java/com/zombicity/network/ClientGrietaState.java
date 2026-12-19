package com.zombicity.network;

/** Lo que el cliente sabe de su propia subida (para predecir el choque con los sellos). */
public final class ClientGrietaState {
    private static volatile int openStairFloor = -1;

    private ClientGrietaState() {}

    public static int openStairFloor() {
        return openStairFloor;
    }

    static void setOpenStairFloor(int floor) {
        openStairFloor = floor;
    }
}
