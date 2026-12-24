package com.zombicity.client;

import com.zombicity.ZombiCity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Botoncitos en el inventario (al lado del libro de recetas): tu equipo y, cuando ya entraste a La Grieta, tus stats y la rama de habilidades. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT)
public final class InventoryStatsButton {
    private static final int OFFSET_X = 126, OFFSET_Y = 61, SKILLS_X = 142, TEAM_X = 158, W = 15;

    private InventoryStatsButton() {}

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) return;
        Button button = new Button(inv.getGuiLeft() + OFFSET_X, inv.getGuiTop() + OFFSET_Y, b -> Minecraft.getInstance().setScreen(new StatsScreen(inv)));
        button.setTooltip(Tooltip.create(Component.translatable("zombicity.stat.open")));
        button.visible = com.zombicity.network.ClientGrietaState.entered();
        event.addListener(button);
        SkillButton skills = new SkillButton(inv.getGuiLeft() + SKILLS_X, inv.getGuiTop() + OFFSET_Y,
                b -> Minecraft.getInstance().setScreen(new com.zombicity.client.skill.SkillsScreen(inv)));
        skills.setTooltip(Tooltip.create(Component.translatable("zombicity.skill.open")));
        skills.visible = com.zombicity.network.ClientGrietaState.entered();
        event.addListener(skills);
        TeamButton team = new TeamButton(inv.getGuiLeft() + teamX(), inv.getGuiTop() + OFFSET_Y,
                b -> Minecraft.getInstance().setScreen(new TeamScreen(inv)));
        team.setTooltip(Tooltip.create(Component.translatable("zombicity.team.open")));
        event.addListener(team);
    }

    /** Sin los otros dos botones, el del equipo ocupa el primer lugar. */
    private static int teamX() {
        return com.zombicity.network.ClientGrietaState.entered() ? TEAM_X : OFFSET_X;
    }

    /** El libro de recetas mueve el inventario: el boton lo sigue. */
    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) return;
        for (var child : inv.children()) {
            if (child instanceof Button b) {
                b.setPosition(inv.getGuiLeft() + OFFSET_X, inv.getGuiTop() + OFFSET_Y);
                b.visible = com.zombicity.network.ClientGrietaState.entered();
            }
            if (child instanceof SkillButton b) {
                b.setPosition(inv.getGuiLeft() + SKILLS_X, inv.getGuiTop() + OFFSET_Y);
                b.visible = com.zombicity.network.ClientGrietaState.entered();
            }
            if (child instanceof TeamButton b) b.setPosition(inv.getGuiLeft() + teamX(), inv.getGuiTop() + OFFSET_Y);
        }
    }

    /** Dos personitas; con un punto amarillo si te invitaron a un equipo. */
    private static final class TeamButton extends ShopButton {
        TeamButton(int x, int y, OnPress onPress) {
            super(x, y, W, 18, Component.empty(), onPress);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(g, mouseX, mouseY, partialTick);
            int x = getX(), y = getY();
            person(g, x + 8, y + 4, 0xFF7FB8FF);
            person(g, x + 3, y + 6, 0xFFFFE0A0);
            var team = com.zombicity.network.ClientGrietaState.team();
            if (team != null && !team.invites().isEmpty() && System.currentTimeMillis() / 400 % 2 == 0) {
                g.fill(x + W - 5, y - 1, x + W + 1, y + 5, 0xFF2A1020);
                g.fill(x + W - 4, y, x + W, y + 4, 0xFFFFE040);
            }
        }

        private static void person(GuiGraphics g, int x, int y, int color) {
            g.fill(x, y, x + 4, y + 4, color);
            g.fill(x - 1, y + 5, x + 5, y + 9, color);
        }
    }

    private static final class SkillButton extends ShopButton {
        SkillButton(int x, int y, OnPress onPress) {
            super(x, y, W, 18, Component.empty(), onPress);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(g, mouseX, mouseY, partialTick);
            com.zombicity.client.skill.SkillIcons.draw(g, com.zombicity.skill.Skill.SHADOW_STEP, getX() + 1, getY() + 2, 13);
        }
    }

    private static final class Button extends ShopButton {
        Button(int x, int y, OnPress onPress) {
            super(x, y, W, 18, Component.empty(), onPress);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(g, mouseX, mouseY, partialTick);
            // Icono: cuatro barritas con los colores de salud, fuerza, velocidad e inteligencia
            int[] colors = {0xFFFF5555, 0xFFFFAA00, 0xFF55FFFF, 0xFFFF55FF};
            int[] heights = {6, 10, 8, 12};
            int bx = getX() + 2, base = getY() + 14;
            for (int i = 0; i < 4; i++) {
                g.fill(bx + i * 3, base - heights[i], bx + i * 3 + 2, base, colors[i]);
            }
        }
    }
}
