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
        event.registerEntityRenderer(ModEntities.SEAL_KEEPER.get(), com.zombicity.client.SealKeeperRenderer::new);
        event.registerEntityRenderer(ModEntities.MINI_BOSS.get(), com.zombicity.client.MiniBossRenderer::new);
        event.registerEntityRenderer(ModEntities.THIEF_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "thief_zombie"));
        event.registerEntityRenderer(ModEntities.SHIELD_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "shield_zombie"));
        event.registerEntityRenderer(ModEntities.EXPLOSIVE_ZOMBIE.get(), com.zombicity.client.boss.ExplosiveZombieRenderer::new);
        event.registerEntityRenderer(ModEntities.PHARAOH_BOSS.get(), ctx -> {
            var r = new GrietaZombieRenderer<>(ctx, "pharaoh_boss", com.zombicity.entity.boss.PharaohBoss.SCALE);
            r.addLayer(new com.zombicity.client.boss.GlowLayer<>(r, "pharaoh_boss_glow"));
            return r;
        });
        event.registerEntityRenderer(ModEntities.ARCHNECRO_BOSS.get(), ctx -> {
            GrietaZombieRenderer<com.zombicity.entity.boss.ArchNecroBoss> r = new GrietaZombieRenderer<>(ctx, "archnecro_boss", com.zombicity.entity.boss.ArchNecroBoss.SCALE);
            r.addLayer(new com.zombicity.client.boss.GlowLayer<>(r, "archnecro_boss_glow"));
            r.addLayer(new com.zombicity.client.boss.ShieldLayer(r));
            return r;
        });
        event.registerEntityRenderer(ModEntities.COLOSSUS_BOSS.get(), ctx -> {
            var r = new GrietaZombieRenderer<>(ctx, "colossus_boss", com.zombicity.entity.boss.ColossusBoss.SCALE);
            r.addLayer(new com.zombicity.client.boss.GlowLayer<>(r, "colossus_boss_glow"));
            return r;
        });
        event.registerEntityRenderer(ModEntities.SHADE_BOSS.get(), ctx -> {
            var r = new GrietaZombieRenderer<>(ctx, "shade_boss", com.zombicity.entity.boss.ShadeBoss.SCALE);
            r.addLayer(new com.zombicity.client.boss.GlowLayer<>(r, "shade_boss_glow"));
            return r;
        });
        event.registerEntityRenderer(ModEntities.SHADE_GHOUL.get(), ctx -> {
            var r = new GrietaZombieRenderer<>(ctx, "shade_boss", 0.95F);
            r.addLayer(new com.zombicity.client.boss.GlowLayer<>(r, "shade_ghoul_glow"));
            return r;
        });
        event.registerEntityRenderer(ModEntities.SOUL_PYLON.get(), com.zombicity.client.boss.SoulPylonRenderer::new);
        event.registerEntityRenderer(ModEntities.CELESTIAL_BLOCK.get(), com.zombicity.client.boss.CelestialBlockRenderer::new);
        event.registerEntityRenderer(ModEntities.SHOCKWAVE.get(), com.zombicity.client.boss.ShockwaveRenderer::new);
        event.registerEntityRenderer(ModEntities.FALLEN_SOUL.get(), com.zombicity.client.boss.FallenSoulRenderer::new);
        event.registerEntityRenderer(ModEntities.SPECTRAL_WOLF.get(), SpectralWolfRenderer::new);
        event.registerEntityRenderer(ModEntities.MUMMY_ZOMBIE.get(), ctx -> new GrietaZombieRenderer<>(ctx, "mummy_zombie"));
        event.registerEntityRenderer(ModEntities.CURSE_BAT.get(), com.zombicity.client.fx.CurseBatRenderer::new);
        event.registerEntityRenderer(ModEntities.RUNE_CIRCLE.get(), com.zombicity.client.fx.RuneCircleRenderer::new);
        event.registerEntityRenderer(ModEntities.FLAME_WAVE.get(), com.zombicity.client.sword.FlameWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.LIFE_ORB.get(), com.zombicity.client.sword.LifeOrbRenderer::new);
        event.registerEntityRenderer(ModEntities.RUBY_CRYSTAL.get(), com.zombicity.client.sword.RubyCrystalRenderer::new);
        event.registerEntityRenderer(ModEntities.RUBY_BURST.get(), com.zombicity.client.sword.RubyBurstRenderer::new);
        event.registerEntityRenderer(ModEntities.ALLY_WITHER.get(), com.zombicity.client.sword.AllyWitherRenderer::new);
        event.registerEntityRenderer(ModEntities.ALLY_SKULL.get(), net.minecraft.client.renderer.entity.WitherSkullRenderer::new);
        event.registerEntityRenderer(ModEntities.SKILL_FX.get(), com.zombicity.client.skill.SkillFxRenderer::new);
        event.registerEntityRenderer(ModEntities.SHADOW_DAGGER.get(), com.zombicity.client.skill.ShadowDaggerRenderer::new);
        event.registerEntityRenderer(ModEntities.CRESCENT_SLASH.get(), com.zombicity.client.sword.CrescentSlashRenderer::new);
        event.registerEntityRenderer(ModEntities.SPECTRAL_BLADE.get(), com.zombicity.client.sword.SpectralBladeRenderer::new);
        event.registerEntityRenderer(ModEntities.SHADOW_SOLDIER.get(), ctx -> {
            GrietaZombieRenderer<com.zombicity.entity.ShadowSoldier> r = new GrietaZombieRenderer<>(ctx, "shadow_soldier") {
                @Override
                protected void scale(com.zombicity.entity.ShadowSoldier e, com.mojang.blaze3d.vertex.PoseStack pose, float pt) {
                    if (e.isKnight()) pose.scale(1.25F, 1.25F, 1.25F);
                }
            };
            r.addLayer(new com.zombicity.client.boss.GlowLayer<>(r, "shadow_soldier_glow"));
            return r;
        });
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
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new AccessibilityScreen(parent)));
        event.enqueueWork(() -> MenuScreens.register(ModMenus.SHOP.get(), ShopScreen::new));
    }
}
