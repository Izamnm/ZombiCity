package com.zombicity.client.combo;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.event.HeartCounter;
import com.zombicity.network.ClientGrietaState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Contador chiquito en rojo (esquina inferior derecha) de los zombis que llevas hacia el corazon seguro:
 * aparece al matar un zombi en el mundo normal y se desvanece a los pocos segundos.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HeartCountHud {
    public static final int SHOW = 60, FADE = 25;
    private static ItemStack icon;

    private HeartCountHud() {}

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        float age = System.currentTimeMillis() / 50.0F - ClientGrietaState.killsAt();
        boolean heart = ClientGrietaState.heartDropped();
        int show = heart ? SHOW * 2 : SHOW;
        if (age < 0 || age > show + FADE) return;
        float alpha = Mth.clamp((show + FADE - age) / FADE, 0.0F, 1.0F) * Mth.clamp(age / 4.0F, 0.0F, 1.0F);
        int a = (int) (alpha * 255);
        if (a < 10) return;
        if (icon == null) icon = new ItemStack(ModItems.ZOMBIE_HEART.get());
        GuiGraphics g = event.getGuiGraphics();
        int w = event.getWindow().getGuiScaledWidth(), h = event.getWindow().getGuiScaledHeight();
        Component text = heart ? Component.translatable("zombicity.heart.counter_done")
                : Component.literal(ClientGrietaState.kills() + "/" + HeartCounter.GUARANTEED);
        float scale = 0.75F;
        int tw = (int) (mc.font.width(text) * scale);
        int x = w - tw - 16, y = h - 14;
        g.pose().pushPose();
        g.pose().translate(x - 10, y - 2, 0);
        g.pose().scale(0.6F, 0.6F, 1.0F);
        if (alpha > 0.5F) g.renderItem(icon, 0, 0);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(mc.font, text, 0, 0, (a << 24) | (heart ? 0xFF5555 : 0xD83030), true);
        g.pose().popPose();
    }
}
