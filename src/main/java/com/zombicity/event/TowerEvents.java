package com.zombicity.event;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.block.GrietaSnowBlock;
import com.zombicity.tower.TowerManager;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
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
        if (player.tickCount % 5 == 0 && ModWorldGen.isGrieta(player.level())) {
            TowerManager.tick(player);
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getTo() == ModWorldGen.LA_GRIETA) TowerManager.startRun(player);
        else if (event.getFrom() == ModWorldGen.LA_GRIETA) TowerManager.endRun(player);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ModWorldGen.isGrieta(player.level())) {
            TowerManager.endRun(player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TowerManager.onLogin(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TowerManager.onLogout(player);
    }

    /** En La Grieta los zombis solo sueltan Pedazos de Grieta (mas cuanto mas alto). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof Zombie) || !ModWorldGen.isGrieta(entity.level())) return;
        event.getDrops().clear();
        int floor = entity.getPersistentData().contains(TowerManager.TAG_FLOOR)
                ? entity.getPersistentData().getInt(TowerManager.TAG_FLOOR)
                : Math.max(1, TowerLayout.floorAt(entity.getY()));
        int count = 1 + entity.getRandom().nextInt(2 + floor / 10);
        event.getDrops().add(new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(),
                new ItemStack(ModItems.GRIETA_SHARD.get(), count)));
    }

    /** Rayos de decoracion cayendo en el vacio alrededor de los jugadores. */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || !ModWorldGen.isGrieta(level)) return;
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
