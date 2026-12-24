package com.zombicity.client;

import com.zombicity.ZombiCity;
import com.zombicity.network.ClientGrietaState;
import com.zombicity.world.ModWorldGen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/**
 * La Grieta Corrupta por dentro: la niebla y el aire se vuelven morados (el cielo y la luna los pinta GrietaSkyEffects),
 * y flotan motas moradas y chispas de portal alrededor del jugador.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT)
public final class CorruptClient {
    private static final float[] PURPLE_FOG = {0.27F, 0.07F, 0.42F};
    private static final DustParticleOptions MOTE = new DustParticleOptions(new Vector3f(0.65F, 0.3F, 1.0F), 0.9F);

    private CorruptClient() {}

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && ModWorldGen.isGrieta(mc.level) && ClientGrietaState.corruption() > 0;
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!active()) return;
        float k = 0.8F;
        event.setRed(event.getRed() * (1 - k) + PURPLE_FOG[0] * k);
        event.setGreen(event.getGreen() * (1 - k) + PURPLE_FOG[1] * k);
        event.setBlue(event.getBlue() * (1 - k) + PURPLE_FOG[2] * k);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !active()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.player == null) return;
        Player p = mc.player;
        RandomSource r = p.getRandom();
        int motes = AccessibilityClient.reducedParticles() ? (p.tickCount % 4 == 0 ? 1 : 0) : 4;
        for (int i = 0; i < motes; i++) {
            double x = p.getX() + (r.nextDouble() - 0.5D) * 24, y = p.getY() + (r.nextDouble() - 0.3D) * 10, z = p.getZ() + (r.nextDouble() - 0.5D) * 24;
            // nada pegado a la camara
            if (Math.abs(x - p.getX()) < 2 && Math.abs(z - p.getZ()) < 2) continue;
            if (i == 0) mc.level.addParticle(ParticleTypes.REVERSE_PORTAL, x, y, z, 0, 0.01D, 0);
            else mc.level.addParticle(MOTE, x, y, z, 0, 0, 0);
        }
    }
}
