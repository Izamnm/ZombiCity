package com.zombicity;

import com.zombicity.entity.AllySkull;
import com.zombicity.entity.AllyWither;
import com.zombicity.entity.CurseBat;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.entity.MummyZombie;
import com.zombicity.entity.RuneCircle;
import com.zombicity.entity.FlameWave;
import com.zombicity.entity.LifeOrb;
import com.zombicity.entity.RubyBurst;
import com.zombicity.entity.RubyCrystal;
import com.zombicity.entity.BruteZombie;
import com.zombicity.entity.HammerZombie;
import com.zombicity.entity.RunnerZombie;
import com.zombicity.entity.NecromancerZombie;
import com.zombicity.entity.SnowyZombie;
import com.zombicity.magic.SpellBolt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ZombiCity.MODID);

    public static final RegistryObject<EntityType<com.zombicity.entity.SpectralWolf>> SPECTRAL_WOLF = ENTITIES.register("spectral_wolf",
            () -> EntityType.Builder.<com.zombicity.entity.SpectralWolf>of(com.zombicity.entity.SpectralWolf::new, MobCategory.CREATURE)
                    .sized(0.6F, 0.85F).clientTrackingRange(10).noSave().build("spectral_wolf"));
    public static final RegistryObject<EntityType<SnowyZombie>> SNOWY_ZOMBIE = ENTITIES.register("snowy_zombie",
            () -> EntityType.Builder.<SnowyZombie>of(SnowyZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("snowy_zombie"));

    public static final RegistryObject<EntityType<HammerZombie>> HAMMER_ZOMBIE = ENTITIES.register("hammer_zombie",
            () -> EntityType.Builder.<HammerZombie>of(HammerZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("hammer_zombie"));

    public static final RegistryObject<EntityType<NecromancerZombie>> NECROMANCER_ZOMBIE = ENTITIES.register("necromancer_zombie",
            () -> EntityType.Builder.<NecromancerZombie>of(NecromancerZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("necromancer_zombie"));

    public static final RegistryObject<EntityType<RunnerZombie>> RUNNER_ZOMBIE = ENTITIES.register("runner_zombie",
            () -> EntityType.Builder.<RunnerZombie>of(RunnerZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("runner_zombie"));

    public static final RegistryObject<EntityType<BruteZombie>> BRUTE_ZOMBIE = ENTITIES.register("brute_zombie",
            () -> EntityType.Builder.<BruteZombie>of(BruteZombie::new, MobCategory.MONSTER)
                    .sized(0.6F * BruteZombie.SCALE, 1.95F * BruteZombie.SCALE).clientTrackingRange(8).build("brute_zombie"));

    public static final RegistryObject<EntityType<SpellBolt>> SPELL_BOLT = ENTITIES.register("spell_bolt",
            () -> EntityType.Builder.<SpellBolt>of(SpellBolt::new, MobCategory.MISC)
                    .sized(0.3125F, 0.3125F).clientTrackingRange(4).updateInterval(10).build("spell_bolt"));

    public static final RegistryObject<EntityType<ExplorerEntity>> EXPLORER = ENTITIES.register("explorer",
            () -> EntityType.Builder.<ExplorerEntity>of(ExplorerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).build("explorer"));

    public static final RegistryObject<EntityType<com.zombicity.entity.SealKeeper>> SEAL_KEEPER = ENTITIES.register("seal_keeper",
            () -> EntityType.Builder.<com.zombicity.entity.SealKeeper>of(com.zombicity.entity.SealKeeper::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).build("seal_keeper"));

    public static final RegistryObject<EntityType<com.zombicity.entity.MiniBoss>> MINI_BOSS = ENTITIES.register("miniboss",
            () -> EntityType.Builder.<com.zombicity.entity.MiniBoss>of(com.zombicity.entity.MiniBoss::new, MobCategory.MONSTER)
                    .sized(0.6F * com.zombicity.entity.MiniBoss.SCALE, 1.95F * com.zombicity.entity.MiniBoss.SCALE).fireImmune()
                    .clientTrackingRange(10).build("miniboss"));

    public static final RegistryObject<EntityType<MummyZombie>> MUMMY_ZOMBIE = ENTITIES.register("mummy_zombie",
            () -> EntityType.Builder.<MummyZombie>of(MummyZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("mummy_zombie"));

    public static final RegistryObject<EntityType<CurseBat>> CURSE_BAT = ENTITIES.register("curse_bat",
            () -> EntityType.Builder.<CurseBat>of(CurseBat::new, MobCategory.MONSTER)
                    .sized(0.5F, 0.9F).noSave().clientTrackingRange(8).build("curse_bat"));

    public static final RegistryObject<EntityType<RuneCircle>> RUNE_CIRCLE = ENTITIES.register("rune_circle",
            () -> EntityType.Builder.<RuneCircle>of(RuneCircle::new, MobCategory.MISC)
                    .sized(0.5F, 0.1F).noSave().clientTrackingRange(6).updateInterval(40).build("rune_circle"));

    // ---- Poderes de las espadas ----
    public static final RegistryObject<EntityType<FlameWave>> FLAME_WAVE = ENTITIES.register("flame_wave",
            () -> EntityType.Builder.<FlameWave>of(FlameWave::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).fireImmune().noSave().clientTrackingRange(6).updateInterval(20).build("flame_wave"));

    public static final RegistryObject<EntityType<LifeOrb>> LIFE_ORB = ENTITIES.register("life_orb",
            () -> EntityType.Builder.<LifeOrb>of(LifeOrb::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).noSave().clientTrackingRange(6).updateInterval(20).build("life_orb"));

    public static final RegistryObject<EntityType<RubyCrystal>> RUBY_CRYSTAL = ENTITIES.register("ruby_crystal",
            () -> EntityType.Builder.<RubyCrystal>of(RubyCrystal::new, MobCategory.MISC)
                    .sized(0.8F, 2.0F).noSave().clientTrackingRange(6).updateInterval(20).build("ruby_crystal"));

    public static final RegistryObject<EntityType<RubyBurst>> RUBY_BURST = ENTITIES.register("ruby_burst",
            () -> EntityType.Builder.<RubyBurst>of(RubyBurst::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().clientTrackingRange(6).updateInterval(20).build("ruby_burst"));

    public static final RegistryObject<EntityType<AllyWither>> ALLY_WITHER = ENTITIES.register("ally_wither",
            () -> EntityType.Builder.<AllyWither>of(AllyWither::new, MobCategory.MISC)
                    .sized(0.45F, 1.75F).fireImmune().noSave().clientTrackingRange(10).build("ally_wither"));

    public static final RegistryObject<EntityType<AllySkull>> ALLY_SKULL = ENTITIES.register("ally_skull",
            () -> EntityType.Builder.<AllySkull>of(AllySkull::new, MobCategory.MISC)
                    .sized(0.3125F, 0.3125F).noSave().clientTrackingRange(4).updateInterval(10).build("ally_skull"));

    // ------------------------------------------------------------------ jefes
    public static final RegistryObject<EntityType<com.zombicity.entity.boss.PharaohBoss>> PHARAOH_BOSS = ENTITIES.register("pharaoh_boss",
            () -> EntityType.Builder.<com.zombicity.entity.boss.PharaohBoss>of(com.zombicity.entity.boss.PharaohBoss::new, MobCategory.MONSTER)
                    .sized(0.6F * 1.7F, 1.95F * 1.7F).clientTrackingRange(12).build("pharaoh_boss"));
    public static final RegistryObject<EntityType<com.zombicity.entity.boss.ArchNecroBoss>> ARCHNECRO_BOSS = ENTITIES.register("archnecro_boss",
            () -> EntityType.Builder.<com.zombicity.entity.boss.ArchNecroBoss>of(com.zombicity.entity.boss.ArchNecroBoss::new, MobCategory.MONSTER)
                    .sized(0.6F * 1.5F, 1.95F * 1.5F).fireImmune().clientTrackingRange(12).build("archnecro_boss"));
    public static final RegistryObject<EntityType<com.zombicity.entity.boss.ColossusBoss>> COLOSSUS_BOSS = ENTITIES.register("colossus_boss",
            () -> EntityType.Builder.<com.zombicity.entity.boss.ColossusBoss>of(com.zombicity.entity.boss.ColossusBoss::new, MobCategory.MONSTER)
                    .sized(0.6F * 2.4F, 1.95F * 2.4F).fireImmune().clientTrackingRange(12).build("colossus_boss"));
    public static final RegistryObject<EntityType<com.zombicity.entity.boss.ShadeBoss>> SHADE_BOSS = ENTITIES.register("shade_boss",
            () -> EntityType.Builder.<com.zombicity.entity.boss.ShadeBoss>of(com.zombicity.entity.boss.ShadeBoss::new, MobCategory.MONSTER)
                    .sized(0.6F * 1.8F, 1.95F * 1.8F).fireImmune().clientTrackingRange(14).build("shade_boss"));
    public static final RegistryObject<EntityType<com.zombicity.entity.boss.SoulPylon>> SOUL_PYLON = ENTITIES.register("soul_pylon",
            () -> EntityType.Builder.<com.zombicity.entity.boss.SoulPylon>of(com.zombicity.entity.boss.SoulPylon::new, MobCategory.MISC)
                    .sized(1.0F, 1.6F).fireImmune().noSave().clientTrackingRange(10).build("soul_pylon"));
    public static final RegistryObject<EntityType<com.zombicity.entity.boss.CelestialBlock>> CELESTIAL_BLOCK = ENTITIES.register("celestial_block",
            () -> EntityType.Builder.<com.zombicity.entity.boss.CelestialBlock>of(com.zombicity.entity.boss.CelestialBlock::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).fireImmune().noSave().clientTrackingRange(10).updateInterval(1).build("celestial_block"));
    public static final RegistryObject<EntityType<com.zombicity.entity.boss.Shockwave>> SHOCKWAVE = ENTITIES.register("shockwave",
            () -> EntityType.Builder.<com.zombicity.entity.boss.Shockwave>of(com.zombicity.entity.boss.Shockwave::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().clientTrackingRange(10).updateInterval(20).build("shockwave"));
    public static final RegistryObject<EntityType<com.zombicity.entity.ShadeGhoul>> SHADE_GHOUL = ENTITIES.register("shade_ghoul",
            () -> EntityType.Builder.<com.zombicity.entity.ShadeGhoul>of(com.zombicity.entity.ShadeGhoul::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).fireImmune().noSave().clientTrackingRange(8).build("shade_ghoul"));

    // ---- Runas legendarias (rama de habilidades) ----
    public static final RegistryObject<EntityType<com.zombicity.entity.SkillFx>> SKILL_FX = ENTITIES.register("skill_fx",
            () -> EntityType.Builder.<com.zombicity.entity.SkillFx>of(com.zombicity.entity.SkillFx::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().clientTrackingRange(10).updateInterval(20).build("skill_fx"));
    public static final RegistryObject<EntityType<com.zombicity.entity.ShadowDagger>> SHADOW_DAGGER = ENTITIES.register("shadow_dagger",
            () -> EntityType.Builder.<com.zombicity.entity.ShadowDagger>of(com.zombicity.entity.ShadowDagger::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).noSave().clientTrackingRange(8).updateInterval(1).build("shadow_dagger"));
    public static final RegistryObject<EntityType<com.zombicity.entity.ShadowSoldier>> SHADOW_SOLDIER = ENTITIES.register("shadow_soldier",
            () -> EntityType.Builder.<com.zombicity.entity.ShadowSoldier>of(com.zombicity.entity.ShadowSoldier::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).fireImmune().noSave().clientTrackingRange(8).build("shadow_soldier"));
    public static final RegistryObject<EntityType<com.zombicity.entity.CrescentSlash>> CRESCENT_SLASH = ENTITIES.register("crescent_slash",
            () -> EntityType.Builder.<com.zombicity.entity.CrescentSlash>of(com.zombicity.entity.CrescentSlash::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().clientTrackingRange(8).updateInterval(20).build("crescent_slash"));
    public static final RegistryObject<EntityType<com.zombicity.entity.SpectralBlade>> SPECTRAL_BLADE = ENTITIES.register("spectral_blade",
            () -> EntityType.Builder.<com.zombicity.entity.SpectralBlade>of(com.zombicity.entity.SpectralBlade::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).noSave().clientTrackingRange(8).updateInterval(1).build("spectral_blade"));

    public static final RegistryObject<EntityType<com.zombicity.entity.ThiefZombie>> THIEF_ZOMBIE = ENTITIES.register("thief_zombie",
            () -> EntityType.Builder.<com.zombicity.entity.ThiefZombie>of(com.zombicity.entity.ThiefZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("thief_zombie"));
    public static final RegistryObject<EntityType<com.zombicity.entity.ExplosiveZombie>> EXPLOSIVE_ZOMBIE = ENTITIES.register("explosive_zombie",
            () -> EntityType.Builder.<com.zombicity.entity.ExplosiveZombie>of(com.zombicity.entity.ExplosiveZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("explosive_zombie"));
    public static final RegistryObject<EntityType<com.zombicity.entity.ShieldZombie>> SHIELD_ZOMBIE = ENTITIES.register("shield_zombie",
            () -> EntityType.Builder.<com.zombicity.entity.ShieldZombie>of(com.zombicity.entity.ShieldZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("shield_zombie"));
    public static final RegistryObject<EntityType<com.zombicity.entity.FallenSoul>> FALLEN_SOUL = ENTITIES.register("fallen_soul",
            () -> EntityType.Builder.<com.zombicity.entity.FallenSoul>of(com.zombicity.entity.FallenSoul::new, MobCategory.MISC)
                    .sized(0.8F, 1.2F).fireImmune().clientTrackingRange(8).build("fallen_soul"));

    static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(SPECTRAL_WOLF.get(), com.zombicity.entity.SpectralWolf.createAttributes().build());
        event.put(THIEF_ZOMBIE.get(), com.zombicity.entity.ThiefZombie.createAttributes().build());
        event.put(EXPLOSIVE_ZOMBIE.get(), com.zombicity.entity.ExplosiveZombie.createAttributes().build());
        event.put(SHIELD_ZOMBIE.get(), com.zombicity.entity.ShieldZombie.createAttributes().build());
        event.put(PHARAOH_BOSS.get(), com.zombicity.entity.boss.PharaohBoss.createAttributes().build());
        event.put(ARCHNECRO_BOSS.get(), com.zombicity.entity.boss.ArchNecroBoss.createAttributes().build());
        event.put(COLOSSUS_BOSS.get(), com.zombicity.entity.boss.ColossusBoss.createAttributes().build());
        event.put(SHADE_BOSS.get(), com.zombicity.entity.boss.ShadeBoss.createAttributes().build());
        event.put(SOUL_PYLON.get(), com.zombicity.entity.boss.SoulPylon.createAttributes().build());
        event.put(SHADE_GHOUL.get(), com.zombicity.entity.ShadeGhoul.createAttributes().build());
        event.put(SHADOW_SOLDIER.get(), com.zombicity.entity.ShadowSoldier.createAttributes().build());
        event.put(SNOWY_ZOMBIE.get(), SnowyZombie.createAttributes().build());
        event.put(HAMMER_ZOMBIE.get(), HammerZombie.createAttributes().build());
        event.put(NECROMANCER_ZOMBIE.get(), NecromancerZombie.createAttributes().build());
        event.put(RUNNER_ZOMBIE.get(), RunnerZombie.createAttributes().build());
        event.put(BRUTE_ZOMBIE.get(), BruteZombie.createAttributes().build());
        event.put(EXPLORER.get(), ExplorerEntity.createAttributes().build());
        event.put(SEAL_KEEPER.get(), com.zombicity.entity.SealKeeper.createAttributes().build());
        event.put(MINI_BOSS.get(), com.zombicity.entity.MiniBoss.createAttributes().build());
        event.put(ALLY_WITHER.get(), AllyWither.createAllyAttributes().build());
        event.put(MUMMY_ZOMBIE.get(), MummyZombie.createAttributes().build());
        event.put(CURSE_BAT.get(), CurseBat.createCurseAttributes().build());
    }

    private ModEntities() {}
}
