package com.zombicity;

import com.zombicity.item.RedDiamondItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ZombiCity.MODID);

    /** Lo sueltan los zombis con un 1% de probabilidad. */
    public static final RegistryObject<Item> ZOMBIE_HEART = ITEMS.register("zombie_heart",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** 8 diamantes + 1 corazon de zombi. Se lanza a la lava del portal para abrir La Grieta. */
    public static final RegistryObject<Item> RED_DIAMOND = ITEMS.register("red_diamond",
            () -> new RedDiamondItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    private ModItems() {}
}
