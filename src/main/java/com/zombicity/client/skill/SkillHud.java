package com.zombicity.client.skill;

import com.zombicity.ZombiCity;
import com.zombicity.network.ClientGrietaState;
import com.zombicity.skill.Skill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** La runa equipada a la izquierda de la barra rapida, con su tecla y la espera que le queda. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT)
public final class SkillHud {
    private SkillHud() {}

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        Skill skill = Skill.byIndex(ClientGrietaState.equipped());
        if (skill == null) return;
        GuiGraphics g = event.getGuiGraphics();
        int w = event.getWindow().getGuiScaledWidth(), h = event.getWindow().getGuiScaledHeight();
        int x = w / 2 - 91 - 26 - (mc.player.getOffhandItem().isEmpty() ? 0 : 29), y = h - 23;
        float left = ClientGrietaState.cooldownLeft(event.getPartialTick());
        int color = 0xFF000000 | skill.color;
        g.fill(x - 1, y - 1, x + 23, y + 23, 0xFF120408);
        g.fill(x, y, x + 22, y + 22, left > 0 ? 0xFF4A3A20 : 0xFFE8B84A);
        g.fill(x + 1, y + 1, x + 21, y + 21, 0xFF1C0C20);
        SkillIcons.draw(g, skill, x + 3, y + 3, 16);
        if (left > 0) {
            float frac = Math.min(1.0F, left / ClientGrietaState.cooldownTotal());
            int hh = Math.round(20 * frac);
            g.fill(x + 1, y + 21 - hh, x + 21, y + 21, 0xB0000000);
            String t = left >= 20 ? String.valueOf((int) Math.ceil(left / 20.0F)) : Skill.fmt(Math.round(left / 2.0F) / 10.0F);
            g.drawString(mc.font, t, x + 11 - mc.font.width(t) / 2, y + 7, 0xFFFFFFFF, true);
        } else {
            // brillo cuando esta lista
            float pulse = (float) (0.5F + 0.5F * Math.sin(System.currentTimeMillis() / 250.0D));
            int a = (int) (60 + 80 * pulse);
            g.fill(x + 1, y + 1, x + 21, y + 2, (a << 24) | (color & 0xFFFFFF));
            g.fill(x + 1, y + 20, x + 21, y + 21, (a << 24) | (color & 0xFFFFFF));
        }
        // tecla
        String key = SkillKeys.USE.getTranslatedKeyMessage().getString();
        if (key.length() > 3) key = key.substring(0, 3);
        int kw = mc.font.width(key);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x - 2, y - 6, x + kw + 2, y + 3, 0xE0120408);
        g.drawString(mc.font, key, x, y - 5, 0xFFE8B84A, false);
        if (skill == Skill.SHADOW_EXCHANGE && ClientGrietaState.mark()) {
            g.fill(x + 17, y + 17, x + 21, y + 21, color);
        }
        g.pose().popPose();
    }
}
