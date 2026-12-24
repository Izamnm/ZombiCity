package com.zombicity;

import com.zombicity.item.AncientTomeItem;
import com.zombicity.item.RedDiamondItem;
import com.zombicity.item.ZombieHammerItem;
import com.zombicity.item.sword.FlameSwordItem;
import com.zombicity.item.sword.RiftSwordItem;
import com.zombicity.item.sword.RubySwordItem;
import com.zombicity.item.sword.VampireSwordItem;
import com.zombicity.item.sword.WitherSwordItem;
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

    /** Cerebro de zombi: mismas probabilidades que el corazon. Con un libro se hace la Cronica de la Grieta. */
    public static final RegistryObject<Item> ZOMBIE_BRAIN = ITEMS.register("zombie_brain",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** Cronica de la Grieta: el lore del mod (libro + cerebro de zombi). */
    public static final RegistryObject<Item> LORE_BOOK = ITEMS.register("lore_book",
            () -> new com.zombicity.item.LoreBookItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /** 8 diamantes + 1 corazon de zombi. Se lanza a la lava del portal para abrir La Grieta. */
    public static final RegistryObject<Item> RED_DIAMOND = ITEMS.register("red_diamond",
            () -> new RedDiamondItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    /** Lo sueltan los zombis de La Grieta. Es la moneda de las tiendas. */
    public static final RegistryObject<Item> GRIETA_SHARD = ITEMS.register("grieta_shard",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** Codice de la Grieta: libro + corazon de zombi. Explica con dibujos como abrir el portal. */
    public static final RegistryObject<Item> ANCIENT_TOME = ITEMS.register("ancient_tome",
            () -> new AncientTomeItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** La sueltan los jefes de la torre. Se usa en la forja para subir una espada a nivel III. */
    public static final RegistryObject<Item> BOSS_ESSENCE = ITEMS.register("boss_essence",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()) {
                @Override
                public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                    return true;
                }
            });

    /** Solo la suelta el jefe final: invoca necrofagos de la sombra. */
    public static final RegistryObject<Item> SHADOW_SWORD = ITEMS.register("shadow_sword",
            () -> new com.zombicity.item.sword.ShadowSwordItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    /** Trofeo del jefe final. */
    public static final RegistryObject<Item> RIFT_CROWN = ITEMS.register("rift_crown",
            () -> new com.zombicity.item.RiftCrownItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant().stacksTo(1)));

    /** Martillo del zombi con martillo: pega como una espada de diamante. */
    public static final RegistryObject<Item> ZOMBIE_HAMMER = ITEMS.register("zombie_hammer",
            () -> new ZombieHammerItem(new Item.Properties().rarity(Rarity.RARE)));

    // ---- Espadas de La Grieta (solo en las tiendas, ver SwordRoll) ----
    /** Colmillo Oxidado: la primera. Solo pega mas fuerte. */
    public static final RegistryObject<Item> RUSTY_FANG = ITEMS.register("rusty_fang",
            () -> new RiftSwordItem(2500, 7, 1.6F, 2, new Item.Properties().rarity(Rarity.UNCOMMON)));
    /** Filo de Obsidiana Ignea: onda de llamas con click derecho. */
    public static final RegistryObject<Item> BLAZE_OBSIDIAN_SWORD = ITEMS.register("blaze_obsidian_sword",
            () -> new FlameSwordItem(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    /** Espada Vampirica: roba vida y te cura (con enfriamiento). */
    public static final RegistryObject<Item> VAMPIRE_SWORD = ITEMS.register("vampire_sword",
            () -> new VampireSwordItem(new Item.Properties().rarity(Rarity.RARE)));
    /** Espada de Rubi: combo de 3 golpes = cristal de rubi; golpe al cristal = explosion. */
    public static final RegistryObject<Item> RUBY_SWORD = ITEMS.register("ruby_sword",
            () -> new RubySwordItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    /** Espada del Wither: invoca 2 withers aliados. */
    public static final RegistryObject<Item> WITHER_SWORD = ITEMS.register("wither_sword",
            () -> new WitherSwordItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<Item> CRIMSON_KATANA = ITEMS.register("crimson_katana",
            () -> new com.zombicity.item.sword.CrimsonKatanaItem(new Item.Properties().rarity(Rarity.RARE).fireResistant()));

    public static final RegistryObject<Item> VOID_EDGE = ITEMS.register("void_edge",
            () -> new com.zombicity.item.sword.VoidEdgeItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<Item> SOVEREIGN_BLADE = ITEMS.register("sovereign_blade",
            () -> new com.zombicity.item.sword.SovereignBladeItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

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
    public static final RegistryObject<Item> RUNE_WOLVES = rune("rune_wolves", RuneItem.Kind.WOLVES, Rarity.RARE);
    public static final RegistryObject<Item> RUNE_LIGHTNING = rune("rune_lightning", RuneItem.Kind.LIGHTNING, Rarity.RARE);
    public static final RegistryObject<Item> RUNE_EARTH = rune("rune_earth", RuneItem.Kind.EARTH, Rarity.RARE);
    public static final RegistryObject<Item> RUNE_VORTEX = rune("rune_vortex", RuneItem.Kind.VORTEX, Rarity.EPIC);
    public static final RegistryObject<Item> RUNE_BARRIER = rune("rune_barrier", RuneItem.Kind.BARRIER, Rarity.RARE);
    public static final RegistryObject<Item> RUNE_METEOR = rune("rune_meteor", RuneItem.Kind.METEOR, Rarity.EPIC);
    /** Solo para dibujar el proyectil de hielo (no se consigue). */
    // Pociones de La Grieta (click derecho, al instante)
    public static final RegistryObject<Item> POTION_HEAL_SMALL = ITEMS.register("potion_heal_small",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.HEAL_SMALL, new Item.Properties()));
    public static final RegistryObject<Item> POTION_HEAL = ITEMS.register("potion_heal",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.HEAL, new Item.Properties()));
    public static final RegistryObject<Item> POTION_HEAL_BIG = ITEMS.register("potion_heal_big",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.HEAL_BIG, new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final RegistryObject<Item> POTION_STRENGTH = ITEMS.register("potion_strength",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.STRENGTH, new Item.Properties()));
    public static final RegistryObject<Item> POTION_FURY = ITEMS.register("potion_fury",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.FURY, new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final RegistryObject<Item> POTION_AGILITY = ITEMS.register("potion_agility",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.AGILITY, new Item.Properties()));
    public static final RegistryObject<Item> POTION_AGILITY_BIG = ITEMS.register("potion_agility_big",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.AGILITY_BIG, new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final RegistryObject<Item> POTION_LUCK = ITEMS.register("potion_luck",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.LUCK, new Item.Properties()));
    public static final RegistryObject<Item> POTION_LUCK_BIG = ITEMS.register("potion_luck_big",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.LUCK_BIG, new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final RegistryObject<Item> POTION_MYSTERY = ITEMS.register("potion_mystery",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.MYSTERY, new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final RegistryObject<Item> POTION_INVULNERABLE = ITEMS.register("potion_invulnerable",
            () -> new com.zombicity.item.potion.GrietaPotionItem(com.zombicity.item.potion.GrietaPotionItem.Kind.INVULNERABLE, new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE)));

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
    public static final RegistryObject<Item> MUMMY_ZOMBIE_SPAWN_EGG = ITEMS.register("mummy_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.MUMMY_ZOMBIE, 0xC9A66B, 0x3A2A1A, new Item.Properties()));

    public static final RegistryObject<Item> THIEF_ZOMBIE_SPAWN_EGG = ITEMS.register("thief_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.THIEF_ZOMBIE, 0x2B2B2B, 0x6A4FC9, new Item.Properties()));

    public static final RegistryObject<Item> EXPLOSIVE_ZOMBIE_SPAWN_EGG = ITEMS.register("explosive_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.EXPLOSIVE_ZOMBIE, 0x4F6B2E, 0xC9D96A, new Item.Properties()));

    public static final RegistryObject<Item> SHIELD_ZOMBIE_SPAWN_EGG = ITEMS.register("shield_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SHIELD_ZOMBIE, 0x5A5A5A, 0xB0B0B0, new Item.Properties()));
    public static final RegistryObject<Item> EXPLORER_SPAWN_EGG = ITEMS.register("explorer_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.EXPLORER, 0x6B4A2B, 0xB02020, new Item.Properties()));

    private ModItems() {}
}
