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
        if (event.getTo() == ModWorldGen.LA_GRIETA) TowerManager.join(player);
        else if (event.getFrom() == ModWorldGen.LA_GRIETA) TowerManager.leave(player);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ModWorldGen.isGrieta(player.level())) {
            TowerManager.leave(player);
        }
        if (event.getEntity() instanceof NecromancerZombie necro && !necro.level().isClientSide) necro.dispelSummons();
        if (event.getEntity() instanceof com.zombicity.entity.MummyZombie mummy && !mummy.level().isClientSide) mummy.dispelBats();
        if (!event.getEntity().level().isClientSide) TowerManager.leaveEmpoweredTeam(event.getEntity());
    }

    /** Los invocados del nigromante salen del piso poco a poco; los congelados no se mueven. */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof Mob mob && mob.level() instanceof ServerLevel level) {
            if (SummonRise.isRising(mob)) SummonRise.tick(level, mob);
            com.zombicity.magic.Freeze.tick(level, mob);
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
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TowerManager.onLogout(player);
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
        if (!(entity instanceof Zombie) || !ModWorldGen.isGrieta(entity.level())) return;
        event.getDrops().clear();
        // Inteligencia: probabilidad de un pedazo extra para quien lo mato
        int extra = 0;
        if (event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player killer
                && entity.getRandom().nextFloat() < com.zombicity.stats.PlayerStats.extraShardChance(killer)) {
            extra = 1;
        }
        event.getDrops().add(ShardDrops.create(entity, extra));
    }

    /** Rayos de decoracion cayendo en el vacio alrededor de los jugadores. */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || !ModWorldGen.isGrieta(level)) return;
        ShardDrops.tick(level);
        if (level.getGameTime() % 5 == 0) TowerManager.tick(level);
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
