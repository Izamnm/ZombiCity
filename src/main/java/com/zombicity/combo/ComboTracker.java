package com.zombicity.combo;

import com.zombicity.ZombiCity;
import com.zombicity.item.sword.RiftSwordItem;
import com.zombicity.network.ModNetwork;
import com.zombicity.world.ModWorldGen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Combos de La Grieta: cada golpe a un monstruo (espada, runas, habilidades, tus sombras y mascotas) suma al combo
 * si no pasan mas de 3 s desde el anterior; si te pegan, el combo baja a la mitad.
 * Los puntos del piso = dano hecho x multiplicador del combo (hasta x3). Al despejar el piso, los puntos contra el
 * "par" (la vida de todos los monstruos del piso entre los jugadores) dan el rango: S+, S, A, B, C o D.
 * Los rangos solo se ven (esquina superior izquierda), no dan nada.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class ComboTracker {
    public static final int WINDOW = 60;
    public static final int MAX_COMBO_MULT = 20;

    public static final class State {
        public int combo, maxCombo;
        public float points;
        /** Rango con el que termino el ultimo piso (null si aun no termina ninguno). */
        public Rank lastRank;
        long lastHit = -1000;
        /** Torre en la que sube (cada equipo tiene su par). */
        int slot;
    }

    /** El par del piso de un equipo. */
    private static final class Par {
        float totalHp;
        boolean done = true;
        int teamSize = 1;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<Integer, Par> PARS = new HashMap<>();

    private static Par par(int slot) {
        return PARS.computeIfAbsent(slot, s -> new Par());
    }

    /** Entra a la subida de un equipo (tambien a medio piso: cuenta contra el par de ese equipo). */
    public static void join(ServerPlayer player, com.zombicity.tower.GrietaProgress team) {
        state(player).slot = team.slot;
    }

    private ComboTracker() {}

    public static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    /** x1 sin combo, +10% por golpe seguido, hasta x3 con 20. */
    public static float multiplier(int combo) {
        return 1.0F + Math.min(combo, MAX_COMBO_MULT) * 0.1F;
    }

    public static float ratio(State s) {
        Par floor = par(s.slot);
        float par = floor.totalHp / Math.max(1, floor.teamSize);
        return par <= 0 ? 0 : s.points / par;
    }

    // ------------------------------------------------------------------ pisos

    /** Empieza un piso: se reinician los puntos y se calcula el par con la vida de todo lo que aparecio. */
    public static void startFloor(int slot, List<ServerPlayer> players, float waveHp) {
        Par par = par(slot);
        par.totalHp = waveHp;
        par.done = false;
        par.teamSize = Math.max(1, players.size());
        for (ServerPlayer p : players) {
            State s = state(p);
            s.slot = slot;
            s.points = 0;
            s.combo = 0;
            s.maxCombo = 0;
            s.lastHit = -1000;
            send(p, s, -1);
        }
    }

    /** Un nigromante invoco mas: el par crece. */
    public static void addToPar(int slot, float hp) {
        Par par = par(slot);
        if (!par.done) par.totalHp += hp;
    }

    /**
     * Piso despejado: a cada uno su rango. Con S o S+ (si esta prendido en la configuracion) unos pocos pedazos
     * de mas: un 10% / 20% de lo que vale el piso.
     */
    public static void finishFloor(int slot, List<ServerPlayer> players, int floor) {
        Par par = par(slot);
        if (par.totalHp <= 0 || par.done) return;
        par.done = true;
        for (ServerPlayer p : players) {
            State s = state(p);
            Rank rank = Rank.forRatio(ratio(s));
            s.lastRank = rank;
            send(p, s, rank.ordinal());
            int bonus = rankBonus(rank, floor);
            if (bonus > 0) {
                com.zombicity.tower.ShardWallet.add(p, bonus);
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("zombicity.combo.bonus", rank.label, bonus)
                        .withStyle(net.minecraft.ChatFormatting.YELLOW), false);
            }
            p.level().playSound(null, p.blockPosition(), rank.ordinal() >= Rank.S.ordinal() ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE
                    : SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, rank.ordinal() >= Rank.S.ordinal() ? 1.4F : 0.6F + 0.1F * rank.ordinal());
        }
    }

    /** Pedazos extra por el rango (0 si no es S o S+, o si esta apagado). */
    public static int rankBonus(Rank rank, int floor) {
        if (floor <= 0 || rank.ordinal() < Rank.S.ordinal() || !com.zombicity.ModConfigs.b(com.zombicity.ModConfigs.RANK_BONUS)) return 0;
        double pct = rank == Rank.S_PLUS ? com.zombicity.ModConfigs.d(com.zombicity.ModConfigs.RANK_BONUS_S_PLUS)
                : com.zombicity.ModConfigs.d(com.zombicity.ModConfigs.RANK_BONUS_S);
        if (pct <= 0) return 0;
        double floorValue = com.zombicity.tower.TowerManager.baseWave(floor) * 1.6D;
        return Math.max(1, (int) Math.round(floorValue * pct));
    }

    public static void reset() {
        STATES.clear();
        PARS.clear();
    }

    // ------------------------------------------------------------------ golpes

    /** Quien se lleva el golpe: el jugador, o el dueno de la sombra / mascota que pego. */
    static ServerPlayer attacker(Entity source) {
        if (source instanceof ServerPlayer p) return p;
        if (source instanceof com.zombicity.entity.Ally ally && ally.getOwner() instanceof ServerPlayer p) return p;
        if (source instanceof TamableAnimal pet && pet.getOwner() instanceof ServerPlayer p) return p;
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || !ModWorldGen.isGrieta(target.level()) || event.getAmount() <= 0) return;
        long now = target.level().getGameTime();
        if (target instanceof ServerPlayer hurt) {
            // Te pegaron: el combo baja a la mitad
            State s = state(hurt);
            if (s.combo > 0 && !(event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player)) {
                s.combo /= 2;
                send(hurt, s, -1);
            }
            return;
        }
        ServerPlayer player = attacker(event.getSource().getEntity());
        if (player == null || !com.zombicity.tower.TowerManager.plays(player) || !RiftSwordItem.isFoe(target, player)) return;
        State s = state(player);
        if (now - s.lastHit > WINDOW) s.combo = 0;
        s.combo++;
        s.maxCombo = Math.max(s.maxCombo, s.combo);
        s.lastHit = now;
        float dealt = Math.min(event.getAmount(), target.getHealth());
        s.points += dealt * multiplier(s.combo);
        send(player, s, -1);
    }

    /** El combo se corta si pasan 3 s sin pegar. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 5 != 0) return;
        State s = STATES.get(player.getUUID());
        if (s != null && s.combo > 0 && player.level().getGameTime() - s.lastHit > WINDOW) {
            s.combo = 0;
            send(player, s, -1);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        reset();
    }

    private static void send(ServerPlayer p, State s, int finalRank) {
        int left = (int) Math.max(0, WINDOW - (p.level().getGameTime() - s.lastHit));
        ModNetwork.sendCombo(p, s.combo, Math.round(s.points), Rank.forRatio(ratio(s)).ordinal(), s.combo > 0 ? left : 0, finalRank, s.maxCombo);
    }
}
