package com.zombicity.skill;

import com.zombicity.ZombiCity;
import com.zombicity.tower.GrietaProgress;
import com.zombicity.tower.ShardWallet;
import com.zombicity.tower.TowerManager;
import com.zombicity.world.ModWorldGen;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Lo que cada jugador sabe de la rama de habilidades. Se guarda en los datos que sobreviven a la muerte:
 * nivel de cada runa (0 = no aprendida), cual esta equipada, el piso mas alto al que llego y si ya entro a La Grieta.
 * Las esperas van aparte (no sobreviven a la muerte: al morir se reinician, da igual).
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class PlayerSkills {
    public static final String TAG = "zombicity_skills";
    private static final String TAG_EQUIPPED = "Equipped", TAG_BEST = "BestFloor", TAG_AWAKE = "Awakened";
    private static final String TAG_READY = "zombicity_skill_ready", TAG_TOTAL = "zombicity_skill_total";
    /** Piso de la torre en el que ya eligio runa (solo una por piso). */
    public static final String TAG_SWAP_FLOOR = "zombicity_skill_swap_floor";
    public static final String TAG_MARK = "zombicity_shadow_mark";

    public enum Result { OK, NOT_AWAKE, LOCKED_FLOOR, NO_SHARDS, MAX, NOT_LEARNED, ONE_PER_FLOOR }

    private PlayerSkills() {}

    private static CompoundTag data(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!player.getPersistentData().contains(Player.PERSISTED_NBT_TAG)) player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        if (!persisted.contains(TAG)) persisted.put(TAG, new CompoundTag());
        return persisted.getCompound(TAG);
    }

    public static int level(Player player, Skill skill) {
        return Math.min(Skill.MAX_LEVEL, data(player).getInt(skill.id));
    }

    public static void setLevel(Player player, Skill skill, int level) {
        data(player).putInt(skill.id, Math.max(0, Math.min(Skill.MAX_LEVEL, level)));
        sync(player);
    }

    /** La runa equipada, o null. */
    public static Skill equipped(Player player) {
        CompoundTag d = data(player);
        if (!d.contains(TAG_EQUIPPED)) return null;
        Skill s = Skill.byIndex(d.getInt(TAG_EQUIPPED));
        return s != null && level(player, s) > 0 ? s : null;
    }

    /** En creativo todo esta abierto (para probar). */
    public static boolean awakened(Player player) {
        return player.isCreative() || data(player).getBoolean(TAG_AWAKE);
    }

    public static int bestFloor(Player player) {
        return player.isCreative() ? 999 : data(player).getInt(TAG_BEST);
    }

    /** Para las pruebas y los comandos. */
    public static void setProgress(Player player, boolean awake, int best) {
        data(player).putBoolean(TAG_AWAKE, awake);
        data(player).putInt(TAG_BEST, best);
        sync(player);
    }

    public static boolean unlocked(Player player, Skill skill) {
        return awakened(player) && bestFloor(player) >= skill.unlockFloor;
    }

    // ------------------------------------------------------------------ aprender, mejorar, equipar

    /** Aprende (nivel 0 -> 1) o sube un nivel, pagando pedazos. */
    public static Result upgrade(ServerPlayer player, Skill skill) {
        if (!awakened(player)) return Result.NOT_AWAKE;
        if (!unlocked(player, skill)) return Result.LOCKED_FLOOR;
        int lvl = level(player, skill);
        if (lvl >= Skill.MAX_LEVEL) return Result.MAX;
        int cost = lvl == 0 ? skill.learnCost : skill.upgradeCost(lvl);
        if (!player.isCreative() && !ShardWallet.spend(player, cost)) return Result.NO_SHARDS;
        data(player).putInt(skill.id, lvl + 1);
        if (lvl == 0 && equipped(player) == null) equip(player, skill);
        player.level().playSound(null, player.blockPosition(), lvl == 0 ? SoundEvents.ENCHANTMENT_TABLE_USE : SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.9F, lvl == 0 ? 0.7F : 1.4F);
        player.displayClientMessage(Component.translatable(lvl == 0 ? "zombicity.skill.learned" : "zombicity.skill.leveled",
                Component.translatable("zombicity.skill." + skill.id).withStyle(s -> s.withColor(skill.color)), lvl + 1).withStyle(ChatFormatting.GOLD), true);
        sync(player);
        return Result.OK;
    }

    public static Result equip(ServerPlayer player, Skill skill) {
        if (level(player, skill) <= 0) return Result.NOT_LEARNED;
        if (equipped(player) == skill) return Result.OK;
        // En la torre solo se elige una runa por piso: la que escojas se queda hasta subir
        int floor = towerFloor(player);
        if (floor > 0) {
            if (player.getPersistentData().getInt(TAG_SWAP_FLOOR) == floor) {
                player.displayClientMessage(Component.translatable("zombicity.skill.one_per_floor").withStyle(ChatFormatting.RED), true);
                player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6F, 1.0F);
                return Result.ONE_PER_FLOOR;
            }
            player.getPersistentData().putInt(TAG_SWAP_FLOOR, floor);
        }
        data(player).putInt(TAG_EQUIPPED, skill.ordinal());
        // la recien equipada espera al menos un poco: no se puede encadenar poderes cambiando de runa
        long now = player.level().getGameTime();
        if (readyAt(player) - now < Skill.SWAP_COOLDOWN) setCooldown(player, Skill.SWAP_COOLDOWN);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE, SoundSource.PLAYERS, 0.8F, 1.2F);
        sync(player);
        return Result.OK;
    }

    /** Piso de la torre en el que esta el jugador con su equipo (0 si no esta subiendo). */
    public static int towerFloor(ServerPlayer player) {
        if (!ModWorldGen.isGrieta(player.level()) || !TowerManager.plays(player)) return 0;
        GrietaProgress team = GrietaProgress.of(player);
        return team.members.contains(player.getUUID()) && team.isActive() ? team.floor : 0;
    }

    public static boolean swapLocked(ServerPlayer player) {
        int floor = towerFloor(player);
        return floor > 0 && player.getPersistentData().getInt(TAG_SWAP_FLOOR) == floor;
    }

    // ------------------------------------------------------------------ esperas (una sola, la de la runa equipada)

    public static long readyAt(Player player) {
        return player.getPersistentData().getLong(TAG_READY);
    }

    public static int cooldownLeft(Player player) {
        return (int) Math.max(0, readyAt(player) - player.level().getGameTime());
    }

    public static void setCooldown(Player player, int ticks) {
        player.getPersistentData().putLong(TAG_READY, player.level().getGameTime() + ticks);
        player.getPersistentData().putInt(TAG_TOTAL, ticks);
    }

    public static void clearCooldown(Player player) {
        player.getPersistentData().remove(TAG_READY);
        sync(player);
    }

    /** Tecla V: usa la runa equipada si ya termino la espera. */
    public static boolean use(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive()) return false;
        Skill skill = equipped(player);
        if (skill == null) {
            // (sin spoilers: antes de entrar a La Grieta la tecla no hace ni dice nada)
            if (!com.zombicity.tower.GrietaTeams.hasEntered(player)) return false;
            player.displayClientMessage(Component.translatable("zombicity.skill.none").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        int left = cooldownLeft(player);
        if (left > 0) {
            player.displayClientMessage(Component.translatable("zombicity.skill.wait", Skill.fmt(Math.round(left / 2.0F) / 10.0F))
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        int lvl = level(player, skill);
        SkillCasts.Outcome out = SkillCasts.cast(player, skill, lvl);
        if (out == SkillCasts.Outcome.FAILED) return false;
        setCooldown(player, out == SkillCasts.Outcome.SHORT ? 20 : skill.cooldown(lvl));
        sync(player);
        return true;
    }

    // ------------------------------------------------------------------ sincronizar y progreso

    public static void sync(Player player) {
        if (!(player instanceof ServerPlayer sp)) return;
        int[] levels = new int[Skill.values().length];
        for (Skill s : Skill.values()) levels[s.ordinal()] = level(player, s);
        Skill eq = equipped(player);
        int total = player.getPersistentData().getInt(TAG_TOTAL);
        boolean mark = player.getPersistentData().contains(TAG_MARK);
        com.zombicity.network.ModNetwork.sendSkills(sp, levels, eq == null ? -1 : eq.ordinal(), bestFloor(player), awakened(player),
                cooldownLeft(player), total, mark, swapLocked(sp));
    }

    /** Cada segundo: al estar en La Grieta se despierta la rama, y se anota el piso mas alto del equipo. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        // Al subir de piso (o salir de la torre) se puede volver a elegir runa
        int swap = player.getPersistentData().getInt(TAG_SWAP_FLOOR);
        if (swap != 0 && swap != towerFloor(player)) {
            player.getPersistentData().remove(TAG_SWAP_FLOOR);
            sync(player);
        }
        if (!ModWorldGen.isGrieta(player.level()) || !TowerManager.plays(player)) return;
        CompoundTag d = data(player);
        boolean changed = false;
        if (!d.getBoolean(TAG_AWAKE)) {
            d.putBoolean(TAG_AWAKE, true);
            changed = true;
            player.displayClientMessage(Component.translatable("zombicity.skill.awakened").withStyle(ChatFormatting.LIGHT_PURPLE), false);
            player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.4F);
        }
        GrietaProgress team = GrietaProgress.of(player);
        if (team.members.contains(player.getUUID()) && team.floor > d.getInt(TAG_BEST)) {
            int before = d.getInt(TAG_BEST);
            d.putInt(TAG_BEST, team.floor);
            changed = true;
            for (Skill s : Skill.values()) {
                if (s.unlockFloor > before && s.unlockFloor <= team.floor) {
                    player.displayClientMessage(Component.translatable("zombicity.skill.unlocked",
                            Component.translatable("zombicity.skill." + s.id).withStyle(st -> st.withColor(s.color))).withStyle(ChatFormatting.GOLD), false);
                }
            }
        }
        if (changed) sync(player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        event.getEntity().getPersistentData().remove(TAG_MARK);
        sync(event.getEntity());
    }
}
