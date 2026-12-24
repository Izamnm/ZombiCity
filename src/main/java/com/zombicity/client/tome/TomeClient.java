package com.zombicity.client.tome;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Estado del lado del cliente: cuanto esta abierto el codice que tienes en la mano. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT)
public final class TomeClient {
    /** Ticks que tarda en abrirse al seleccionarlo. */
    public static final int OPEN_TICKS = 12;
    private static int open, prevOpen;
    private static int age;

    private TomeClient() {}

    public static void openScreen() {
        Minecraft.getInstance().setScreen(new AncientTomeScreen());
    }

    public static void openLore() {
        Minecraft.getInstance().setScreen(new LoreBookScreen());
    }

    private static boolean isBook(net.minecraft.world.item.ItemStack stack) {
        return stack.is(ModItems.ANCIENT_TOME.get()) || stack.is(ModItems.LORE_BOOK.get());
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = Minecraft.getInstance().player;
        prevOpen = open;
        boolean held = player != null && (isBook(player.getMainHandItem()) || isBook(player.getOffhandItem()));
        if (held) {
            open = Math.min(open + 1, OPEN_TICKS);
            age++;
        } else {
            open = 0;
            prevOpen = 0;
            age = 0;
        }
    }

    /** 0 = cerrado, 1 = abierto del todo (con un pequeno rebote al final). */
    public static float openness(float partial) {
        float t = Mth.clamp(Mth.lerp(partial, prevOpen, open) / OPEN_TICKS, 0.0F, 1.0F);
        float eased = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        return eased + Mth.sin(t * (float) Math.PI) * 0.08F;
    }

    public static float time(float partial) {
        return age + partial;
    }
}
