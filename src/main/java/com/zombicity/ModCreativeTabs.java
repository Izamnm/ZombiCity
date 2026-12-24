package com.zombicity;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ZombiCity.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.zombicity"))
            .icon(() -> new ItemStack(ModItems.RED_DIAMOND.get()))
            .displayItems((params, output) -> {
                output.accept(ModItems.ZOMBIE_HEART.get());
                output.accept(ModItems.RED_DIAMOND.get());
                output.accept(ModItems.ANCIENT_TOME.get());
                output.accept(ModItems.ZOMBIE_BRAIN.get());
                output.accept(ModItems.LORE_BOOK.get());
                output.accept(ModItems.GRIETA_SHARD.get());
                output.accept(ModItems.ZOMBIE_HAMMER.get());
                output.accept(ModItems.POTION_HEAL_SMALL.get());
                output.accept(ModItems.POTION_HEAL.get());
                output.accept(ModItems.POTION_HEAL_BIG.get());
                output.accept(ModItems.POTION_STRENGTH.get());
                output.accept(ModItems.POTION_FURY.get());
                output.accept(ModItems.POTION_AGILITY.get());
                output.accept(ModItems.POTION_AGILITY_BIG.get());
                output.accept(ModItems.POTION_LUCK.get());
                output.accept(ModItems.POTION_LUCK_BIG.get());
                output.accept(ModItems.POTION_MYSTERY.get());
                output.accept(ModItems.POTION_INVULNERABLE.get());
                output.accept(ModItems.RUSTY_FANG.get());
                output.accept(ModItems.VAMPIRE_SWORD.get());
                output.accept(ModItems.BLAZE_OBSIDIAN_SWORD.get());
                output.accept(ModItems.RUBY_SWORD.get());
                output.accept(ModItems.WITHER_SWORD.get());
                output.accept(ModItems.CRIMSON_KATANA.get());
                output.accept(ModItems.VOID_EDGE.get());
                output.accept(ModItems.SOVEREIGN_BLADE.get());
                for (var rune : java.util.List.of(ModItems.RUNE_HEAL, ModItems.RUNE_REGEN, ModItems.RUNE_ABSORPTION,
                        ModItems.RUNE_SPEED, ModItems.RUNE_FIRE_1, ModItems.RUNE_FIRE_2, ModItems.RUNE_FIRE_3,
                        ModItems.RUNE_ICE_1, ModItems.RUNE_ICE_2, ModItems.RUNE_ICE_3, ModItems.RUNE_WOLVES, ModItems.RUNE_FATE,
                        ModItems.RUNE_LIGHTNING, ModItems.RUNE_EARTH, ModItems.RUNE_VORTEX, ModItems.RUNE_BARRIER, ModItems.RUNE_METEOR)) {
                    output.accept(rune.get());
                }
                output.accept(ModItems.SNOWY_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.HAMMER_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.NECROMANCER_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.MUMMY_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.THIEF_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.EXPLOSIVE_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.SHIELD_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.SHADOW_SWORD.get());
                output.accept(ModItems.BOSS_ESSENCE.get());
                output.accept(ModItems.RIFT_CROWN.get());
                output.accept(ModItems.RUNNER_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.BRUTE_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.EXPLORER_SPAWN_EGG.get());
            })
            .build());

    private ModCreativeTabs() {}
}
