package com.zombicity.client;

import com.zombicity.ModEntities;
import com.zombicity.ModMenus;
import com.zombicity.ZombiCity;
import com.zombicity.entity.BruteZombie;
import com.zombicity.world.ModWorldGen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = ZombiCity.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ModWorldGen.GRIETA_ID, new GrietaSkyEffects());
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SNOWY_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "snowy_zombie"));
        event.registerEntityRenderer(ModEntities.HAMMER_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "hammer_zombie"));
        event.registerEntityRenderer(ModEntities.NECROMANCER_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "necromancer_zombie"));
        event.registerEntityRenderer(ModEntities.RUNNER_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "runner_zombie"));
        event.registerEntityRenderer(ModEntities.BRUTE_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "brute_zombie", BruteZombie.SCALE));
        event.registerEntityRenderer(ModEntities.SPELL_BOLT.get(), SpellBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.EXPLORER.get(), ExplorerRenderer::new);
        event.registerEntityRenderer(ModEntities.MUMMY_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "mummy_zombie"));
        event.registerEntityRenderer(ModEntities.CURSE_BAT.get(), com.zombicity.client.fx.CurseBatRenderer::new);
        event.registerEntityRenderer(ModEntities.RUNE_CIRCLE.get(), com.zombicity.client.fx.RuneCircleRenderer::new);
        event.registerEntityRenderer(ModEntities.FLAME_WAVE.get(), com.zombicity.client.sword.FlameWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.LIFE_ORB.get(), com.zombicity.client.sword.LifeOrbRenderer::new);
        event.registerEntityRenderer(ModEntities.RUBY_CRYSTAL.get(), com.zombicity.client.sword.RubyCrystalRenderer::new);
        event.registerEntityRenderer(ModEntities.RUBY_BURST.get(), com.zombicity.client.sword.RubyBurstRenderer::new);
        event.registerEntityRenderer(ModEntities.ALLY_WITHER.get(), com.zombicity.client.sword.AllyWitherRenderer::new);
        event.registerEntityRenderer(ModEntities.ALLY_SKULL.get(), net.minecraft.client.renderer.entity.WitherSkullRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SpellBoltRenderer.FIRE_LAYER, SpellBoltRenderer::createFireLayer);
        event.registerLayerDefinition(SpellBoltRenderer.ICE_LAYER, SpellBoltRenderer::createIceLayer);
        event.registerLayerDefinition(com.zombicity.client.sword.RubyCrystalRenderer.LAYER, com.zombicity.client.sword.RubyCrystalRenderer::createLayer);
        event.registerLayerDefinition(com.zombicity.client.sword.RubyBurstRenderer.SHARD_LAYER, com.zombicity.client.sword.RubyBurstRenderer::createLayer);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(ModMenus.SHOP.get(), ShopScreen::new));
    }
}
