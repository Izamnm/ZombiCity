package com.zombicity.tower;

import com.zombicity.ModConfigs;
import com.zombicity.network.ModNetwork;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Los equipos: cada jugador tiene SU torre, y puede invitar a otros a subirla con el.
 * - Solo: subes tu torre, con tu progreso.
 * - En equipo: los invitados suben la torre de quien los invito (el lider). La suya los espera donde la dejaron.
 * - Al salir del equipo (o si el lider lo disuelve) cada quien vuelve a su torre.
 * - Lo que un invitado despeja tambien cuenta en su propia torre (ver {@link #credit}).
 * Con "torrePorEquipo = false" en la configuracion del mundo hay una sola torre y todos suben juntos, como antes.
 */
public final class GrietaTeams extends SavedData {
    private static final String NAME = "zombicity_teams";
    /** Cuanto dura una invitacion (2 minutos). */
    public static final int INVITE_TICKS = 2400;
    /** Para las pruebas: null = lo que diga la configuracion. */
    public static Boolean sharedOverride;

    public record Invite(int slot, UUID from, String fromName, long expires) {}

    private final MinecraftServer server;
    /** Torre propia de cada jugador. */
    private final Map<UUID, Integer> home = new LinkedHashMap<>();
    /** Los que ahora estan en el equipo (la torre) de otro. */
    private final Map<UUID, Integer> guests = new LinkedHashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    /** Siguiente torre libre (la 0 se reparte aparte). */
    private int next = 1;
    private boolean zeroTaken;
    /** Mundo de antes de los equipos: la torre 0 ya tenia progreso, y los que la subieron lo heredan. */
    private boolean legacy;
    private int legacyMax, legacyCorruption;

    // Nada de esto se guarda
    private final Map<Integer, GrietaProgress> loaded = new HashMap<>();
    private final Map<UUID, Map<Integer, Invite>> invites = new HashMap<>();

    private GrietaTeams(MinecraftServer server) {
        this.server = server;
    }

    public static GrietaTeams get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(t -> load(server, t), () -> create(server), NAME);
    }

    private static GrietaTeams create(MinecraftServer server) {
        GrietaTeams t = new GrietaTeams(server);
        GrietaProgress old = t.progress(0);
        if (old.maxCleared > 0 || old.corruption > 0 || old.floor > 0 || !old.members.isEmpty()) {
            t.legacy = true;
            t.legacyMax = old.maxCleared;
            t.legacyCorruption = old.corruption;
        }
        t.setDirty();
        return t;
    }

    /** Una sola torre para todo el servidor. */
    public static boolean shared() {
        return sharedOverride != null ? sharedOverride : !ModConfigs.b(ModConfigs.TOWER_PER_TEAM);
    }

    public static int maxSize() {
        return ModConfigs.i(ModConfigs.TEAM_MAX);
    }

    // ------------------------------------------------------------------ quien esta donde

    public GrietaProgress progress(int slot) {
        return loaded.computeIfAbsent(slot, s -> {
            DimensionDataStorage storage = server.overworld().getDataStorage();
            return storage.computeIfAbsent(t -> GrietaProgress.load(t, s), () -> new GrietaProgress(s), GrietaProgress.fileName(s));
        });
    }

    public GrietaProgress of(ServerPlayer player) {
        return progress(slotOf(player));
    }

    /** Torre en la que sube ahora. */
    public int slotOf(ServerPlayer player) {
        if (shared()) return 0;
        Integer guest = guests.get(player.getUUID());
        return guest != null ? guest : homeOf(player);
    }

    /** Su propia torre (se le da una la primera vez). */
    public int homeOf(ServerPlayer player) {
        UUID id = player.getUUID();
        Integer slot = home.get(id);
        if (slot != null) return slot;
        boolean veteran = legacy && (progress(0).members.contains(id) || com.zombicity.skill.PlayerSkills.bestFloor(player) > 0
                || server.isSingleplayerOwner(player.getGameProfile()));
        int mine;
        if (!zeroTaken && (!legacy || veteran)) {
            zeroTaken = true;
            mine = 0;
        } else {
            mine = next++;
            if (veteran) {
                // Subio la torre compartida: su torre nueva empieza con el mismo progreso
                GrietaProgress p = progress(mine);
                p.maxCleared = legacyMax;
                p.corruption = legacyCorruption;
                p.setDirty();
                // Y si estaba a media subida con los demas, sigue con ellos
                if (progress(0).members.contains(id)) guests.put(id, 0);
            }
        }
        home.put(id, mine);
        names.put(id, player.getGameProfile().getName());
        setDirty();
        return mine;
    }

    /** Equipo duenno de la torre que esta en esa X de La Grieta. Fuera de La Grieta (o en una torre sin duenno), uno vacio. */
    public static GrietaProgress at(Level level, double x) {
        MinecraftServer server = level.getServer();
        if (server == null) return new GrietaProgress();
        if (shared()) return get(server).progress(0);
        if (!ModWorldGen.isGrieta(level)) return new GrietaProgress();
        GrietaTeams teams = get(server);
        int slot = TowerLayout.slotAt(x);
        return slot < teams.next ? teams.progress(slot) : new GrietaProgress(slot);
    }

    @Nullable
    public UUID leaderOf(int slot) {
        for (Map.Entry<UUID, Integer> e : home.entrySet()) if (e.getValue() == slot) return e.getKey();
        return null;
    }

    /** Todos los del equipo (el lider primero), conectados o no. */
    public List<UUID> roster(int slot) {
        List<UUID> list = new ArrayList<>();
        UUID leader = leaderOf(slot);
        if (leader != null && !guests.containsKey(leader)) list.add(leader);
        for (Map.Entry<UUID, Integer> e : guests.entrySet()) if (e.getValue() == slot) list.add(e.getKey());
        return list;
    }

    public List<ServerPlayer> online(int slot) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (slotOf(p) == slot) list.add(p);
        return list;
    }

    public String nameOf(UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        return p != null ? p.getGameProfile().getName() : names.getOrDefault(id, "?");
    }

    public boolean isGuest(UUID id) {
        return guests.containsKey(id);
    }

    /** Esta en medio de un piso sin despejar: no puede cambiar de equipo para escaparse. */
    public boolean busy(ServerPlayer p) {
        if (!ModWorldGen.isGrieta(p.level()) || !TowerManager.plays(p) || !p.isAlive()) return false;
        GrietaProgress team = of(p);
        return team.isActive() && !team.cleared && team.members.contains(p.getUUID());
    }

    // ------------------------------------------------------------------ invitar

    /** Mensajes que hablan de la torre o de La Grieta: tienen otra version para quien nunca ha entrado. */
    private static final java.util.Set<String> SPOILERS = java.util.Set.of("shared", "invited", "busy", "busy_other", "you_joined", "you_left", "disbanded", "kicked_you");
    private static final net.minecraft.resources.ResourceLocation ENTERED = new net.minecraft.resources.ResourceLocation(com.zombicity.ZombiCity.MODID, "root");

    /** Ya entro alguna vez a La Grieta (el logro de entrar, que tambien tienen los mundos de antes). */
    public static boolean hasEntered(ServerPlayer p) {
        if (ModWorldGen.isGrieta(p.level())) return true;
        var advancement = p.server.getAdvancements().getAdvancement(ENTERED);
        return advancement != null && p.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    /** Un mensaje del equipo para ese jugador, sin spoilers si todavia no ha entrado a La Grieta. */
    public static MutableComponent text(ServerPlayer to, String key, Object... args) {
        return Component.translatable("zombicity.team." + key + (SPOILERS.contains(key) && !hasEntered(to) ? ".plain" : ""), args);
    }

    private static boolean fail(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(text(p, key, args).withStyle(ChatFormatting.RED), false);
        p.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6F, 1.0F);
        return false;
    }

    public boolean invite(ServerPlayer from, @Nullable ServerPlayer target) {
        if (shared()) return fail(from, "shared");
        if (target == null) return fail(from, "offline");
        if (target == from) return fail(from, "self");
        int slot = slotOf(from);
        if (slotOf(target) == slot) return fail(from, "already", target.getDisplayName());
        if (roster(slot).size() >= maxSize()) return fail(from, "full", maxSize());
        if (roster(slotOf(target)).size() > 1) return fail(from, "other_team", target.getDisplayName());
        long now = server.getTickCount();
        Map<Integer, Invite> mine = invites.computeIfAbsent(target.getUUID(), k -> new LinkedHashMap<>());
        Invite old = mine.get(slot);
        // Sin repetir el aviso a cada click
        if (old != null && old.expires() - now > INVITE_TICKS - 200) return fail(from, "wait", target.getDisplayName());
        mine.put(slot, new Invite(slot, from.getUUID(), from.getGameProfile().getName(), now + INVITE_TICKS));
        MutableComponent msg = text(target, "invited", from.getDisplayName(), roster(slot).size(), maxSize()).withStyle(ChatFormatting.GOLD);
        String name = from.getGameProfile().getName();
        msg.append(" ").append(button("zombicity.team.accept", ChatFormatting.GREEN, "/equipo aceptar " + name));
        msg.append(" ").append(button("zombicity.team.decline", ChatFormatting.RED, "/equipo rechazar " + name));
        target.displayClientMessage(msg, false);
        target.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
        from.displayClientMessage(Component.translatable("zombicity.team.sent", target.getDisplayName()).withStyle(ChatFormatting.GREEN), false);
        sync(from);
        sync(target);
        return true;
    }

    private static Component button(String key, ChatFormatting color, String command) {
        return Component.literal("[").append(Component.translatable(key)).append("]").withStyle(s -> s.withColor(color).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    /** Invitaciones que siguen en pie (las vencidas se borran). */
    public List<Invite> invitesFor(UUID id) {
        Map<Integer, Invite> mine = invites.get(id);
        if (mine == null) return List.of();
        long now = server.getTickCount();
        mine.values().removeIf(i -> i.expires() <= now);
        if (mine.isEmpty()) invites.remove(id);
        return new ArrayList<>(mine.values());
    }

    @Nullable
    private Invite findInvite(UUID player, @Nullable String fromName) {
        Invite last = null;
        for (Invite i : invitesFor(player)) if (fromName == null || i.fromName().equalsIgnoreCase(fromName)) last = i;
        return last;
    }

    private void forget(UUID player, Invite invite) {
        Map<Integer, Invite> mine = invites.get(player);
        if (mine != null) mine.remove(invite.slot());
    }

    /** {@code fromName}: quien invito (null = la ultima invitacion). */
    public boolean accept(ServerPlayer player, @Nullable String fromName) {
        if (shared()) return fail(player, "shared");
        Invite invite = findInvite(player.getUUID(), fromName);
        if (invite == null) return fail(player, "no_invite");
        int old = slotOf(player);
        if (old == invite.slot()) {
            forget(player.getUUID(), invite);
            return false;
        }
        if (roster(invite.slot()).isEmpty()) {
            // El lider se fue a otro equipo mientras tanto
            forget(player.getUUID(), invite);
            return fail(player, "no_invite");
        }
        if (roster(old).size() > 1) return fail(player, "leave_first");
        if (roster(invite.slot()).size() >= maxSize()) return fail(player, "full", maxSize());
        if (busy(player)) return fail(player, "busy");
        invites.remove(player.getUUID());
        move(player, invite.slot());
        for (ServerPlayer p : online(invite.slot())) {
            p.displayClientMessage(p == player
                    ? text(p, "you_joined", nameOf(leaderOf(invite.slot()))).withStyle(ChatFormatting.GREEN)
                    : Component.translatable("zombicity.team.joined", player.getDisplayName()).withStyle(ChatFormatting.GREEN), false);
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.4F);
        }
        syncAll();
        return true;
    }

    public boolean decline(ServerPlayer player, @Nullable String fromName) {
        Invite invite = findInvite(player.getUUID(), fromName);
        if (invite == null) return fail(player, "no_invite");
        forget(player.getUUID(), invite);
        player.displayClientMessage(Component.translatable("zombicity.team.you_declined").withStyle(ChatFormatting.GRAY), false);
        ServerPlayer from = server.getPlayerList().getPlayer(invite.from());
        if (from != null) {
            from.displayClientMessage(Component.translatable("zombicity.team.declined", player.getDisplayName()).withStyle(ChatFormatting.GRAY), false);
            sync(from);
        }
        sync(player);
        return true;
    }

    // ------------------------------------------------------------------ salir

    /** Un invitado vuelve a su torre; si es el lider, el equipo se disuelve y todos vuelven a la suya. */
    public boolean leave(ServerPlayer player) {
        if (shared()) return fail(player, "shared");
        int slot = slotOf(player);
        List<UUID> roster = roster(slot);
        if (roster.size() <= 1) return fail(player, "alone");
        if (isGuest(player.getUUID())) {
            if (busy(player)) return fail(player, "busy");
            sendHome(player.getUUID());
            player.displayClientMessage(text(player, "you_left").withStyle(ChatFormatting.YELLOW), false);
            for (ServerPlayer p : online(slot)) p.displayClientMessage(Component.translatable("zombicity.team.left", player.getDisplayName()).withStyle(ChatFormatting.YELLOW), false);
            syncAll();
            return true;
        }
        for (UUID id : roster) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && busy(p)) return fail(player, "busy");
        }
        for (ServerPlayer p : online(slot)) p.displayClientMessage(text(p, "disbanded").withStyle(ChatFormatting.YELLOW), false);
        for (UUID id : roster) if (isGuest(id)) sendHome(id);
        syncAll();
        return true;
    }

    /** Solo el lider puede sacar a alguien. */
    public boolean kick(ServerPlayer leader, @Nullable UUID target) {
        if (shared()) return fail(leader, "shared");
        int slot = slotOf(leader);
        if (isGuest(leader.getUUID())) return fail(leader, "not_leader");
        if (target == null || !Integer.valueOf(slot).equals(guests.get(target))) return fail(leader, "not_member");
        ServerPlayer p = server.getPlayerList().getPlayer(target);
        if (p != null && busy(p)) return fail(leader, "busy_other", p.getDisplayName());
        String name = nameOf(target);
        sendHome(target);
        if (p != null) p.displayClientMessage(text(p, "kicked_you", leader.getDisplayName()).withStyle(ChatFormatting.RED), false);
        for (ServerPlayer o : online(slot)) o.displayClientMessage(Component.translatable("zombicity.team.kicked", name).withStyle(ChatFormatting.YELLOW), false);
        syncAll();
        return true;
    }

    private void sendHome(UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) {
            move(p, homeOf(p));
            return;
        }
        // Desconectado: al volver aparece en su torre
        Integer slot = guests.remove(id);
        if (slot != null) TowerManager.forget(server, progress(slot), id);
        setDirty();
    }

    /** Lo pasa a otra torre. Si esta dentro de La Grieta, tambien lo lleva. */
    private void move(ServerPlayer player, int slot) {
        boolean inside = ModWorldGen.isGrieta(player.level());
        // (tambien si esta fuera: podria seguir apuntado a la subida de antes)
        TowerManager.leave(player);
        if (slot == homeOf(player)) guests.remove(player.getUUID());
        else guests.put(player.getUUID(), slot);
        names.put(player.getUUID(), player.getGameProfile().getName());
        setDirty();
        if (inside) TowerManager.toTeamTower(player);
        else TowerManager.sync(player);
    }

    /** Cambio de "una torre" a "torre por equipo" (o de nombre) y demas cosas al conectarse. */
    void onLogin(ServerPlayer player) {
        if (!shared()) homeOf(player);
        String name = player.getGameProfile().getName();
        if (!name.equals(names.put(player.getUUID(), name))) setDirty();
        syncAll();
    }

    // ------------------------------------------------------------------ progreso de los invitados

    /**
     * El equipo despejo {@code floor}: a los invitados tambien les cuenta en su propia torre, si les tocaba ese piso
     * (el siguiente al ultimo que despejaron) y la Grieta del equipo esta al menos igual de corrupta que la suya.
     * Los jefes solo cuentan si de verdad pelearon con el: por un piso de jefe ya vencido no se pasa gratis.
     */
    void credit(GrietaProgress team, int floor, boolean bossFought, int teamCorruption, List<ServerPlayer> players) {
        if (shared()) return;
        for (ServerPlayer p : players) {
            if (!isGuest(p.getUUID())) continue;
            GrietaProgress mine = progress(homeOf(p));
            if (mine == team || teamCorruption < mine.corruption || floor != mine.maxCleared + 1) continue;
            if (com.zombicity.entity.boss.BossKind.forFloor(floor) != null && !bossFought) continue;
            if (floor >= TowerLayout.FLOORS) {
                mine.corruption++;
                mine.maxCleared = 0;
                p.displayClientMessage(Component.translatable("zombicity.team.home_corrupt", mine.corruption).withStyle(ChatFormatting.DARK_PURPLE), false);
            } else {
                mine.maxCleared = floor;
                if (com.zombicity.entity.boss.BossKind.forFloor(floor) != null) {
                    p.displayClientMessage(Component.translatable("zombicity.team.home_boss", floor).withStyle(ChatFormatting.LIGHT_PURPLE), false);
                }
            }
            mine.setDirty();
        }
    }

    // ------------------------------------------------------------------ pantalla

    /** Manda a un jugador lo que muestra la pantalla de equipo. */
    public void sync(ServerPlayer player) {
        boolean shared = shared(), entered = hasEntered(player);
        int slot = slotOf(player);
        GrietaProgress team = progress(slot);
        UUID leader = shared ? null : leaderOf(slot);
        List<ModNetwork.TeamPacket.Member> members = new ArrayList<>();
        List<ModNetwork.TeamPacket.Member> others = new ArrayList<>();
        if (shared) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) members.add(member(p.getUUID(), p, false, entered, 1, false));
        } else {
            for (UUID id : roster(slot)) members.add(member(id, server.getPlayerList().getPlayer(id), id.equals(leader), entered, 1, false));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                int s = slotOf(p);
                if (s == slot) continue;
                Map<Integer, Invite> theirs = invites.get(p.getUUID());
                Invite sent = theirs == null ? null : theirs.get(slot);
                others.add(member(p.getUUID(), p, false, entered, roster(s).size(), sent != null && sent.expires() > server.getTickCount()));
            }
        }
        List<ModNetwork.TeamPacket.Pending> pending = new ArrayList<>();
        for (Invite i : invitesFor(player.getUUID())) {
            pending.add(new ModNetwork.TeamPacket.Pending(i.fromName(), roster(i.slot()).size(), (int) Math.max(0, i.expires() - server.getTickCount())));
        }
        ModNetwork.sendTeam(player, new ModNetwork.TeamPacket(entered, shared, maxSize(), leader == null ? "" : nameOf(leader), player.getUUID().equals(leader),
                entered ? team.maxCleared : 0, entered ? team.corruption : 0, entered ? team.floor : 0, members, others, pending));
    }

    private ModNetwork.TeamPacket.Member member(UUID id, @Nullable ServerPlayer p, boolean leader, boolean entered, int teamSize, boolean invited) {
        return new ModNetwork.TeamPacket.Member(id, nameOf(id), p != null, leader, entered && p != null && ModWorldGen.isGrieta(p.level()), teamSize, invited);
    }

    public void syncAll() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p);
    }

    // ------------------------------------------------------------------ guardar

    private static GrietaTeams load(MinecraftServer server, CompoundTag t) {
        GrietaTeams g = new GrietaTeams(server);
        g.next = Math.max(1, t.getInt("next"));
        g.zeroTaken = t.getBoolean("zeroTaken");
        g.legacy = t.getBoolean("legacy");
        g.legacyMax = t.getInt("legacyMax");
        g.legacyCorruption = t.getInt("legacyCorruption");
        for (Tag tag : t.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) tag;
            if (!p.hasUUID("id")) continue;
            UUID id = p.getUUID("id");
            g.home.put(id, p.getInt("home"));
            if (p.contains("guest")) g.guests.put(id, p.getInt("guest"));
            g.names.put(id, p.getString("name"));
            g.next = Math.max(g.next, p.getInt("home") + 1);
        }
        return g;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("next", next);
        t.putBoolean("zeroTaken", zeroTaken);
        t.putBoolean("legacy", legacy);
        t.putInt("legacyMax", legacyMax);
        t.putInt("legacyCorruption", legacyCorruption);
        ListTag list = new ListTag();
        home.forEach((id, slot) -> {
            CompoundTag p = new CompoundTag();
            p.putUUID("id", id);
            p.putInt("home", slot);
            if (guests.containsKey(id)) p.putInt("guest", guests.get(id));
            p.putString("name", names.getOrDefault(id, "?"));
            list.add(p);
        });
        t.put("players", list);
        return t;
    }
}
