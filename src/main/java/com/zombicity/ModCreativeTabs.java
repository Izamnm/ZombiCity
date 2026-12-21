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
                output.accept(ModItems.GRIETA_SHARD.get());
                output.accept(ModItems.ZOMBIE_HAMMER.get());
                for (var scroll : java.util.List.of(ModItems.SCROLL_HEAL, ModItems.SCROLL_REGEN, ModItems.SCROLL_ABSORPTION,
                        ModItems.SCROLL_SPEED, ModItems.SCROLL_FIRE_1, ModItems.SCROLL_FIRE_2, ModItems.SCROLL_FIRE_3,
                        ModItems.SCROLL_ICE_1, ModItems.SCROLL_ICE_2, ModItems.SCROLL_ICE_3, ModItems.SCROLL_FATE)) {
                    output.accept(scroll.get());
                }
                output.accept(ModItems.SNOWY_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.HAMMER_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.NECROMANCER_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.RUNNER_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.BRUTE_ZOMBIE_SPAWN_EGG.get());
                output.accept(ModItems.EXPLORER_SPAWN_EGG.get());
            })
            .build());

    private ModCreativeTabs() {}
}
