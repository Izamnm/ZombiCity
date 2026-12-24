package com.zombicity.skill;

import com.zombicity.ZombiCity;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Cosas que pasan unos ticks despues (los golpes de la Mutilacion, la caida de la Autoridad...). */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class ServerTasks {
    private record Task(long due, Runnable run) {}

    private static final List<Task> TASKS = new ArrayList<>();
    private static long now;

    private ServerTasks() {}

    public static void later(int ticks, Runnable run) {
        TASKS.add(new Task(now + Math.max(1, ticks), run));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        now++;
        if (TASKS.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (t.due <= now) {
                due.add(t);
                it.remove();
            }
        }
        for (Task t : due) {
            try {
                t.run.run();
            } catch (RuntimeException e) {
                ZombiCity.LOGGER.error("Skill task failed", e);
            }
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        TASKS.clear();
    }

    /** Para las pruebas: corre todo lo pendiente ya. */
    public static void flush(MinecraftServer server) {
        while (!TASKS.isEmpty()) {
            List<Task> all = new ArrayList<>(TASKS);
            TASKS.clear();
            all.forEach(t -> t.run.run());
        }
    }
}
