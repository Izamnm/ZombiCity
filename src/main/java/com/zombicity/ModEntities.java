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

    static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(SNOWY_ZOMBIE.get(), SnowyZombie.createAttributes().build());
        event.put(HAMMER_ZOMBIE.get(), HammerZombie.createAttributes().build());
        event.put(NECROMANCER_ZOMBIE.get(), NecromancerZombie.createAttributes().build());
        event.put(RUNNER_ZOMBIE.get(), RunnerZombie.createAttributes().build());
        event.put(BRUTE_ZOMBIE.get(), BruteZombie.createAttributes().build());
        event.put(EXPLORER.get(), ExplorerEntity.createAttributes().build());
        event.put(ALLY_WITHER.get(), AllyWither.createAllyAttributes().build());
        event.put(MUMMY_ZOMBIE.get(), MummyZombie.createAttributes().build());
        event.put(CURSE_BAT.get(), CurseBat.createCurseAttributes().build());
    }

    private ModEntities() {}
}
