package com.zombicity;

import com.zombicity.item.RedDiamondItem;
import com.zombicity.item.ZombieHammerItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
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

    /** Lo sueltan los zombis de La Grieta. Es la moneda de las tiendas. */
    public static final RegistryObject<Item> GRIETA_SHARD = ITEMS.register("grieta_shard",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** Martillo del zombi con martillo: pega como una espada de diamante. */
    public static final RegistryObject<Item> ZOMBIE_HAMMER = ITEMS.register("zombie_hammer",
            () -> new ZombieHammerItem(new Item.Properties().rarity(Rarity.RARE)));

    public static final RegistryObject<Item> SNOWY_ZOMBIE_SPAWN_EGG = ITEMS.register("snowy_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SNOWY_ZOMBIE, 0x9FD8E8, 0x4B3C8C, new Item.Properties()));
    public static final RegistryObject<Item> HAMMER_ZOMBIE_SPAWN_EGG = ITEMS.register("hammer_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.HAMMER_ZOMBIE, 0x4E7A2E, 0xE8C84A, new Item.Properties()));
    public static final RegistryObject<Item> NECROMANCER_ZOMBIE_SPAWN_EGG = ITEMS.register("necromancer_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.NECROMANCER_ZOMBIE, 0x1C1F2B, 0xD9A521, new Item.Properties()));
    public static final RegistryObject<Item> RUNNER_ZOMBIE_SPAWN_EGG = ITEMS.register("runner_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.RUNNER_ZOMBIE, 0x4E8A3A, 0x1A1A1A, new Item.Properties()));
    public static final RegistryObject<Item> BRUTE_ZOMBIE_SPAWN_EGG = ITEMS.register("brute_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.BRUTE_ZOMBIE, 0x141414, 0x6E1414, new Item.Properties()));
    public static final RegistryObject<Item> EXPLORER_SPAWN_EGG = ITEMS.register("explorer_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.EXPLORER, 0x6B4A2B, 0xB02020, new Item.Properties()));

    private ModItems() {}
}
