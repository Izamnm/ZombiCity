package com.zombicity;

import com.zombicity.entity.ExplorerEntity;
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

    static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(SNOWY_ZOMBIE.get(), SnowyZombie.createAttributes().build());
        event.put(HAMMER_ZOMBIE.get(), HammerZombie.createAttributes().build());
        event.put(NECROMANCER_ZOMBIE.get(), NecromancerZombie.createAttributes().build());
        event.put(RUNNER_ZOMBIE.get(), RunnerZombie.createAttributes().build());
        event.put(BRUTE_ZOMBIE.get(), BruteZombie.createAttributes().build());
        event.put(EXPLORER.get(), ExplorerEntity.createAttributes().build());
    }

    private ModEntities() {}
}
