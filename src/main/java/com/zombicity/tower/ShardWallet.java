package com.zombicity.tower;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.network.ClientGrietaState;
import com.zombicity.network.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Los Pedazos de Grieta son puntos, no ocupan espacio: al tocar uno tirado se suma a tu contador
 * (como la experiencia). Se guarda en los datos del jugador que sobreviven a la muerte.
 * Si por cualquier motivo llega un pedazo al inventario (/give, mundos viejos, un cofre), se convierte solo.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ShardWallet {
    private static final String TAG = "zombicity_shards";

    private ShardWallet() {}

    private static CompoundTag persisted(Player player) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }

    /** Pedazos que tiene el jugador (en el cliente, los que le mando el servidor). */
    public static int get(Player player) {
        if (player.level().isClientSide) return ClientGrietaState.shards();
        absorb(player);
        return persisted(player).getInt(TAG);
    }

    public static void set(Player player, int amount) {
        persisted(player).putInt(TAG, Math.max(0, amount));
        if (player instanceof ServerPlayer sp) sync(sp);
    }

    public static void add(Player player, int amount) {
        if (amount <= 0) return;
        set(player, get(player) + amount);
    }

    /** Cobra si alcanza; si no, no cobra nada. */
    public static boolean spend(Player player, int amount) {
        int have = get(player);
        if (have < amount) return false;
        set(player, have - amount);
        return true;
    }

    /** Quita hasta {@code amount} (lo que haya) y dice cuantos quito. */
    public static int take(Player player, int amount) {
        int have = get(player);
        int n = Math.min(have, Math.max(0, amount));
        if (n > 0) set(player, have - n);
        return n;
    }

    /** Convierte en puntos los pedazos que esten en el inventario. */
    public static void absorb(Player player) {
        if (player.level().isClientSide) return;
        var inv = player.getInventory();
        int found = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(ModItems.GRIETA_SHARD.get())) {
                found += stack.getCount();
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        if (found > 0) {
            CompoundTag p = persisted(player);
            p.putInt(TAG, p.getInt(TAG) + found);
            if (player instanceof ServerPlayer sp) sync(sp);
        }
    }

    public static void sync(ServerPlayer player) {
        ModNetwork.sendShards(player, persisted(player).getInt(TAG));
    }

    // ------------------------------------------------------------------ eventos

    /** Recoger un pedazo del piso: desaparece y suma puntos (con la animacion y el sonido de recoger). */
    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent event) {
        ItemEntity item = event.getItem();
        if (event.getEntity().level().isClientSide) return;
        if (ShardDrops.belongsToOther(item, event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (!item.getItem().is(ModItems.GRIETA_SHARD.get())) return;
        event.setCanceled(true);
        Player player = event.getEntity();
        int n = item.getItem().getCount();
        player.take(item, n);
        item.discard();
        if (player instanceof ServerPlayer sp && item.getPersistentData().getBoolean(ShardDrops.TAG_SHARED)) ShardDrops.payTeam(sp, n);
        else add(player, n);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS,
                0.25F, 1.4F + player.getRandom().nextFloat() * 0.4F);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.player.level().isClientSide && event.player.tickCount % 10 == 0) absorb(event.player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            absorb(sp);
            sync(sp);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sync(sp);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sync(sp);
    }
}
