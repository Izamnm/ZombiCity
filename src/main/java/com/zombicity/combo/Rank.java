package com.zombicity.combo;

/** Rango del piso segun los puntos de combo (solo se ve, no da nada). */
public enum Rank {
    D("D", 0x9A9A9A, 0.0F),
    C("C", 0x4DA6FF, 0.6F),
    B("B", 0xB06CFF, 0.9F),
    A("A", 0xFF5A36, 1.2F),
    S("S", 0xFFC93C, 1.6F),
    S_PLUS("S+", 0xFFE36B, 2.1F);

    public final String label;
    public final int color;
    /** Puntos / par del piso que hacen falta. */
    public final float threshold;

    Rank(String label, int color, float threshold) {
        this.label = label;
        this.color = color;
        this.threshold = threshold;
    }

    /** Umbral de este rango (se puede cambiar en la configuracion del mundo). */
    public float threshold() {
        return ordinal() == 0 ? 0.0F : com.zombicity.ModConfigs.rankThreshold(ordinal(), threshold);
    }

    public static Rank forRatio(float ratio) {
        Rank best = D;
        for (Rank r : values()) if (ratio >= r.threshold()) best = r;
        return best;
    }

    public static Rank byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : D;
    }
}
