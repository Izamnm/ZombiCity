package com.zombicity.client.boss;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.world.ModWorldGen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Contador de Pedazos de Grieta junto a la barra rapida (solo en La Grieta). */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ShardHud {
    private static ItemStack icon;

    private ShardHud() {}

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || !ModWorldGen.isGrieta(mc.level)) return;
        if (icon == null) icon = new ItemStack(ModItems.GRIETA_SHARD.get());
        int count = mc.player.getInventory().countItem(ModItems.GRIETA_SHARD.get());
        GuiGraphics g = event.getGuiGraphics();
        int x = event.getWindow().getGuiScaledWidth() / 2 + 98;
        int y = event.getWindow().getGuiScaledHeight() - 20;
        g.fill(x - 2, y - 1, x + 22 + mc.font.width(String.valueOf(count)), y + 18, 0x88000000);
        g.renderItem(icon, x, y);
        g.drawString(mc.font, String.valueOf(count), x + 19, y + 5, 0xFFFF5555, true);
    }
}
