package com.zombicity.stats;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * Nivel del personaje: mejoras permanentes que se compran al explorador con Pedazos de Grieta.
 * Se guardan en los datos del jugador que sobreviven a la muerte.
 *
 * Economia: subir los 100 pisos de una vez da unos 3050 pedazos (ver README). Maxear todo cuesta
 * unos 3400, asi que no alcanza para todo y ademas hay que comprar equipo: toca elegir.
 */
public final class PlayerStats {
    public enum Stat {
        /** +1 de vida maxima (medio corazon) por nivel. */
        HEALTH("health", 40, 5, 1.2F, ChatFormatting.RED),
        /** +5% de dano por nivel (cuerpo a cuerpo, flechas y runas). */
        STRENGTH("strength", 30, 7, 2.5F, ChatFormatting.GOLD),
        /** +5% de velocidad por nivel, hasta x2.5. */
        SPEED("speed", 30, 6, 1.8F, ChatFormatting.AQUA),
        /** +5% de probabilidad por nivel de que un zombi suelte un pedazo extra. */
        INTELLIGENCE("intelligence", 10, 18, 12.0F, ChatFormatting.LIGHT_PURPLE);

        public final String id;
        public final int maxLevel;
        private final int basePrice;
        private final float step;
        public final ChatFormatting color;

        Stat(String id, int maxLevel, int basePrice, float step, ChatFormatting color) {
            this.id = id;
            this.maxLevel = maxLevel;
            this.basePrice = basePrice;
            this.step = step;
            this.color = color;
        }

        /** Precio para pasar del nivel {@code level} al siguiente. */
        public int price(int level) {
            return basePrice + (int) (step * level);
        }

        /** Precio total de 0 al maximo. */
        public int totalPrice() {
            int sum = 0;
            for (int l = 0; l < maxLevel; l++) sum += price(l);
            return sum;
        }

        public Component displayName() {
            return Component.translatable("zombicity.stat." + id).withStyle(color);
        }

        /** Que da el nivel {@code level} (para el tooltip). */
        public Component effect(int level) {
            return switch (this) {
                case HEALTH -> Component.translatable("zombicity.stat.health.effect", level % 2 == 0 ? String.valueOf(level / 2) : String.valueOf(level / 2.0F));
                case STRENGTH -> Component.translatable("zombicity.stat.strength.effect", level * 5);
                case SPEED -> Component.translatable("zombicity.stat.speed.effect", String.format("%.2f", 1.0F + level * 0.05F));
                case INTELLIGENCE -> Component.translatable("zombicity.stat.intelligence.effect", level * 5);
            };
        }
    }

    private static final String TAG = "zombicity_stats";
    private static final UUID HEALTH_ID = UUID.fromString("7a3d1c55-0b1e-4c8a-9a51-1f0e5c2b7d01");
    private static final UUID SPEED_ID = UUID.fromString("7a3d1c55-0b1e-4c8a-9a51-1f0e5c2b7d02");

    private PlayerStats() {}

    private static CompoundTag data(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag stats = persisted.getCompound(TAG);
        persisted.put(TAG, stats);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return stats;
    }

    /** El valor de la mejora sin texto, para el "→ siguiente" del panel: +1.5, +15%, x1.15, 15%. */
    public static String shortValue(Stat stat, int level) {
        return switch (stat) {
            case HEALTH -> "+" + (level % 2 == 0 ? String.valueOf(level / 2) : String.valueOf(level / 2.0F));
            case STRENGTH -> "+" + level * 5 + "%";
            case SPEED -> "x" + String.format(java.util.Locale.ROOT, "%.2f", 1.0F + level * 0.05F);
            case INTELLIGENCE -> level * 5 + "%";
        };
    }

    public static int level(Player player, Stat stat) {
        return Math.min(stat.maxLevel, data(player).getInt(stat.id));
    }

    public static void setLevel(Player player, Stat stat, int level) {
        data(player).putInt(stat.id, Math.max(0, Math.min(stat.maxLevel, level)));
        apply(player);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.zombicity.tower.ShardWallet.sync(sp);
    }

    /** Pone los modificadores de vida y velocidad segun los niveles (se puede llamar las veces que sea). */
    public static void apply(Player player) {
        setModifier(player, Attributes.MAX_HEALTH, HEALTH_ID, "ZombiCity health", level(player, Stat.HEALTH), AttributeModifier.Operation.ADDITION);
        setModifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID, "ZombiCity speed", level(player, Stat.SPEED) * 0.05D, AttributeModifier.Operation.MULTIPLY_BASE);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void setModifier(Player player, Attribute attribute, UUID id, String name, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) return;
        AttributeModifier current = inst.getModifier(id);
        if (current != null && current.getAmount() == amount) return;
        if (current != null) inst.removeModifier(id);
        if (amount != 0) inst.addPermanentModifier(new AttributeModifier(id, name, amount, op));
    }

    /** Multiplicador de dano por la fuerza. */
    public static float damageMultiplier(Player player) {
        return 1.0F + level(player, Stat.STRENGTH) * 0.05F;
    }

    /** Probabilidad de pedazo extra por la inteligencia. */
    public static float extraShardChance(Player player) {
        return level(player, Stat.INTELLIGENCE) * 0.05F;
    }
}
