package com.zombicity.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.zombicity.ZombiCity;
import com.zombicity.tower.FloorObjective;
import com.zombicity.tower.GrietaProgress;
import com.zombicity.tower.TowerManager;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;
import java.util.Locale;

/**
 * Comando de administrador (permiso 2, como /tp) para probar La Grieta en un servidor:
 * /lagrieta piso N            lleva al equipo al piso N (empieza ahi como si ya hubieran despejado el anterior)
 * /lagrieta objetivo TIPO     fuerza el objetivo de los siguientes pisos (azar = vuelve a lo normal)
 * /lagrieta corrupcion N      nivel de Grieta Corrupta (0 = normal)
 * /lagrieta estado            piso, corrupcion, objetivo y jugadores
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class GrietaCommand {
    private GrietaCommand() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        String[] objectives = Arrays.stream(FloorObjective.values()).map(o -> o.name().toLowerCase(Locale.ROOT)).toArray(String[]::new);
        dispatcher.register(Commands.literal("lagrieta").requires(s -> s.hasPermission(2))
                .then(Commands.literal("piso").then(Commands.argument("piso", IntegerArgumentType.integer(1, TowerLayout.FLOORS))
                        .executes(c -> floor(c, IntegerArgumentType.getInteger(c, "piso")))))
                .then(Commands.literal("objetivo").then(Commands.argument("tipo", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(concat(objectives, "azar"), b))
                        .executes(c -> objective(c, StringArgumentType.getString(c, "tipo")))))
                .then(Commands.literal("corrupcion").then(Commands.argument("nivel", IntegerArgumentType.integer(0, 20))
                        .executes(c -> corruption(c, IntegerArgumentType.getInteger(c, "nivel")))))
                .then(Commands.literal("estado").executes(GrietaCommand::status)));
    }

    private static String[] concat(String[] a, String b) {
        String[] r = Arrays.copyOf(a, a.length + 1);
        r[a.length] = b;
        return r;
    }

    private static int floor(CommandContext<CommandSourceStack> c, int floor) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        ServerLevel grieta = player.server.getLevel(ModWorldGen.LA_GRIETA);
        if (grieta == null) return 0;
        GrietaProgress team = GrietaProgress.get(player.server);
        TowerManager.adminStartAt(grieta, team, floor);
        for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
            if (p != player && !team.members.contains(p.getUUID())) continue;
            Vec3 pos = TowerLayout.arrival(floor);
            p.teleportTo(grieta, pos.x, pos.y, pos.z, p.getYRot(), p.getXRot());
        }
        c.getSource().sendSuccess(() -> Component.translatable("zombicity.command.floor", floor), true);
        return floor;
    }

    private static int objective(CommandContext<CommandSourceStack> c, String type) {
        if (type.equalsIgnoreCase("azar") || type.equalsIgnoreCase("random")) {
            FloorObjective.forced = null;
            c.getSource().sendSuccess(() -> Component.translatable("zombicity.command.objective_random"), true);
            return 1;
        }
        FloorObjective o;
        try {
            o = FloorObjective.valueOf(type.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            c.getSource().sendFailure(Component.translatable("zombicity.command.objective_unknown", type));
            return 0;
        }
        FloorObjective.forced = o;
        c.getSource().sendSuccess(() -> Component.translatable("zombicity.command.objective", Component.translatable(o.key())), true);
        return 1;
    }

    private static int corruption(CommandContext<CommandSourceStack> c, int level) {
        var server = c.getSource().getServer();
        GrietaProgress team = GrietaProgress.get(server);
        team.corruption = level;
        team.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) TowerManager.sync(p);
        c.getSource().sendSuccess(() -> Component.translatable("zombicity.command.corruption", level), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        GrietaProgress team = GrietaProgress.get(c.getSource().getServer());
        FloorObjective o = FloorObjective.values()[Math.floorMod(team.objective, FloorObjective.values().length)];
        c.getSource().sendSuccess(() -> Component.translatable("zombicity.command.status", team.floor, team.maxCleared, team.corruption,
                Component.translatable(o.key()), team.members.size(), team.waveSize), false);
        return team.floor;
    }
}
