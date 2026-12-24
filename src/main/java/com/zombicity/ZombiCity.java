package com.zombicity;

import com.mojang.logging.LogUtils;
import com.zombicity.loot.ModLootModifiers;
import com.zombicity.world.ModWorldGen;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(ZombiCity.MODID)
public class ZombiCity {
    public static final String MODID = "zombicity";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ZombiCity() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        com.zombicity.effect.ModEffects.EFFECTS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModMenus.MENUS.register(modBus);
        modBus.addListener(ModEntities::registerAttributes);
        com.zombicity.network.ModNetwork.register();
        ModCreativeTabs.TABS.register(modBus);
        ModLootModifiers.LOOT_MODIFIERS.register(modBus);
        ModWorldGen.CHUNK_GENERATORS.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ModConfigs.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ModConfigs.BALANCE_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ModConfigs.CLIENT_SPEC);
    }
}
