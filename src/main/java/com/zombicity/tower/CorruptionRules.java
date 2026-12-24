package com.zombicity.tower;

import com.zombicity.ModConfigs;
import com.zombicity.world.ModWorldGen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Reglas de la Grieta Corrupta: cada nivel de corrupcion suma una (y se quedan las anteriores).
 * 1. Los zombis explotan al morir (con aviso: un circulo morado y 1 segundo para alejarte).
 * 2. Sin regeneracion natural: solo te curan pociones, runas, espadas y comida especial.
 * 3. Los jefes empiezan en su segunda fase y los minijefes atacan mas seguido.
 * 4. El doble de zombis potenciados.
 * 5. Los zombis son un 15% mas rapidos (y otro 15% por cada nivel mas).
 */
public final class CorruptionRules {
    public enum Rule {
        DEATH_BLAST, NO_REGEN, BOSS_PHASE_TWO, DOUBLE_EMPOWERED, FAST_ZOMBIES;

        public String key() {
            return "zombicity.corrupt_rule." + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final UUID SPEED_ID = UUID.fromString("3c1f8a0e-77b2-4f4e-9d61-6121b0a51e05");

    private CorruptionRules() {}

    public static boolean has(int corruption, Rule rule) {
        return ModConfigs.b(ModConfigs.CORRUPTION_RULES) && corruption >= rule.ordinal() + 1;
    }

    public static boolean has(GrietaProgress team, Rule rule) {
        return has(team.corruption, rule);
    }

    public static boolean has(LivingEntity e, Rule rule) {
        if (e.level().getServer() == null || !ModWorldGen.isGrieta(e.level())) return false;
        return has(GrietaProgress.get(e.level().getServer()), rule);
    }

    /** Lista de reglas al empezar la subida corrupta. */
    public static void announce(GrietaProgress team, List<ServerPlayer> players) {
        if (!ModConfigs.b(ModConfigs.CORRUPTION_RULES)) return;
        for (ServerPlayer p : players) {
            p.displayClientMessage(Component.translatable("zombicity.corrupt_rule.title", team.corruption).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), false);
            for (Rule r : Rule.values()) {
                if (!has(team, r)) continue;
                p.displayClientMessage(Component.literal(" - ").append(Component.translatable(r.key())).withStyle(ChatFormatting.LIGHT_PURPLE), false);
            }
        }
    }

    /** Regla 1: un zombi de la subida murio. */
    public static void onWaveDeath(ServerLevel level, LivingEntity zombie, int floor) {
        if (!has(GrietaProgress.get(level.getServer()), Rule.DEATH_BLAST)) return;
        float damage = 3.0F + floor / 12.0F;
        Vec3 pos = zombie.position();
        Strikes.add(level, pos, 2.6F, 22, damage, 0xB040FF, Strikes.Style.BLAST, null, p -> {
            Vec3 push = p.position().subtract(pos).multiply(1, 0, 1).normalize().scale(0.6D);
            p.setDeltaMovement(p.getDeltaMovement().add(push.x, 0.3D, push.z));
            p.hurtMarked = true;
        });
    }

    /** Regla 2: con la comida en 17 nunca se regenera vida sola (hacen falta 18). Cada pocos ticks en La Grieta. */
    public static void tickPlayer(ServerPlayer player, GrietaProgress team) {
        if (!has(team, Rule.NO_REGEN) || !TowerManager.plays(player)) return;
        if (player.getFoodData().getFoodLevel() > 17) player.getFoodData().setFoodLevel(17);
    }

    /** Regla 5: zombis mas rapidos. */
    public static void applySpeed(LivingEntity zombie, int corruption) {
        if (!has(corruption, Rule.FAST_ZOMBIES)) return;
        AttributeInstance speed = zombie.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || speed.getModifier(SPEED_ID) != null) return;
        double bonus = 0.15D * (corruption - Rule.FAST_ZOMBIES.ordinal());
        speed.addPermanentModifier(new AttributeModifier(SPEED_ID, "Grieta corrupta speed", bonus, AttributeModifier.Operation.MULTIPLY_BASE));
    }
}
