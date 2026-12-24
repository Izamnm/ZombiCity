package com.zombicity.entity;

import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Invocado que pelea del lado de los jugadores (necrofago de la Sombra, soldados de sombra): no suelta nada ni es enemigo. */
public interface Ally {
    @Nullable
    Player getOwner();
}
