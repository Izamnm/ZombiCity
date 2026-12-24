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

    private static volatile int[] stats = new int[0];

    /** Nivel de una mejora del jugador local (lo manda el servidor). */
    public static int stat(int ordinal) {
        int[] s = stats;
        return ordinal < s.length ? s[ordinal] : 0;
    }

    static void setStats(int[] value) {
        stats = value;
    }

    // ---- rama de habilidades
    private static volatile int[] skills = new int[0];
    private static volatile int equipped = -1, bestFloor, cooldownTotal;
    private static volatile boolean awake, mark;
    /** Momento (en ticks del reloj, System.currentTimeMillis()/50) en que termina la espera. */
    private static volatile long readyAt;

    public static int skill(int ordinal) {
        int[] s = skills;
        return ordinal < s.length ? s[ordinal] : 0;
    }

    public static int equipped() { return equipped; }
    public static int bestFloor() { return bestFloor; }
    public static boolean awake() { return awake; }
    public static boolean mark() { return mark; }
    public static int cooldownTotal() { return cooldownTotal; }

    /** Ticks que le faltan a la espera (con decimales para que la barra baje suave). */
    public static float cooldownLeft(float partialTick) {
        return Math.max(0, readyAt - System.currentTimeMillis() / 50.0F);
    }

    static void setSkills(int[] levels, int eq, int best, boolean awakened, int cooldown, int total, boolean hasMark) {
        skills = levels;
        equipped = eq;
        bestFloor = best;
        awake = awakened;
        cooldownTotal = Math.max(1, total);
        readyAt = System.currentTimeMillis() / 50L + cooldown;
        mark = hasMark;
    }

    /** Al salir de un mundo o servidor se olvida todo (el siguiente manda lo suyo al entrar). */
    public static void reset() {
        skills = new int[0];
        equipped = -1;
        bestFloor = 0;
        awake = false;
        mark = false;
        readyAt = 0;
        openStairFloor = -1;
        shards = 0;
        gained = 0;
        gainedAt = -1000;
        stats = new int[0];
    }

    public static int openStairFloor() {
        return openStairFloor;
    }

    static void setOpenStairFloor(int floor) {
        openStairFloor = floor;
    }
}
