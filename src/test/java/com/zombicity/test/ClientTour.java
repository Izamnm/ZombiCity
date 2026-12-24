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

    private static boolean created;
    private static int idle;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("zombicity.tour")) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            // si el mundo "tour" no existe, se crea (creativo, con comandos)
            // (con --quickPlaySingleplayer de un mundo que no existe se queda en el menu principal o en uno de error)
            idle++;
            if (!created && !Boolean.getBoolean("zombicity.serverTour") && idle > 60 && mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.LevelLoadingScreen)
                    && !(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)
                    && !(mc.screen instanceof net.minecraft.client.gui.screens.GenericDirtMessageScreen)
                    && !mc.getLevelSource().levelExists("tour")) {
                ZombiCity.LOGGER.info("[TOUR] creando el mundo tour desde {}", mc.screen.getClass().getName());
                created = true;
                var settings = new net.minecraft.world.level.LevelSettings("tour", net.minecraft.world.level.GameType.CREATIVE, false,
                        net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.level.GameRules(), net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("tour", settings, new net.minecraft.world.level.levelgen.WorldOptions(20241224L, true, false),
                        net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions);
            }
            // aviso de "ajustes experimentales" al abrir un mundo con dimensiones nuevas: se acepta
            if (mc.screen != null && idle % 20 == 0) {
                for (var c : mc.screen.children()) {
                    if (c instanceof net.minecraft.client.gui.components.Button btn) {
                        String t = btn.getMessage().getString().toLowerCase(java.util.Locale.ROOT);
                        if (t.contains("proceed") || t.contains("continuar") || t.contains("know what")) {
                            ZombiCity.LOGGER.info("[TOUR] aceptando aviso: {}", t);
                            btn.onPress();
                            break;
                        }
                    }
                }
            }
            return;
        }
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
                    } else if (mc.player != null) {
                        // conectado a un servidor dedicado: como un jugador con op
                        mc.player.connection.sendCommand(arg.startsWith("/") ? arg.substring(1) : arg);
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
                case "face" -> {
                    // face X Y Z: mira hacia ese punto
                    String[] a = arg.split(" ");
                    double dx = Double.parseDouble(a[0]) - mc.player.getX(), dy = Double.parseDouble(a[1]) - mc.player.getEyeY(),
                            dz = Double.parseDouble(a[2]) - mc.player.getZ();
                    mc.player.setYRot((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D));
                    mc.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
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
                        com.zombicity.tower.GrietaProgress.of(server.getPlayerList().getPlayers().get(0)).maxCleared = max;
                        com.zombicity.tower.RiftWarps.ensure(server.getLevel(com.zombicity.world.ModWorldGen.LA_GRIETA), com.zombicity.tower.GrietaProgress.of(server.getPlayerList().getPlayers().get(0)));
                    });
                }
                case "skills" -> mc.setScreen(new com.zombicity.client.skill.SkillsScreen(null));
                case "lore" -> mc.setScreen(new com.zombicity.client.tome.LoreBookScreen());
                case "stats" -> mc.setScreen(new com.zombicity.client.StatsScreen(null));
                case "access" -> mc.setScreen(new com.zombicity.client.AccessibilityScreen(null));
                case "combo" -> {
                    // combo C P R: combo, puntos y rango en vivo (solo la pantalla)
                    String[] a = arg.split(" ");
                    com.zombicity.network.ClientGrietaState.setCombo(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]), 45, -1, Integer.parseInt(a[0]));
                }
                case "rank" -> {
                    String[] a = arg.split(" ");
                    com.zombicity.network.ClientGrietaState.setCombo(0, Integer.parseInt(a[1]), Integer.parseInt(a[0]), 0, Integer.parseInt(a[0]), Integer.parseInt(a[2]));
                }
                case "kills" -> com.zombicity.network.ClientGrietaState.setKills(Integer.parseInt(arg), false);
                case "corrupt", "bosscast", "ascend", "bossclear", "intro" -> {
                    var server = mc.getSingleplayerServer();
                    var id = mc.player.getUUID();
                    String[] a = arg.split(" ");
                    String what = parts[0];
                    if (server != null) server.execute(() -> {
                        var sp = server.getPlayerList().getPlayer(id);
                        if (sp == null) return;
                        switch (what) {
                            case "corrupt" -> {
                                // corrupt N F: nivel de corrupcion y piso a pintar de morado
                                var g = server.getLevel(com.zombicity.world.ModWorldGen.LA_GRIETA);
                                com.zombicity.tower.GrietaProgress.of(server.getPlayerList().getPlayers().get(0)).corruption = Integer.parseInt(a[0]);
                                if (a.length > 1 && g != null) com.zombicity.tower.CorruptDecor.corruptFloor(g, com.zombicity.tower.GrietaProgress.of(server.getPlayerList().getPlayers().get(0)), Integer.parseInt(a[1]));
                                for (var p : server.getPlayerList().getPlayers()) com.zombicity.tower.TowerManager.sync(p);
                            }
                            case "bosscast" -> {
                                var bosses = sp.serverLevel().getEntitiesOfClass(com.zombicity.entity.boss.GrietaBoss.class, sp.getBoundingBox().inflate(48),
                                        boss -> boss.isAlive() && !boss.isDeadOrDying());
                                if (!bosses.isEmpty()) bosses.get(0).castNow(Integer.parseInt(a[0]), Integer.parseInt(a[1]));
                            }
                            case "intro" -> com.zombicity.event.LoreEvents.intro(sp);
                            case "bossclear" -> {
                                // quita los jefes sin la animacion de muerte (explosiones y barra)
                                sp.serverLevel().getEntitiesOfClass(com.zombicity.entity.boss.GrietaBoss.class, sp.getBoundingBox().inflate(64))
                                        .forEach(net.minecraft.world.entity.Entity::discard);
                                sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(64),
                                        e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
                            }
                            case "ascend" -> {
                                for (var s : com.zombicity.stats.PlayerStats.Stat.values()) com.zombicity.stats.PlayerStats.setLevel(sp, s, s.maxLevel);
                                com.zombicity.stats.PlayerStats.setAscended(sp, true);
                                com.zombicity.stats.PlayerStats.setLevel(sp, com.zombicity.stats.PlayerStats.Stat.STRENGTH, 44);
                                com.zombicity.stats.PlayerStats.setLevel(sp, com.zombicity.stats.PlayerStats.Stat.HEALTH, 52);
                            }
                            default -> {}
                        }
                    });
                }
                case "skill" -> com.zombicity.client.skill.SkillKeys.press();
                case "learn" -> {
                    // learn ID N: sube la habilidad N niveles (en creativo no cuesta)
                    String[] a = arg.split(" ");
                    for (int i = 0; i < Integer.parseInt(a[1]); i++)
                        com.zombicity.network.ModNetwork.sendSkillAction(com.zombicity.network.ModNetwork.SkillActionPacket.UPGRADE, Integer.parseInt(a[0]));
                }
                case "equip" -> {
                    // equipa la habilidad (despues "ready" quita la espera, solo para el recorrido)
                    com.zombicity.network.ModNetwork.sendSkillAction(com.zombicity.network.ModNetwork.SkillActionPacket.EQUIP, Integer.parseInt(arg));
                }
                case "ready" -> {
                    var server = mc.getSingleplayerServer();
                    var id = mc.player.getUUID();
                    if (server != null) server.execute(() -> {
                        var sp = server.getPlayerList().getPlayer(id);
                        if (sp != null) { com.zombicity.skill.PlayerSkills.clearCooldown(sp); com.zombicity.skill.PlayerSkills.sync(sp); }
                    });
                }
                case "inventory" -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                case "pressstats" -> {
                    // pulsa el boton de stats del inventario (como lo haria el jugador)
                    if (mc.screen != null) for (var c : mc.screen.children())
                        if (c instanceof com.zombicity.client.ShopButton b) { b.onPress(); break; }
                }
                case "team" -> mc.setScreen(new com.zombicity.client.TeamScreen(null));
                case "click" -> {
                    // click CLAVE: aprieta el boton de la pantalla que tenga ese texto (como lo haria el jugador)
                    String want = net.minecraft.network.chat.Component.translatable(arg).getString();
                    boolean found = false;
                    if (mc.screen != null) for (var c : java.util.List.copyOf(mc.screen.children())) {
                        if (c instanceof net.minecraft.client.gui.components.Button b && b.active && b.getMessage().getString().equals(want)) {
                            b.onPress();
                            found = true;
                            break;
                        }
                    }
                    ZombiCity.LOGGER.info("[TOUR] click {} -> {}", want, found);
                }
                case "torune" -> {
                    // torune Y: a la runa apagada mas cercana del cruce de lava (los bloques de runa estan a esa altura)
                    int y = Integer.parseInt(arg);
                    net.minecraft.core.BlockPos best = null;
                    for (var pos : net.minecraft.core.BlockPos.betweenClosed(mc.player.getBlockX() - 24, y, mc.player.getBlockZ() - 24, mc.player.getBlockX() + 24, y, mc.player.getBlockZ() + 24)) {
                        if (mc.level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.SHROOMLIGHT)
                                && (best == null || pos.distToCenterSqr(mc.player.position()) < best.distToCenterSqr(mc.player.position()))) best = pos.immutable();
                    }
                    ZombiCity.LOGGER.info("[TOUR] runa {}", best);
                    if (best != null) mc.player.connection.sendCommand("tp @s " + (best.getX() + 0.5) + " " + (y + 1) + " " + (best.getZ() + 0.5));
                }
                // Para coordinar dos clientes: mark X avisa y until X espera ese aviso
                case "mark" -> {
                    try { Files.writeString(Path.of(System.getProperty("java.io.tmpdir"), "zombicity_tour_" + arg), "x"); }
                    catch (java.io.IOException e) { ZombiCity.LOGGER.error("[TOUR] mark", e); }
                }
                case "until" -> {
                    if (!Files.exists(Path.of(System.getProperty("java.io.tmpdir"), "zombicity_tour_" + arg))) {
                        steps.addFirst(line);
                        waiting = 10;
                        return;
                    }
                }
                case "where" -> ZombiCity.LOGGER.info("[TOUR] estoy en {} {} vida {}", mc.level.dimension().location(), mc.player.position(), mc.player.getHealth());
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
