package com.zombicity.network;

/** Lo que el cliente sabe de su propia subida (para predecir el choque con los sellos). */
public final class ClientGrietaState {
    private static volatile int openStairFloor = -1;
    /** Nivel de corrupcion de La Grieta (0 = normal; 1+ = Grieta Corrupta, morada). */
    private static volatile int corruption;

    public static int corruption() { return corruption; }

    static void setCorruption(int value) { corruption = value; }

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

    /** Las mejoras del personaje ya van al doble (completo la Grieta Corrupta y maxeo todo). */
    public static boolean statsDoubled() {
        int[] s = stats;
        int n = com.zombicity.stats.PlayerStats.Stat.values().length;
        return s.length > n && s[n] == 1;
    }

    /** Completo la Grieta Corrupta pero le falta maxear algo para el doble. */
    public static boolean ascendedPending() {
        int[] s = stats;
        int n = com.zombicity.stats.PlayerStats.Stat.values().length;
        return s.length > n && s[n] == 2;
    }

    static void setStats(int[] value) {
        stats = value;
    }

    // ---- combos
    private static volatile int combo, comboPoints, comboRank, comboMax, lastRank = -1;
    private static volatile long comboEndsAt, lastRankAt = -10000, comboChangedAt;

    public static int combo() { return combo; }
    public static int comboPoints() { return comboPoints; }
    public static int comboRank() { return comboRank; }
    public static int comboMax() { return comboMax; }
    /** Ticks (con decimales) que le quedan al combo antes de cortarse. */
    public static float comboLeft() { return Math.max(0, -ticksSince(comboEndsAt)); }

    /**
     * Ticks (con decimales) desde el momento {@code tick} (en ticks del reloj: milisegundos / 50).
     * Se resta en long: con float los milisegundos de hoy pierden precision (saltos de ~2000 ticks).
     */
    public static float ticksSince(long tick) {
        long ms = System.currentTimeMillis();
        return (ms / 50L - tick) + (ms % 50L) / 50.0F;
    }
    public static long comboChangedAt() { return comboChangedAt; }
    public static int lastRank() { return lastRank; }
    public static long lastRankAt() { return lastRankAt; }

    public static void setCombo(int c, int points, int rank, int left, int finalRank, int max) {
        long now = System.currentTimeMillis() / 50L;
        if (c != combo) comboChangedAt = now;
        combo = c;
        comboPoints = points;
        comboRank = rank;
        comboMax = max;
        comboEndsAt = now + left;
        if (finalRank >= 0) {
            lastRank = finalRank;
            lastRankAt = now;
        } else if (c == 0 && points == 0) {
            // empezo un piso nuevo: se olvida el rango del anterior
            lastRank = -1;
        }
    }

    // ---- corazon de zombi seguro (zombis que llevas en el mundo normal)
    private static volatile int kills;
    private static volatile long killsAt = -10000;
    private static volatile boolean heartDropped;

    public static int kills() { return kills; }
    public static long killsAt() { return killsAt; }
    private static volatile int killsGoal = 100;
    public static int killsGoal() { return killsGoal; }
    public static boolean heartDropped() { return heartDropped; }

    public static void setKills(int k, boolean heart) {
        setKills(k, heart, killsGoal);
    }

    public static void setKills(int k, boolean heart, int goal) {
        killsGoal = Math.max(1, goal);
        kills = k;
        heartDropped = heart;
        killsAt = System.currentTimeMillis() / 50L;
    }

    // ---- rama de habilidades
    private static volatile int[] skills = new int[0];
    private static volatile int equipped = -1, bestFloor, cooldownTotal;
    private static volatile boolean awake, mark, swapLocked;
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
    /** Ya eligio runa en este piso de la torre: no puede cambiarla hasta el siguiente. */
    public static boolean swapLocked() { return swapLocked; }
    public static int cooldownTotal() { return cooldownTotal; }

    /** Ticks que le faltan a la espera (con decimales para que la barra baje suave). */
    public static float cooldownLeft(float partialTick) {
        return Math.max(0, -ticksSince(readyAt));
    }

    static void setSkills(int[] levels, int eq, int best, boolean awakened, int cooldown, int total, boolean hasMark, boolean locked) {
        skills = levels;
        equipped = eq;
        bestFloor = best;
        awake = awakened;
        cooldownTotal = Math.max(1, total);
        readyAt = System.currentTimeMillis() / 50L + cooldown;
        mark = hasMark;
        swapLocked = locked;
    }

    // ---- equipo
    private static volatile ModNetwork.TeamPacket team;
    private static volatile long teamAt;

    /** Lo ultimo que mando el servidor de tu equipo (null si todavia nada). */
    @javax.annotation.Nullable
    public static ModNetwork.TeamPacket team() { return team; }

    /** Ya entro alguna vez a La Grieta: hasta entonces la interfaz no cuenta nada de ella. */
    public static boolean entered() {
        ModNetwork.TeamPacket t = team;
        return t != null && t.entered();
    }

    static void setTeam(ModNetwork.TeamPacket value) {
        team = value;
        teamAt = System.currentTimeMillis() / 50L;
    }

    /** Segundos que le quedan a una invitacion. */
    public static int inviteSeconds(ModNetwork.TeamPacket.Pending p) {
        return Math.max(0, Math.round((p.left() - ticksSince(teamAt)) / 20.0F));
    }

    /** Al salir de un mundo o servidor se olvida todo (el siguiente manda lo suyo al entrar). */
    public static void reset() {
        team = null;
        skills = new int[0];
        equipped = -1;
        bestFloor = 0;
        awake = false;
        mark = false;
        swapLocked = false;
        combo = 0;
        comboPoints = 0;
        lastRank = -1;
        lastRankAt = -10000;
        kills = 0;
        killsAt = -10000;
        readyAt = 0;
        openStairFloor = -1;
        corruption = 0;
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
