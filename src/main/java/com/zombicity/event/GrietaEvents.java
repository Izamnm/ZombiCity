package com.zombicity.event;

import com.zombicity.ModConfigs;
import com.zombicity.ZombiCity;
import com.zombicity.world.GrietaTravel;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Reglas de La Grieta: no se rompe la torre y solo se sale muriendo o por una puerta. */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GrietaEvents {
    private static final String TAG_FLOOR = "zombicity_floor";
    private static final String TAG_MAX_FLOOR = "zombicity_max_floor";

    private GrietaEvents() {}

    private static boolean protects(Level level, Entity entity) {
        if (!ModConfigs.PROTECT_GRIETA.get() || !ModWorldGen.isGrieta(level)) return false;
        return !(entity instanceof Player p) || !(p.isCreative() || p.isSpectator());
    }

    /** Bloquea portales del Nether/End, /tp de jugadores normales, etc. */
    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        Entity entity = event.getEntity();
        if (event.getDimension() == ModWorldGen.LA_GRIETA || GrietaTravel.isAllowingExit()) return;
        if (entity instanceof Player && protects(entity.level(), entity)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level level && protects(level, event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        Entity entity = event.getEntity();
        if (entity != null && event.getLevel() instanceof Level level && protects(level, entity)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().getItem() instanceof BucketItem && protects(event.getLevel(), event.getEntity())) {
            event.setUseItem(Event.Result.DENY);
        }
    }

    /**
     * Vaciar o llenar un cubo no pasa por "poner bloque": sin esto, un cubo de agua apagaba el cruce de lava
     * y con uno vacio se podia sacar la lava.
     */
    @SubscribeEvent
    public static void onBucket(net.minecraftforge.event.entity.player.FillBucketEvent event) {
        if (protects(event.getLevel(), event.getEntity())) event.setCanceled(true);
    }

    /** Los zombis de la subida, los jefes y el explorador no se suben a botes ni vagonetas (quedaban atrapados). */
    @SubscribeEvent
    public static void onMount(net.minecraftforge.event.entity.EntityMountEvent event) {
        if (!event.isMounting() || event.getLevel().isClientSide || !ModWorldGen.isGrieta(event.getLevel())) return;
        Entity rider = event.getEntityMounting();
        if (rider instanceof net.minecraft.world.entity.Mob mob && (com.zombicity.tower.TowerManager.isWaveEntity(mob)
                || mob instanceof com.zombicity.entity.boss.GrietaBoss || mob instanceof com.zombicity.entity.ExplorerEntity)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (ModConfigs.PROTECT_GRIETA.get() && ModWorldGen.isGrieta(event.getLevel())) {
            event.getAffectedBlocks().clear();
        }
    }

    /** Muestra el piso actual en la barra de accion y guarda el piso maximo alcanzado. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 10 != 0) return;
        CompoundTag data = player.getPersistentData();
        if (!ModWorldGen.isGrieta(player.level())) {
            data.remove(TAG_FLOOR);
            return;
        }
        int floor = TowerLayout.floorAt(player.getY());
        double dx = TowerLayout.localX(player.getX()), dz = player.getZ();
        boolean insideTower = dx * dx + dz * dz <= (TowerLayout.R + 1) * (TowerLayout.R + 1);
        if (!insideTower || floor < 1) floor = 0;
        if (floor == data.getInt(TAG_FLOOR)) return;
        data.putInt(TAG_FLOOR, floor);
        if (floor == 0 || !ModConfigs.SHOW_FLOOR.get()) return;

        if (floor > data.getInt(TAG_MAX_FLOOR)) data.putInt(TAG_MAX_FLOOR, Math.min(floor, TowerLayout.FLOORS));

        Component msg = floor > TowerLayout.FLOORS
                ? Component.translatable("zombicity.floor.roof").withStyle(ChatFormatting.GOLD)
                : Component.translatable("zombicity.floor", floor, TowerLayout.FLOORS).withStyle(ChatFormatting.RED);
        player.displayClientMessage(msg, true);
        if (TowerLayout.isExitFloor(floor)) {
            player.displayClientMessage(Component.translatable("zombicity.floor.exit").withStyle(ChatFormatting.GOLD), false);
        }
    }
}
