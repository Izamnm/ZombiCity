package com.zombicity.client.skill;

import com.zombicity.ZombiCity;
import com.zombicity.skill.Skill;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class SkillIcons {
    private static final ResourceLocation[] ICONS = new ResourceLocation[Skill.values().length];

    static {
        for (Skill s : Skill.values()) ICONS[s.ordinal()] = new ResourceLocation(ZombiCity.MODID, "textures/gui/skill/" + s.id + ".png");
    }

    private SkillIcons() {}

    public static ResourceLocation of(Skill s) {
        return ICONS[s.ordinal()];
    }

    /** Dibuja el icono (16x16) a {@code size} pixeles. */
    public static void draw(GuiGraphics g, Skill s, int x, int y, int size) {
        g.blit(of(s), x, y, size, size, 0, 0, 16, 16, 16, 16);
    }
}
