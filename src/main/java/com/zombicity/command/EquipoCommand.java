package com.zombicity.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.zombicity.ZombiCity;
import com.zombicity.tower.GrietaTeams;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * /equipo invitar JUGADOR | aceptar [JUGADOR] | rechazar [JUGADOR] | salir | expulsar JUGADOR
 * Lo mismo que la pantalla de equipo, para cualquiera (los botones del chat al invitar usan estos comandos).
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class EquipoCommand {
    private EquipoCommand() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("equipo")
                .then(Commands.literal("invitar").then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return GrietaTeams.get(p.server).invite(p, EntityArgument.getPlayer(c, "jugador")) ? 1 : 0;
                })))
                .then(Commands.literal("aceptar")
                        .executes(c -> accept(c.getSource().getPlayerOrException(), null))
                        .then(Commands.argument("jugador", StringArgumentType.word())
                                .executes(c -> accept(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "jugador")))))
                .then(Commands.literal("rechazar")
                        .executes(c -> decline(c.getSource().getPlayerOrException(), null))
                        .then(Commands.argument("jugador", StringArgumentType.word())
                                .executes(c -> decline(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "jugador")))))
                .then(Commands.literal("salir").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return GrietaTeams.get(p.server).leave(p) ? 1 : 0;
                }))
                .then(Commands.literal("expulsar").then(Commands.argument("jugador", StringArgumentType.word())
                        .suggests((c, b) -> {
                            ServerPlayer p = c.getSource().getPlayer();
                            if (p == null) return b.buildFuture();
                            GrietaTeams teams = GrietaTeams.get(p.server);
                            return SharedSuggestionProvider.suggest(teams.roster(teams.slotOf(p)).stream().filter(id -> !id.equals(p.getUUID())).map(teams::nameOf), b);
                        })
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            GrietaTeams teams = GrietaTeams.get(p.server);
                            String name = StringArgumentType.getString(c, "jugador");
                            UUID target = teams.roster(teams.slotOf(p)).stream().filter(id -> teams.nameOf(id).equalsIgnoreCase(name)).findFirst().orElse(null);
                            return teams.kick(p, target) ? 1 : 0;
                        }))));
    }

    private static int accept(ServerPlayer p, String from) {
        return GrietaTeams.get(p.server).accept(p, from) ? 1 : 0;
    }

    private static int decline(ServerPlayer p, String from) {
        return GrietaTeams.get(p.server).decline(p, from) ? 1 : 0;
    }
}
