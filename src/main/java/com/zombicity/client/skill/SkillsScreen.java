package com.zombicity.client.skill;

import com.zombicity.ModItems;
import com.zombicity.client.ShopButton;
import com.zombicity.network.ClientGrietaState;
import com.zombicity.network.ModNetwork;
import com.zombicity.skill.Skill;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Rama de habilidades: las 10 runas legendarias. A la izquierda la rejilla, a la derecha la runa elegida
 * con lo que hace en tu nivel, lo que gana en el siguiente y los saltos de los niveles 5 y 10.
 */
public class SkillsScreen extends Screen {
    public static final int W = 316, H = 206;
    private static final int CELL = 28, GRID_X = 10, GRID_Y = 40, DETAIL_X = 164, DETAIL_W = 144;
    private static final int BG = 0xFF1A0A14, PANEL = 0xFF2A1020, LINE = 0xFF4A2038;
    @Nullable
    private final Screen parent;
    private int left, top;
    private int selected;
    private ShopButton upgrade, equip;

    public SkillsScreen(@Nullable Screen parent) {
        super(Component.translatable("zombicity.skill.screen"));
        this.parent = parent;
        int eq = ClientGrietaState.equipped();
        selected = eq >= 0 ? eq : 0;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        upgrade = addRenderableWidget(new ShopButton(left + DETAIL_X, top + H - 26, 86, 20, Component.empty(),
                b -> ModNetwork.sendSkillAction(ModNetwork.SkillActionPacket.UPGRADE, selected)));
        upgrade.icon(new ItemStack(ModItems.GRIETA_SHARD.get()));
        equip = addRenderableWidget(new ShopButton(left + DETAIL_X + 88, top + H - 26, 56, 20, Component.empty(),
                b -> ModNetwork.sendSkillAction(ModNetwork.SkillActionPacket.EQUIP, selected)));
        addRenderableWidget(new ShopButton(left + 10, top + H - 26, 60, 20, Component.translatable("zombicity.stat.back"), b -> onClose()));
        refresh();
    }

    public void select(int i) {
        selected = i;
        refresh();
    }

    private Skill skill() {
        return Skill.values()[selected];
    }

    private boolean unlocked(Skill s) {
        return ClientGrietaState.awake() && ClientGrietaState.bestFloor() >= s.unlockFloor;
    }

    private void refresh() {
        if (upgrade == null) return;
        Skill s = skill();
        int lvl = ClientGrietaState.skill(s.ordinal());
        boolean open = unlocked(s);
        if (lvl >= Skill.MAX_LEVEL) {
            upgrade.setMessage(Component.translatable("zombicity.skill.max"));
            upgrade.active = false;
        } else {
            int cost = lvl == 0 ? s.learnCost : s.upgradeCost(lvl);
            upgrade.setMessage(Component.translatable(lvl == 0 ? "zombicity.skill.learn" : "zombicity.skill.upgrade", cost));
            upgrade.active = open && (ClientGrietaState.shards() >= cost || isCreative());
        }
        boolean isEq = ClientGrietaState.equipped() == s.ordinal();
        equip.setMessage(Component.translatable(isEq ? "zombicity.skill.equipped" : "zombicity.skill.equip"));
        boolean locked = ClientGrietaState.swapLocked() && !isCreative();
        if (locked && !isEq) equip.setMessage(Component.translatable("zombicity.skill.equip_locked"));
        equip.active = lvl > 0 && !isEq && !locked;
        equip.setTooltip(locked && !isEq ? net.minecraft.client.gui.components.Tooltip.create(Component.translatable("zombicity.skill.one_per_floor")) : null);
    }

    private boolean isCreative() {
        return minecraft != null && minecraft.player != null && minecraft.player.isCreative();
    }

    @Override
    public void tick() {
        refresh();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int cell = cellAt(mx, my);
        if (cell >= 0) {
            select(cell);
            if (minecraft != null) minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.4F));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private int cellAt(double mx, double my) {
        for (int i = 0; i < Skill.values().length; i++) {
            int x = left + GRID_X + (i % 5) * CELL, y = top + GRID_Y + (i / 5) * (CELL + 14);
            if (mx >= x && mx < x + CELL - 2 && my >= y && my < y + CELL - 2) return i;
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        // marco
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, ShopButton.DARK);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, ShopButton.GOLD);
        g.fill(left, top, left + W, top + H, BG);
        g.fillGradient(left, top, left + W, top + 30, 0xFF3A1430, BG);
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), left + W / 2, top + 7, 0xFFE8B84A);
        String key = SkillKeys.USE.getTranslatedKeyMessage().getString();
        g.drawCenteredString(font, Component.translatable("zombicity.skill.subtitle", key), left + W / 2, top + 19, 0xFFB89AC8);

        // rejilla de runas
        for (int i = 0; i < Skill.values().length; i++) {
            Skill s = Skill.values()[i];
            int x = left + GRID_X + (i % 5) * CELL, y = top + GRID_Y + (i / 5) * (CELL + 14);
            int lvl = ClientGrietaState.skill(i);
            boolean open = unlocked(s);
            boolean eq = ClientGrietaState.equipped() == i;
            int border = eq ? 0xFFFFE89A : i == selected ? 0xFFFFFFFF : lvl > 0 ? (0xFF000000 | s.color) : LINE;
            g.fill(x, y, x + CELL - 2, y + CELL - 2, border);
            g.fill(x + 1, y + 1, x + CELL - 3, y + CELL - 3, i == selected ? 0xFF3E1A3A : PANEL);
            SkillIcons.draw(g, s, x + 1, y + 1, 24);
            if (!open) {
                g.fill(x + 1, y + 1, x + CELL - 3, y + CELL - 3, 0xC0100008);
                drawLock(g, x + 9, y + 7);
            } else if (lvl == 0) {
                g.fill(x + 1, y + 1, x + CELL - 3, y + CELL - 3, 0x70100008);
            }
            String lv = !open ? Component.translatable("zombicity.skill.floor_short", s.unlockFloor).getString()
                    : lvl == 0 ? "-" : lvl >= Skill.MAX_LEVEL ? "MAX" : String.valueOf(lvl);
            int col = !open ? 0xFF8A6A7A : lvl >= Skill.MAX_LEVEL ? 0xFFFFD24A : lvl > 0 ? 0xFFFFFFFF : 0xFF8A6A7A;
            g.drawCenteredString(font, lv, x + (CELL - 2) / 2, y + CELL, col);
            if (eq) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 300);
                g.fill(x + CELL - 9, y - 2, x + CELL - 1, y + 6, 0xFFE8B84A);
                g.drawString(font, "E", x + CELL - 7, y - 1, 0xFF2A1020, false);
                g.pose().popPose();
            }
        }
        // pedazos y piso record debajo de la rejilla
        int by = top + GRID_Y + 2 * (CELL + 14) + 2;
        g.renderItem(new ItemStack(ModItems.GRIETA_SHARD.get()), left + GRID_X, by);
        g.drawString(font, String.valueOf(ClientGrietaState.shards()), left + GRID_X + 18, by + 4, 0xFFFF6B6B, true);
        g.drawString(font, Component.translatable("zombicity.skill.best", ClientGrietaState.bestFloor() >= 999 ? "∞" : ClientGrietaState.bestFloor()),
                left + GRID_X + 60, by + 4, 0xFFB89AC8, false);
        // (partido en lineas para que no se meta debajo del panel de la derecha)
        int ly = by + 20;
        for (FormattedCharSequence line : font.split(Component.translatable("zombicity.skill.one_at_a_time"), DETAIL_X - GRID_X - 8)) {
            g.drawString(font, line, left + GRID_X, ly, 0xFF8A6A7A, false);
            ly += 10;
        }

        renderDetail(g);
        super.render(g, mouseX, mouseY, partialTick);

        if (!ClientGrietaState.awake()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.fill(left, top + 30, left + W, top + H - 30, 0xE0100008);
            List<FormattedCharSequence> lines = font.split(Component.translatable("zombicity.skill.sleeping"), W - 40);
            int y = top + H / 2 - lines.size() * 6;
            for (FormattedCharSequence l : lines) {
                g.drawCenteredString(font, l, left + W / 2, y, 0xFFC890E0);
                y += 12;
            }
            g.pose().popPose();
        }

        int cell = cellAt(mouseX, mouseY);
        if (cell >= 0) {
            Skill s = Skill.values()[cell];
            g.renderTooltip(font, Component.translatable("zombicity.skill." + s.id).withStyle(st -> st.withColor(s.color)), mouseX, mouseY);
        }
    }

    private void drawLock(GuiGraphics g, int x, int y) {
        g.fill(x + 1, y, x + 7, y + 1, 0xFFB0A0A0);
        g.fill(x, y + 1, x + 1, y + 5, 0xFFB0A0A0);
        g.fill(x + 7, y + 1, x + 8, y + 5, 0xFFB0A0A0);
        g.fill(x - 1, y + 5, x + 9, y + 12, 0xFFE8B84A);
        g.fill(x + 3, y + 7, x + 5, y + 10, 0xFF2A1020);
    }

    private void renderDetail(GuiGraphics g) {
        Skill s = skill();
        int lvl = ClientGrietaState.skill(s.ordinal());
        boolean open = unlocked(s);
        int x = left + DETAIL_X, y = top + 34;
        g.fill(x - 4, y - 2, x + DETAIL_W + 2, top + H - 30, PANEL);
        SkillIcons.draw(g, s, x, y, 24);
        g.drawString(font, Component.translatable("zombicity.skill." + s.id).withStyle(ChatFormatting.BOLD), x + 28, y + 2, 0xFF000000 | s.color, true);
        MutableComponent lvText = lvl == 0 ? Component.translatable("zombicity.skill.not_learned")
                : Component.translatable("zombicity.skill.level", lvl, Skill.MAX_LEVEL);
        g.drawString(font, lvText, x + 28, y + 13, lvl > 0 ? 0xFFFFE89A : 0xFF8A6A7A, false);

        List<Line> lines = new ArrayList<>();
        lines.add(new Line(Component.translatable("zombicity.skill." + s.id + ".desc"), 0xFFD8C8E0));
        int shown = Math.max(1, lvl);
        lines.add(new Line(Component.translatable("zombicity.skill.now").append(Component.translatable("zombicity.skill." + s.id + ".stats", s.statArgs(shown))), 0xFFFFFFFF));
        if (lvl > 0 && lvl < Skill.MAX_LEVEL) {
            lines.add(new Line(Component.translatable("zombicity.skill.next").append(Component.translatable("zombicity.skill." + s.id + ".stats", s.statArgs(lvl + 1))), 0xFF7CFF7C));
        }
        lines.add(new Line(Component.translatable("zombicity.skill.at_level", 5).append(Component.translatable("zombicity.skill." + s.id + ".lv5")), lvl >= 5 ? 0xFF7CFF7C : 0xFF9A8AA8));
        lines.add(new Line(Component.translatable("zombicity.skill.at_level", 10).append(Component.translatable("zombicity.skill." + s.id + ".lv10")), lvl >= 10 ? 0xFFFFD24A : 0xFF9A8AA8));
        if (!open) {
            lines.add(new Line(ClientGrietaState.awake() ? Component.translatable("zombicity.skill.requires", s.unlockFloor)
                    : Component.translatable("zombicity.skill.requires_awake"), 0xFFFF6B6B));
        }
        int avail = top + H - 32 - (y + 28);
        float scale = 1.0F;
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (float sc : new float[]{1.0F, 0.85F, 0.75F, 0.66F}) {
            scale = sc;
            wrapped.clear();
            colors.clear();
            for (Line l : lines) {
                for (FormattedCharSequence f : font.split(l.text, (int) (DETAIL_W / sc))) {
                    wrapped.add(f);
                    colors.add(l.color);
                }
            }
            if (wrapped.size() * 10 * sc + lines.size() * 2 <= avail) break;
        }
        g.pose().pushPose();
        g.pose().translate(x, y + 28, 0);
        g.pose().scale(scale, scale, 1);
        int ly = 0;
        int prevColor = colors.isEmpty() ? 0 : colors.get(0);
        for (int i = 0; i < wrapped.size(); i++) {
            if (colors.get(i) != prevColor) {
                ly += 3;
                prevColor = colors.get(i);
            }
            g.drawString(font, wrapped.get(i), 0, ly, colors.get(i), false);
            ly += 10;
        }
        g.pose().popPose();
    }

    private record Line(Component text, int color) {}

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
