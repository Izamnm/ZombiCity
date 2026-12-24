package com.zombicity.event;

import com.zombicity.ZombiCity;
import com.zombicity.block.GrietaSnowBlock;
import com.zombicity.entity.NecromancerZombie;
import com.zombicity.entity.SummonRise;
import com.zombicity.tower.ShardDrops;
import com.zombicity.tower.TowerManager;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** La subida por la torre, los botines de La Grieta y los rayos del cielo. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TowerEvents {
    private TowerEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        GrietaSnowBlock.updateSlow(player);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getTo() == ModWorldGen.LA_GRIETA || event.getFrom() == ModWorldGen.LA_GRIETA) com.zombicity.world.Arrivals.forgetGround(player);
        if (event.getTo() == ModWorldGen.LA_GRIETA) TowerManager.join(player);
        else if (event.getFrom() == ModWorldGen.LA_GRIETA) TowerManager.leave(player);
        // (al entrar por primera vez, la pantalla de equipo ya puede contar todo)
        com.zombicity.tower.GrietaTeams.get(player.server).syncAll();
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ModWorldGen.isGrieta(player.level())) {
            deathPenalty(player);
            TowerManager.leave(player);
        }
        if (event.getEntity() instanceof ServerPlayer && event.getSource().getEntity() instanceof com.zombicity.entity.boss.GrietaBoss boss) {
            boss.laugh(true);
        }
        if (event.getEntity() instanceof NecromancerZombie necro && !necro.level().isClientSide) necro.dispelSummons();
        if (event.getEntity() instanceof com.zombicity.entity.MummyZombie mummy && !mummy.level().isClientSide) mummy.dispelBats();
        if (!event.getEntity().level().isClientSide) TowerManager.leaveEmpoweredTeam(event.getEntity());
        // Grieta Corrupta: los zombis de la subida explotan al morir
        if (event.getEntity().level() instanceof ServerLevel sl && ModWorldGen.isGrieta(sl) && TowerManager.isWaveEntity(event.getEntity())
                && !(event.getEntity() instanceof com.zombicity.entity.boss.GrietaBoss)) {
            com.zombicity.tower.CorruptionRules.onWaveDeath(sl, event.getEntity(), event.getEntity().getPersistentData().getInt(TowerManager.TAG_FLOOR));
        }
    }

    /**
     * Morir en La Grieta cuesta la mitad de tus Pedazos de Grieta (el resto del inventario se queda).
     * Si tu equipo sigue adentro, queda tu alma 3 min: si la tocas tu recuperas los pedazos; si la toca un companero, vuelves con ellos.
     */
    public static void deathPenalty(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        int lose = com.zombicity.tower.ShardWallet.get(player) / 2;
        if (lose > 0) {
            com.zombicity.tower.ShardWallet.take(player, lose);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("zombicity.death.penalty", lose)
                    .withStyle(net.minecraft.ChatFormatting.DARK_RED), false);
        }
        boolean teamAlive = false;
        for (ServerPlayer p : TowerManager.activePlayers(player.serverLevel(), com.zombicity.tower.GrietaProgress.of(player))) {
            if (p != player) teamAlive = true;
        }
        if (teamAlive) {
            com.zombicity.entity.FallenSoul.spawn(player, lose);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("zombicity.death.soul", lose)
                    .withStyle(net.minecraft.ChatFormatting.AQUA), false);
        }
    }

    /** Si un companero toco tu alma mientras estabas en la pantalla de muerte, vuelves a la torre al reaparecer. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if (!data.contains(com.zombicity.entity.FallenSoul.TAG_REVIVE)) return;
        int shards = data.getInt(com.zombicity.entity.FallenSoul.TAG_REVIVE) - 1;
        data.remove(com.zombicity.entity.FallenSoul.TAG_REVIVE);
        player.server.execute(() -> com.zombicity.entity.FallenSoul.bringBack(player, shards));
    }

    /** Restos de una subida que ya termino (guardados en una parte de la torre que no estaba cargada al limpiar). */
    @SubscribeEvent
    public static void onJoinLevel(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level && ModWorldGen.isGrieta(level)
                && TowerManager.isLeftover(event.getEntity())) event.setCanceled(true);
    }

    /** En el cruce de lava la lava no te quema viva: te escupe (ver LavaField). Tampoco sirve la resistencia al fuego para nadar. */
    @SubscribeEvent
    public static void onAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.LAVA)
                && com.zombicity.tower.LavaField.covers(player)) event.setCanceled(true);
    }

    /** Los invocados del nigromante salen del piso poco a poco; los congelados no se mueven. */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof Mob mob && mob.level() instanceof ServerLevel level) {
            if (SummonRise.isRising(mob)) SummonRise.tick(level, mob);
            com.zombicity.magic.Freeze.tick(level, mob);
        }
    }

    /**
     * Los zombis de la subida no se transforman (ahogado, aldeano curado...): el nuevo seria otra criatura con otro id
     * y el piso lo daria por muerto (se abria la escalera con un monstruo suelto) o se quedaba sin poder despejar.
     */
    @SubscribeEvent
    public static void onConvert(net.minecraftforge.event.entity.living.LivingConversionEvent.Pre event) {
        if (TowerManager.isWaveEntity(event.getEntity()) || event.getEntity() instanceof com.zombicity.entity.boss.GrietaBoss) {
            event.setCanceled(true);
        }
    }

    /** Los invocados no sueltan nada (ni experiencia): son magia, no zombis de verdad. */
    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent event) {
        if (SummonRise.isSummon(event.getEntity())) event.setDroppedExperience(0);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TowerManager.onLogin(player);
    }

    @SubscribeEvent
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        TowerManager.onServerStopped();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TowerManager.onLogout(player);
        com.zombicity.fx.Particles.forget(event.getEntity().getUUID());
    }

    /** Los zombis potenciados si aceptan Regeneracion (normalmente los no-muertos la rechazan). */
    @SubscribeEvent
    public static void onEffectApplicable(net.minecraftforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (event.getEntity().getPersistentData().getBoolean(TowerManager.TAG_EMPOWERED)
                && event.getEffectInstance().getEffect() == net.minecraft.world.effect.MobEffects.REGENERATION) {
            event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
        }
    }

    /** Los invocados no sueltan nada. En La Grieta los zombis solo sueltan Pedazos de Grieta: siempre, y parpadean hasta borrarse. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (SummonRise.isSummon(entity)) {
            event.getDrops().clear();
            return;
        }
        if (entity instanceof com.zombicity.entity.Ally) {
            event.getDrops().clear();
            return;
        }
        if (entity instanceof com.zombicity.entity.boss.GrietaBoss boss) {
            event.getDrops().clear();
            com.zombicity.tower.GrietaProgress team = com.zombicity.tower.GrietaProgress.at(boss);
            int corruption = team.corruption;
            // En equipo, cada jugador en pie recibe un botin completo (la esencia, los diamantes, la espada de la Sombra...)
            java.util.List<ServerPlayer> winners = ModWorldGen.isGrieta(boss.level()) && com.zombicity.ModConfigs.b(com.zombicity.ModConfigs.SHARED_LOOT)
                    ? TowerManager.activePlayers((ServerLevel) boss.level(), team) : java.util.List.of();
            if (winners.size() > 1) {
                for (ServerPlayer p : winners) {
                    for (net.minecraft.world.item.ItemStack stack : boss.bossLoot(corruption)) event.getDrops().add(ShardDrops.personal(p, stack));
                    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("zombicity.boss.own_loot")
                            .withStyle(net.minecraft.ChatFormatting.GOLD), false);
                }
                return;
            }
            for (net.minecraft.world.item.ItemStack stack : boss.bossLoot(corruption)) {
                net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(boss.level(), boss.getX(), boss.getY(0.5D), boss.getZ(), stack);
                item.setDeltaMovement((boss.getRandom().nextDouble() - 0.5D) * 0.4D, 0.35D, (boss.getRandom().nextDouble() - 0.5D) * 0.4D);
                item.setGlowingTag(true);
                event.getDrops().add(item);
            }
            return;
        }
        if (!(entity instanceof Zombie) || !ModWorldGen.isGrieta(entity.level())) return;
        event.getDrops().clear();
        // Inteligencia: probabilidad de un pedazo extra para quien lo mato
        int extra = 0;
        if (event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player killer
                && entity.getRandom().nextFloat() < com.zombicity.stats.PlayerStats.extraShardChance(killer)) {
            extra = 1;
        }
        // Eventos del piso (tesoro, luna de sangre...) y Nueva partida+ multiplican; el ladron suelta lo robado
        int base = ShardDrops.amountFor(entity);
        // Si lo mato tu lobo fantasma (o cualquier mascota tuya), cuenta tu fortuna
        net.minecraft.world.entity.Entity killerEntity = event.getSource().getEntity();
        if (killerEntity instanceof net.minecraft.world.entity.TamableAnimal pet && pet.getOwner() != null) killerEntity = pet.getOwner();
        if (killerEntity instanceof com.zombicity.entity.Ally ally && ally.getOwner() != null) killerEntity = ally.getOwner();
        float fortune = killerEntity instanceof net.minecraft.world.entity.LivingEntity k
                ? com.zombicity.effect.ModEffects.fortuneMultiplier(k) : 1.0F;
        float mult = fortune * com.zombicity.tower.TowerManager.eventFor(entity).shardMultiplier
                * (1 + com.zombicity.tower.GrietaProgress.at(entity).corruption);
        // Las elites, el minijefe y lo robado salen una vez para todo el equipo (no "por jugador"): asi cada quien cobra completo
        float share = ShardDrops.share(entity);
        extra += Math.round(base * mult) - base;
        if (entity instanceof com.zombicity.entity.ThiefZombie thief) {
            if (share < 1.0F) thief.giveBack();
            extra += thief.getStolen();
        }
        if (com.zombicity.tower.Objectives.isElite(entity)) extra += Math.round(6 * mult / share);
        if (entity instanceof com.zombicity.entity.MiniBoss) extra += Math.round(25 * mult / share);
        event.getDrops().add(ShardDrops.create(entity, extra));
    }

    /** Rayos de decoracion cayendo en el vacio alrededor de los jugadores. */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel any) com.zombicity.tower.Strikes.tick(any);
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || !ModWorldGen.isGrieta(level)) return;
        ShardDrops.tick(level);
        com.zombicity.tower.LavaField.tickPlayers(level);
        com.zombicity.world.GrietaBorder.tick(level);
        if (level.getGameTime() % 5 == 0) TowerManager.tick(level);
        // Aqui no nace nada solo: sin esto el juego lo intenta en cada chunk y cada tick (cambiar la dificultad lo vuelve a activar)
        if (level.getGameTime() % 20 == 0) level.getChunkSource().setSpawnSettings(false, false);
        RandomSource random = level.random;
        for (ServerPlayer player : level.players()) {
            if (random.nextInt(220) != 0) continue;
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 40 + random.nextDouble() * 60;
            double x = player.getX() + Math.cos(angle) * dist;
            double z = player.getZ() + Math.sin(angle) * dist;
            double y = player.getY() - 30 + random.nextDouble() * 50;
            if (TowerLayout.isInsideTower(x, z)) continue;
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt == null) continue;
            bolt.moveTo(x, Math.max(level.getMinBuildHeight() + 1, y), z);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
    }
}
