package com.zombicity.item;

import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;

/** Martillo: +6 de dano (como la espada de diamante) pero mas lento. */
public class ZombieHammerItem extends SwordItem {
    public ZombieHammerItem(Properties props) {
        super(Tiers.DIAMOND, 3, -3.0F, props);
    }
}
