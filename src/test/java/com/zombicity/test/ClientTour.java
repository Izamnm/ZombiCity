package com.zombicity.test;

import com.zombicity.ZombiCity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * SOLO DESARROLLO (no va en el jar): recorrido automatico para sacar capturas del juego.
 * Se activa con -Dzombicity.tour=true y lee los pasos de run/tour.txt:
 * cmd <comando> | wait <ticks> | look <yaw> <pitch> | shot <nombre> | camera <first|back|front> | gui <on|off> | use | quit
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientTour {
    private static Deque<String> steps;
    private static int waiting = 200;

    private ClientTour() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("zombicity.tour")) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (steps == null) {
            try {
                steps = new ArrayDeque<>(Files.readAllLines(Path.of("tour.txt")));
            } catch (Exception e) {
                ZombiCity.LOGGER.error("[TOUR] no hay tour.txt", e);
                steps = new ArrayDeque<>();
            }
        }
        if (waiting-- > 0) return;
        while (!steps.isEmpty()) {
            String line = steps.poll().trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            ZombiCity.LOGGER.info("[TOUR] {}", line);
            String[] parts = line.split(" ", 2);
            String arg = parts.length > 1 ? parts[1] : "";
            switch (parts[0]) {
                case "wait" -> { waiting = Integer.parseInt(arg); return; }
                case "cmd" -> {
                    IntegratedServer server = mc.getSingleplayerServer();
                    if (server != null) {
                        server.execute(() -> {
                            ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
                            if (sp != null) server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), arg);
                        });
                    }
                }
                case "celestial", "shockwave" -> {
                    // celestial KIND dx dz [carga] / shockwave radio: los lanza la Sombra mas cercana (solo para las capturas)
                    IntegratedServer server = mc.getSingleplayerServer();
                    String[] a = arg.split(" ");
                    String what = parts[0];
                    if (server != null) server.execute(() -> {
                        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
                        if (sp == null) return;
                        var bosses = sp.serverLevel().getEntitiesOfClass(com.zombicity.entity.boss.GrietaBoss.class, sp.getBoundingBox().inflate(40));
                        if (bosses.isEmpty()) return;
                        var boss = bosses.get(0);
                        if (what.equals("celestial")) {
                            var kind = com.zombicity.entity.boss.CelestialBlock.Kind.valueOf(a[0]);
                            net.minecraft.world.phys.Vec3 t = new net.minecraft.world.phys.Vec3(sp.getX() + Double.parseDouble(a[1]), boss.getY(), sp.getZ() + Double.parseDouble(a[2]));
                            int charge = a.length > 3 ? Integer.parseInt(a[3]) : 0;
                            com.zombicity.entity.boss.CelestialBlock.launch(sp.serverLevel(), boss, kind, t, charge,
                                    a.length > 4 ? Integer.parseInt(a[4]) : 0, a.length > 5 ? Integer.parseInt(a[5]) : 1, 1.0F);
                        } else {
                            com.zombicity.entity.boss.Shockwave.spawn(sp.serverLevel(), boss, boss.position(), Float.parseFloat(a[0]), 0.0F, 0xE01020, 0);
                        }
                    });
                }
                case "look" -> {
                    String[] a = arg.split(" ");
                    mc.player.setYRot(Float.parseFloat(a[0]));
                    mc.player.setXRot(Float.parseFloat(a[1]));
                    mc.player.yRotO = mc.player.getYRot();
                    mc.player.xRotO = mc.player.getXRot();
                }
                case "shot" -> {
                    Screenshot.grab(mc.gameDirectory, arg + ".png", mc.getMainRenderTarget(), msg -> {});
                    waiting = 2;
                    return;
                }
                case "camera" -> mc.options.setCameraType(switch (arg) {
                    case "back" -> CameraType.THIRD_PERSON_BACK;
                    case "front" -> CameraType.THIRD_PERSON_FRONT;
                    default -> CameraType.FIRST_PERSON;
                });
                case "gui" -> mc.options.hideGui = arg.equals("off");
                case "use" -> {
                    if (mc.gameMode != null) mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
                }
                case "slot" -> mc.player.getInventory().selected = Integer.parseInt(arg);
                case "attack", "interact" -> {
                    // El mob mas cercano enfrente (hasta 5 bloques)
                    net.minecraft.world.entity.Entity best = null;
                    double bestD = 25;
                    for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
                        boolean ok = parts[0].equals("attack") ? e instanceof net.minecraft.world.entity.monster.Monster
                                : e instanceof com.zombicity.entity.ExplorerEntity;
                        double d = e.distanceToSqr(mc.player);
                        if (ok && d < bestD) { best = e; bestD = d; }
                    }
                    if (best != null && mc.gameMode != null) {
                        if (parts[0].equals("attack")) {
                            mc.gameMode.attack(mc.player, best);
                            mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                        } else {
                            mc.gameMode.interact(mc.player, best, net.minecraft.world.InteractionHand.MAIN_HAND);
                        }
                    }
                }
                case "close" -> mc.setScreen(null);
                case "buy" -> {
                    // click en un hueco de la pantalla abierta (compra en la tienda)
                    if (mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> cs)
                        mc.gameMode.handleInventoryMouseClick(cs.getMenu().containerId, Integer.parseInt(arg), 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player);
                }
                case "warps" -> {
                    // (solo pruebas) fija hasta que piso vencio el equipo y construye/actualiza los atajos de la isla
                    var server = mc.getSingleplayerServer();
                    int max = Integer.parseInt(arg);
                    if (server != null) server.execute(() -> {
                        com.zombicity.tower.GrietaProgress.get(server).maxCleared = max;
                        com.zombicity.tower.RiftWarps.ensure(server.getLevel(com.zombicity.world.ModWorldGen.LA_GRIETA));
                    });
                }
                case "inventory" -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                case "pressstats" -> {
                    // pulsa el boton de stats del inventario (como lo haria el jugador)
                    if (mc.screen != null) for (var c : mc.screen.children())
                        if (c instanceof com.zombicity.client.ShopButton b) { b.onPress(); break; }
                }
                case "mouse" -> {
                    // mueve el raton (en pixeles de la interfaz) para ver tooltips
                    double scale = mc.getWindow().getGuiScale();
                    org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), Double.parseDouble(arg.split(" ")[0]) * scale, Double.parseDouble(arg.split(" ")[1]) * scale);
                }
                case "dump" -> {
                    for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
                        if (e instanceof net.minecraft.world.entity.LivingEntity l && l != mc.player && l.distanceTo(mc.player) < 40) {
                            ZombiCity.LOGGER.info("[TOUR] cliente: {} hp={}/{} death={} hurt={} pos={}", e.getType().getDescriptionId(),
                                    l.getHealth(), l.getMaxHealth(), l.deathTime, l.hurtTime, e.position());
                        }
                    }
                }
                case "key" -> { if (mc.screen != null) mc.screen.keyPressed(Integer.parseInt(arg), 0, 0); }
                case "respawn" -> { if (mc.player != null && mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } }
                case "quit" -> { mc.stop(); return; }
                default -> ZombiCity.LOGGER.warn("[TOUR] paso desconocido: {}", line);
            }
        }
    }
}
