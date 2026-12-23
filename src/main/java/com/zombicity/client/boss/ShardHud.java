package com.zombicity.client.boss;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.network.ClientGrietaState;
import com.zombicity.world.ModWorldGen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Contador de Pedazos de Grieta (son puntos, no estan en el inventario) junto a la barra rapida.
 * Se ve siempre en La Grieta y, afuera, si tienes alguno. Al recoger sale un "+N" que sube y se desvanece.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ShardHud {
    private static ItemStack icon;

    private ShardHud() {}

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator()) return;
        int count = ClientGrietaState.shards();
        if (count <= 0 && !ModWorldGen.isGrieta(mc.level)) return;
        if (icon == null) icon = new ItemStack(ModItems.GRIETA_SHARD.get());
        GuiGraphics g = event.getGuiGraphics();
        String text = String.valueOf(count);
        int x = event.getWindow().getGuiScaledWidth() / 2 + 98;
        int y = event.getWindow().getGuiScaledHeight() - 20;
        g.fill(x - 2, y - 1, x + 22 + mc.font.width(text), y + 18, 0x88000000);
        g.renderItem(icon, x, y);
        g.drawString(mc.font, text, x + 19, y + 5, 0xFFFF5555, true);

        float age = (System.currentTimeMillis() / 50L - ClientGrietaState.gainedAt()) + event.getPartialTick();
        if (age >= 0 && age < 40 && ClientGrietaState.gained() > 0) {
            int alpha = (int) (255 * Mth.clamp((40 - age) / 15.0F, 0.0F, 1.0F));
            if (alpha > 8) {
                String plus = "+" + ClientGrietaState.gained();
                g.drawString(mc.font, plus, x + 19, (int) (y - 6 - age * 0.35F), (alpha << 24) | 0xFFD24A, true);
            }
        }
    }
}
