package com.zombicity.client;

import com.zombicity.network.ClientGrietaState;
import com.zombicity.network.ModNetwork;
import com.zombicity.network.ModNetwork.TeamActionPacket;
import com.zombicity.network.ModNetwork.TeamPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Tu equipo de La Grieta: a la izquierda quienes suben contigo, a la derecha los demas jugadores del mundo con su boton
 * de invitar, y arriba las invitaciones que te mandaron. Hasta que entras a La Grieta solo habla de "equipo" (sin spoilers).
 */
public class TeamScreen extends Screen {
    public static final int W = 316, H = 206;
    private static final int BG = 0xFF1A0A14, PANEL = 0xFF2A1020, LINE = 0xFF4A2038;
    private static final int COL_W = 146, LEFT_X = 8, RIGHT_X = 162, LIST_Y = 48, ROW = 20, ROWS = 5;
    @Nullable
    private final Screen parent;
    private int left, top, scroll, memberScroll, age;
    @Nullable
    private TeamPacket shown;

    public TeamScreen(@Nullable Screen parent) {
        super(Component.translatable("zombicity.team.open"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (age == 0) ModNetwork.sendTeamAction(TeamActionPacket.REFRESH, null, "");
        rebuild();
    }

    @Override
    public void tick() {
        // Se refresca sola: quien entra, quien sale, quien acepto
        if (++age % 20 == 0) ModNetwork.sendTeamAction(TeamActionPacket.REFRESH, null, "");
        if (shown != ClientGrietaState.team()) rebuild();
    }

    /** Vuelve a poner los botones segun lo ultimo que mando el servidor. */
    private void rebuild() {
        clearWidgets();
        TeamPacket t = shown = ClientGrietaState.team();
        addRenderableWidget(new ShopButton(left + 8, top + H - 26, 60, 20, Component.translatable("zombicity.stat.back"), b -> onClose()));
        if (t == null) return;
        scroll = Math.max(0, Math.min(scroll, t.others().size() - rows(t)));
        memberScroll = Math.max(0, Math.min(memberScroll, t.members().size() - rows(t)));
        if (t.shared()) return;

        if (t.members().size() > 1) {
            ShopButton leave = addRenderableWidget(new ShopButton(left + LEFT_X + 64, top + H - 26, 82, 20,
                    Component.translatable(t.isLeader() ? "zombicity.team.disband" : "zombicity.team.leave"), b -> act(TeamActionPacket.LEAVE, null, "")));
            leave.setTooltip(Tooltip.create(Component.translatable((t.isLeader() ? "zombicity.team.disband.tip" : "zombicity.team.leave.tip") + (t.entered() ? "" : ".plain"))));
        }
        int y0 = top + listY(t);
        for (int i = 0; i < Math.min(rows(t), t.members().size()); i++) {
            TeamPacket.Member m = t.members().get(i + memberScroll);
            if (!t.isLeader() || m.leader()) continue;
            ShopButton kick = addRenderableWidget(new ShopButton(left + LEFT_X + COL_W - 17, y0 + i * ROW + 2, 14, 14, Component.literal("x"),
                    b -> act(TeamActionPacket.KICK, m.id(), "")));
            kick.setTooltip(Tooltip.create(Component.translatable("zombicity.team.kick.tip", m.name())));
        }
        boolean full = t.members().size() >= t.max();
        for (int i = 0; i < Math.min(rows(t), t.others().size()); i++) {
            TeamPacket.Member m = t.others().get(i + scroll);
            ShopButton invite = addRenderableWidget(new ShopButton(left + RIGHT_X + COL_W - 55, y0 + i * ROW + 1, 52, 16,
                    Component.translatable(m.invited() ? "zombicity.team.invited_short" : "zombicity.team.invite"), b -> act(TeamActionPacket.INVITE, m.id(), "")));
            invite.active = !m.invited() && !full && m.teamSize() <= 1;
            if (m.teamSize() > 1) invite.setTooltip(Tooltip.create(Component.translatable("zombicity.team.other_team", m.name())));
            else if (full) invite.setTooltip(Tooltip.create(Component.translatable("zombicity.team.full", t.max())));
        }
        if (!t.invites().isEmpty()) {
            String from = t.invites().get(0).from();
            addRenderableWidget(new ShopButton(left + W - 126, top + 31, 58, 16, Component.translatable("zombicity.team.accept"), b -> act(TeamActionPacket.ACCEPT, null, from)));
            addRenderableWidget(new ShopButton(left + W - 66, top + 31, 58, 16, Component.translatable("zombicity.team.decline"), b -> act(TeamActionPacket.DECLINE, null, from)));
        }
    }

    private void act(int action, @Nullable UUID target, String name) {
        ModNetwork.sendTeamAction(action, target, name);
        ModNetwork.sendTeamAction(TeamActionPacket.REFRESH, null, "");
    }

    /** Con una invitacion arriba, las listas bajan una fila. */
    private static int listY(TeamPacket t) {
        return LIST_Y + (t.invites().isEmpty() ? 0 : ROW);
    }

    private static int rows(TeamPacket t) {
        return t.invites().isEmpty() ? ROWS : ROWS - 1;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int d = delta > 0 ? -1 : 1;
        if (mx < left + W / 2.0D) memberScroll += d;
        else scroll += d;
        rebuild();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, ShopButton.DARK);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, ShopButton.GOLD);
        g.fill(left, top, left + W, top + H, BG);
        g.fillGradient(left, top, left + W, top + 30, 0xFF3A1430, BG);
        TeamPacket t = shown;
        Component heading = t != null && t.entered() ? Component.translatable("zombicity.team.screen") : title;
        g.drawCenteredString(font, heading.copy().withStyle(ChatFormatting.BOLD), left + W / 2, top + 6, 0xFFE8B84A);
        if (t == null) {
            g.drawCenteredString(font, Component.translatable("zombicity.team.loading"), left + W / 2, top + H / 2, 0xFFB89AC8);
            super.render(g, mouseX, mouseY, partialTick);
            return;
        }
        // De quien es la torre y como va
        Component tower = !t.entered() ? plainStatus(t) : t.shared() ? Component.translatable("zombicity.team.tower_shared")
                : t.members().size() <= 1 ? Component.translatable("zombicity.team.tower_solo")
                : t.isLeader() ? Component.translatable("zombicity.team.tower_yours") : Component.translatable("zombicity.team.tower_of", t.leader());
        g.drawCenteredString(font, tower, left + W / 2, top + 18, 0xFFB89AC8);

        if (!t.invites().isEmpty()) {
            TeamPacket.Pending p = t.invites().get(0);
            g.fill(left + 6, top + 29, left + W - 6, top + 49, 0xFF5A4A10);
            g.fill(left + 7, top + 30, left + W - 7, top + 48, 0xFF33280A);
            String text = Component.translatable("zombicity.team.invited_you", p.from(), ClientGrietaState.inviteSeconds(p)).getString();
            g.drawString(font, font.plainSubstrByWidth(text, W - 144), left + 11, top + 35, 0xFFFFE89A, false);
        }

        int y0 = top + listY(t), rows = rows(t);
        g.drawString(font, Component.translatable(t.entered() ? "zombicity.team.members" : "zombicity.team.plain_members", t.members().size(), t.shared() ? "∞" : t.max()), left + LEFT_X, y0 - 11, 0xFFFFE89A, false);
        g.drawString(font, Component.translatable("zombicity.team.players"), left + RIGHT_X, y0 - 11, 0xFFFFE89A, false);
        panel(g, left + LEFT_X, y0, rows);
        panel(g, left + RIGHT_X, y0, rows);
        for (int i = 0; i < Math.min(rows, t.members().size()); i++) row(g, t.members().get(i + memberScroll), left + LEFT_X, y0 + i * ROW, t.isLeader() ? 40 : 24, true);
        for (int i = 0; i < Math.min(rows, t.others().size()); i++) row(g, t.others().get(i + scroll), left + RIGHT_X, y0 + i * ROW, 78, false);
        if (t.others().isEmpty()) {
            int y = y0 + 8;
            for (FormattedCharSequence line : font.split(Component.translatable(!t.shared() ? "zombicity.team.nobody" : t.entered() ? "zombicity.team.shared" : "zombicity.team.shared.plain"), COL_W - 14)) {
                g.drawString(font, line, left + RIGHT_X + 7, y, 0xFF9A8AA8, false);
                y += 10;
            }
        }
        bar(g, left + LEFT_X + COL_W - 2, y0, rows, t.members().size(), memberScroll);
        bar(g, left + RIGHT_X + COL_W - 2, y0, rows, t.others().size(), scroll);

        // Como va la torre y que significa el equipo
        int fy = top + LIST_Y + ROWS * ROW + 4;
        if (t.entered()) drawProgress(g, t, fy);
        else if (!t.shared()) g.drawString(font, Component.translatable("zombicity.team.plain_tip"), left + LEFT_X, fy + 4, 0xFF9A8AA8, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** Tu equipo, sin decir para que es. */
    private static Component plainStatus(TeamPacket t) {
        return t.shared() ? Component.translatable("zombicity.team.shared.plain")
                : t.members().size() <= 1 ? Component.translatable("zombicity.team.plain_solo")
                : t.isLeader() ? Component.translatable("zombicity.team.plain_yours") : Component.translatable("zombicity.team.plain_of", t.leader());
    }

    private void drawProgress(GuiGraphics g, TeamPacket t, int y) {
        Component progress = Component.translatable("zombicity.team.progress", t.maxCleared());
        if (t.corruption() > 0) progress = progress.copy().append(" · ").append(Component.translatable("zombicity.team.corrupt", t.corruption()).withStyle(ChatFormatting.LIGHT_PURPLE));
        g.drawString(font, progress, left + LEFT_X, y, 0xFFFFFFFF, false);
        List<FormattedCharSequence> tip = font.split(Component.translatable(t.shared() ? "zombicity.team.tip_shared" : "zombicity.team.tip"), (int) ((W - 16) / 0.75F));
        g.pose().pushPose();
        g.pose().translate(left + LEFT_X, y + 11, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        for (int i = 0; i < Math.min(2, tip.size()); i++) g.drawString(font, tip.get(i), 0, i * 10, 0xFF9A8AA8, false);
        g.pose().popPose();
    }

    private void panel(GuiGraphics g, int x, int y, int rows) {
        g.fill(x - 1, y - 1, x + COL_W + 1, y + rows * ROW + 1, LINE);
        g.fill(x, y, x + COL_W, y + rows * ROW, PANEL);
    }

    private void bar(GuiGraphics g, int x, int y, int rows, int total, int at) {
        if (total <= rows) return;
        int h = rows * ROW, size = Math.max(8, h * rows / total);
        int off = (h - size) * at / Math.max(1, total - rows);
        g.fill(x, y, x + 2, y + h, LINE);
        g.fill(x, y + off, x + 2, y + off + size, ShopButton.GOLD);
    }

    /** Cara, nombre y donde esta. */
    private void row(GuiGraphics g, TeamPacket.Member m, int x, int y, int reserved, boolean mate) {
        PlayerInfo info = minecraft == null || minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(m.id());
        ResourceLocation skin = info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(m.id());
        if (!m.online()) g.setColor(0.45F, 0.45F, 0.45F, 1.0F);
        PlayerFaceRenderer.draw(g, skin, x + 3, y + 4, 12);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        int room = COL_W - reserved;
        String name = font.plainSubstrByWidth((m.leader() ? "★ " : "") + m.name(), room);
        g.drawString(font, name, x + 19, y + 2, !m.online() ? 0xFF8A7A8A : m.leader() ? 0xFFFFE89A : 0xFFFFFFFF, false);
        Component state = Component.translatable(!m.online() ? "zombicity.team.offline_short" : !mate && m.teamSize() > 1 ? "zombicity.team.in_team"
                : shown == null || !shown.entered() ? "zombicity.team.plain_online" : m.inside() ? "zombicity.team.inside" : "zombicity.team.outside", m.teamSize());
        g.pose().pushPose();
        g.pose().translate(x + 19, y + 12, 0);
        g.pose().scale(0.7F, 0.7F, 1);
        g.drawString(font, font.plainSubstrByWidth(state.getString(), (int) (room / 0.7F)), 0, 0, m.online() ? 0xFF7CC8A0 : 0xFF6A5A6A, false);
        g.pose().popPose();
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
