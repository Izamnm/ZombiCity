package com.zombicity.client.skill;

import com.mojang.blaze3d.platform.InputConstants;
import com.zombicity.ZombiCity;
import com.zombicity.network.ModNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Tecla V: usa la runa legendaria equipada (se puede cambiar en Controles). */
public final class SkillKeys {
    public static final KeyMapping USE = new KeyMapping("key.zombicity.skill", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.zombicity");

    private SkillKeys() {}

    @Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        private Register() {}

        @SubscribeEvent
        public static void onRegister(RegisterKeyMappingsEvent event) {
            event.register(USE);
        }
    }

    @Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT)
    public static final class Tick {
        private Tick() {}

        @SubscribeEvent
        public static void onTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            while (USE.consumeClick()) {
                if (mc.screen == null) ModNetwork.sendSkillAction(ModNetwork.SkillActionPacket.USE, -1);
            }
        }
    }

    /** Para el recorrido de pruebas: como si se apretara la tecla. */
    public static void press() {
        ModNetwork.sendSkillAction(ModNetwork.SkillActionPacket.USE, -1);
    }
}
