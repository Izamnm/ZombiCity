package com.zombicity;

import com.zombicity.item.AncientTomeItem;
import com.zombicity.item.RedDiamondItem;
import com.zombicity.item.ZombieHammerItem;
import com.zombicity.magic.RuneItem;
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

    /** Codice de la Grieta: libro + corazon de zombi. Explica con dibujos como abrir el portal. */
    public static final RegistryObject<Item> ANCIENT_TOME = ITEMS.register("ancient_tome",
            () -> new AncientTomeItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** Martillo del zombi con martillo: pega como una espada de diamante. */
    public static final RegistryObject<Item> ZOMBIE_HAMMER = ITEMS.register("zombie_hammer",
            () -> new ZombieHammerItem(new Item.Properties().rarity(Rarity.RARE)));

    // ---- Runas (un solo uso) ----
    public static final RegistryObject<Item> RUNE_HEAL = rune("rune_heal", RuneItem.Kind.HEAL, Rarity.UNCOMMON);
    public static final RegistryObject<Item> RUNE_REGEN = rune("rune_regen", RuneItem.Kind.REGEN, Rarity.UNCOMMON);
    public static final RegistryObject<Item> RUNE_ABSORPTION = rune("rune_absorption", RuneItem.Kind.ABSORPTION, Rarity.UNCOMMON);
    public static final RegistryObject<Item> RUNE_SPEED = rune("rune_speed", RuneItem.Kind.SPEED, Rarity.UNCOMMON);
    public static final RegistryObject<Item> RUNE_FIRE_1 = rune("rune_fire_1", RuneItem.Kind.FIRE_1, Rarity.UNCOMMON);
    public static final RegistryObject<Item> RUNE_FIRE_2 = rune("rune_fire_2", RuneItem.Kind.FIRE_2, Rarity.RARE);
    public static final RegistryObject<Item> RUNE_FIRE_3 = rune("rune_fire_3", RuneItem.Kind.FIRE_3, Rarity.EPIC);
    public static final RegistryObject<Item> RUNE_ICE_1 = rune("rune_ice_1", RuneItem.Kind.ICE_1, Rarity.UNCOMMON);
    public static final RegistryObject<Item> RUNE_ICE_2 = rune("rune_ice_2", RuneItem.Kind.ICE_2, Rarity.RARE);
    public static final RegistryObject<Item> RUNE_ICE_3 = rune("rune_ice_3", RuneItem.Kind.ICE_3, Rarity.EPIC);
    public static final RegistryObject<Item> RUNE_FATE = rune("rune_fate", RuneItem.Kind.FATE, Rarity.EPIC);
    /** Solo para dibujar el proyectil de hielo (no se consigue). */
    public static final RegistryObject<Item> FROST_CHARGE = ITEMS.register("frost_charge", () -> new Item(new Item.Properties()));

    private static RegistryObject<Item> rune(String name, RuneItem.Kind kind, Rarity rarity) {
        return ITEMS.register(name, () -> new RuneItem(kind, new Item.Properties().stacksTo(16).rarity(rarity)));
    }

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
