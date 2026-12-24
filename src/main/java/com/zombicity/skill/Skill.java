package com.zombicity.skill;

import net.minecraft.util.Mth;

/**
 * Runas legendarias de la rama de habilidades: se aprenden y mejoran con pedazos (niveles 1 a 10),
 * pero solo una va equipada y se usa con la tecla V. Cada una se desbloquea al llegar a cierto piso de La Grieta.
 * Los niveles 5 y 10 agregan algo nuevo (ver {@code zombicity.skill.ID.lv5} / {@code lv10}).
 */
public enum Skill {
    SHADOW_STEP("shadow_step", 0x9B5CFF, 0, 40, 120, 6),
    DAGGER_RUSH("dagger_rush", 0x4DA6FF, 5, 80, 160, 6),
    STEALTH("stealth", 0x8C9BB8, 10, 100, 600, 20),
    BLOODLUST("bloodlust", 0xE02020, 15, 120, 400, 16),
    MUTILATION("mutilation", 0xE8E8FF, 20, 150, 240, 10),
    RULERS_AUTHORITY("rulers_authority", 0x3FD0FF, 25, 200, 360, 14),
    SHADOW_EXCHANGE("shadow_exchange", 0x7A3DC8, 35, 220, 600, 24),
    DRAGON_ROAR("dragon_roar", 0xFF7A1A, 50, 260, 500, 20),
    ARISE("arise", 0x3355FF, 60, 300, 900, 30),
    MONARCH_DOMAIN("monarch_domain", 0xB040FF, 75, 400, 1800, 60);

    public static final int MAX_LEVEL = 10;
    /** Al cambiar de runa equipada, la nueva espera al menos esto (no se puede encadenar cambiando). */
    public static final int SWAP_COOLDOWN = 100;

    public final String id;
    public final int color;
    /** Piso de La Grieta que hay que haber alcanzado para aprenderla. */
    public final int unlockFloor;
    public final int learnCost;
    private final int baseCooldown, cooldownPerLevel;

    Skill(String id, int color, int unlockFloor, int learnCost, int baseCooldown, int cooldownPerLevel) {
        this.id = id;
        this.color = color;
        this.unlockFloor = unlockFloor;
        this.learnCost = learnCost;
        this.baseCooldown = baseCooldown;
        this.cooldownPerLevel = cooldownPerLevel;
    }

    /** Espera en ticks a ese nivel (baja con cada nivel). */
    public int cooldown(int level) {
        return baseCooldown - cooldownPerLevel * (Mth.clamp(level, 1, MAX_LEVEL) - 1);
    }

    /** Pedazos para pasar del nivel {@code level} al siguiente (subir una runa de 1 a 10 cuesta 5.6 veces aprenderla). */
    public int upgradeCost(int level) {
        return Math.max(5, Math.round(learnCost * level / 8.0F / 5.0F) * 5);
    }

    public static Skill byIndex(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }

    // ------------------------------------------------------------------ numeros de cada runa (los usa el servidor y la pantalla)

    public static float stepRange(int l) { return 8 + l; }
    public static float stepDamage(int l) { return 6 + l; }

    public static int daggerCount(int l) { return 3 + (l - 1) / 3; }
    public static float daggerDamage(int l) { return 4 + 0.6F * (l - 1); }

    public static int stealthTicks(int l) { return 80 + 10 * l; }
    public static float stealthMultiplier(int l) { return l >= 10 ? 3.0F : 1.5F + 0.1F * l; }

    public static float bloodRadius(int l) { return 6 + 0.5F * l; }
    public static int bloodTicks(int l) { return 60 + 6 * l; }

    public static float mutilationRadius(int l) { return 3.5F + 0.15F * l; }
    public static int mutilationHits(int l) { return 2 + (l >= 5 ? 1 : 0) + (l >= 10 ? 1 : 0); }
    public static float mutilationDamage(int l) { return 4 + 0.5F * l; }

    public static float authorityRange(int l) { return 8 + 0.5F * l; }
    public static float authorityDamage(int l) { return 6 + 0.8F * l; }

    public static float exchangeRange(int l) { return 30 + 5 * l; }
    public static int exchangeMarkTicks(int l) { return 1200; }
    public static float exchangeHeal(int l) { return 4 + 0.8F * l; }

    public static float roarRadius(int l) { return (7 + 0.5F * l) * (l >= 10 ? 1.4F : 1.0F); }
    public static float roarDamage(int l) { return 6 + l; }
    public static int roarStunTicks(int l) { return 20 + 3 * l; }

    public static int ariseCount(int l) { return l >= 5 ? 3 : 2; }
    public static int ariseTicks(int l) { return 300 + 20 * l; }
    public static float ariseHealth(int l) { return 20 + 3 * l; }
    public static float ariseDamage(int l) { return 4 + 0.6F * l; }

    public static float domainRadius(int l) { return 8 + 0.3F * l; }
    public static int domainTicks(int l) { return 160 + 14 * l; }

    /** Los numeros que muestra la pantalla para ese nivel (van en zombicity.skill.ID.stats). */
    public Object[] statArgs(int l) {
        l = Mth.clamp(l, 1, MAX_LEVEL);
        String cd = fmt(cooldown(l) / 20.0F);
        return switch (this) {
            case SHADOW_STEP -> new Object[]{fmt(stepRange(l)), cd};
            case DAGGER_RUSH -> new Object[]{daggerCount(l), fmt(daggerDamage(l)), cd};
            case STEALTH -> new Object[]{fmt(stealthTicks(l) / 20.0F), "x" + fmt(stealthMultiplier(l)), cd};
            case BLOODLUST -> new Object[]{fmt(bloodRadius(l)), fmt(bloodTicks(l) / 20.0F), cd};
            case MUTILATION -> new Object[]{mutilationHits(l), fmt(mutilationDamage(l)), fmt(mutilationRadius(l)), cd};
            case RULERS_AUTHORITY -> new Object[]{fmt(authorityRange(l)), fmt(authorityDamage(l)), cd};
            case SHADOW_EXCHANGE -> new Object[]{fmt(exchangeRange(l)), cd};
            case DRAGON_ROAR -> new Object[]{fmt(roarRadius(l)), fmt(roarDamage(l)), fmt(roarStunTicks(l) / 20.0F), cd};
            case ARISE -> new Object[]{ariseCount(l), fmt(ariseTicks(l) / 20.0F), fmt(ariseHealth(l)), fmt(ariseDamage(l)), cd};
            case MONARCH_DOMAIN -> new Object[]{fmt(domainRadius(l)), fmt(domainTicks(l) / 20.0F), cd};
        };
    }

    public static String fmt(float v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }
}
