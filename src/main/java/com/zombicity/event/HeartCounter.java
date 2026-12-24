package com.zombicity.event;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.network.ModNetwork;
import com.zombicity.world.ModWorldGen;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Corazon de zombi seguro: en el mundo normal cada zombi que matas suma 1. Si en 100 no salio ningun corazon
 * (1 % + 1 % por nivel de Saqueo), el 100 lo suelta seguro. Al salir un corazon (por suerte o seguro) se vuelve a 0.
 * El cliente lo muestra chiquito en rojo en la esquina inferior derecha y se desvanece.
 */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID)
public final class HeartCounter {
    public static final int GUARANTEED = 100;

    /** Zombis para el corazon seguro (configurable: balance > economia > heartPity). */
    public static int goal() {
        return com.zombicity.ModConfigs.i(com.zombicity.ModConfigs.HEART_PITY);
    }
    public static final String TAG = "zombicity_heart_kills";
    public static final TagKey<EntityType<?>> DROPS_HEART = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(ZombiCity.MODID, "drops_zombie_heart"));

    private HeartCounter() {}

    private static CompoundTag data(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }

    public static int kills(Player player) {
        return data(player).getInt(TAG);
    }

    public static void setKills(Player player, int kills) {
        data(player).putInt(TAG, kills);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || ModWorldGen.isGrieta(entity.level()) || !entity.getType().is(DROPS_HEART)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        if (com.zombicity.entity.SummonRise.isSummon(entity) || entity instanceof com.zombicity.entity.Ally) return;
        boolean lucky = event.getDrops().stream().anyMatch(it -> it.getItem().is(ModItems.ZOMBIE_HEART.get()));
        int kills = kills(player) + 1;
        if (lucky) {
            setKills(player, 0);
            ModNetwork.sendKillCount(player, kills, true);
            return;
        }
        if (kills >= goal()) {
            ItemEntity heart = new ItemEntity(entity.level(), entity.getX(), entity.getY(0.5D), entity.getZ(), new ItemStack(ModItems.ZOMBIE_HEART.get()));
            heart.setDefaultPickUpDelay();
            heart.setGlowingTag(true);
            event.getDrops().add(heart);
            entity.level().playSound(null, entity.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 0.6F);
            setKills(player, 0);
            ModNetwork.sendKillCount(player, kills, true);
            return;
        }
        setKills(player, kills);
        ModNetwork.sendKillCount(player, kills, false);
    }
}
