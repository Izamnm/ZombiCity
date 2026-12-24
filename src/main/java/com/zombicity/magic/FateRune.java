package com.zombicity.magic;

import com.zombicity.ZombiCity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.core.particles.ParticleTypes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runa del Destino: 10% de morir, 90% de recibir una pieza de netherita encantada al maximo
 * (espada, casco, pechera, pantalones o botas, al azar).
 */
public final class FateRune {
    public static final float DEATH_CHANCE = 0.10F;
    public static final ResourceKey<DamageType> CURSED = ResourceKey.create(Registries.DAMAGE_TYPE,
            new ResourceLocation(ZombiCity.MODID, "cursed_rune"));
    public static final List<Item> OP_ITEMS = List.of(Items.NETHERITE_SWORD, Items.NETHERITE_HELMET,
            Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);

    private FateRune() {}

    public static boolean kills(RandomSource random) {
        return random.nextFloat() < DEATH_CHANCE;
    }

    public static void roll(ServerLevel level, Player player, RandomSource random) {
        if (kills(random)) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(player.getX(), player.getY(), player.getZ());
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6F, 1.4F);
            if (player.getAbilities().instabuild) {
                player.displayClientMessage(Component.translatable("zombicity.rune.fate.creative").withStyle(ChatFormatting.DARK_RED), false);
                return;
            }
            player.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CURSED)),
                    Float.MAX_VALUE);
            return;
        }
        ItemStack prize = opItem(OP_ITEMS.get(random.nextInt(OP_ITEMS.size())));
        if (!player.getInventory().add(prize.copy())) player.drop(prize, false);
        com.zombicity.fx.Particles.send(level, ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY(1.0D), player.getZ(), 60, 0.5D, 0.8D, 0.5D, 0.4D);
        level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8F, 1.0F);
        player.displayClientMessage(Component.translatable("zombicity.rune.fate.win", prize.getHoverName())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
    }

    /** Pieza de netherita con todos sus encantamientos al maximo (sin maldiciones ni encantamientos que choquen). */
    public static ItemStack opItem(Item item) {
        ItemStack stack = new ItemStack(item);
        Map<Enchantment, Integer> ench = new LinkedHashMap<>();
        ench.put(Enchantments.UNBREAKING, 3);
        ench.put(Enchantments.MENDING, 1);
        if (item == Items.NETHERITE_SWORD) {
            ench.put(Enchantments.SHARPNESS, 5);
            ench.put(Enchantments.FIRE_ASPECT, 2);
            ench.put(Enchantments.KNOCKBACK, 2);
            ench.put(Enchantments.MOB_LOOTING, 3);
            ench.put(Enchantments.SWEEPING_EDGE, 3);
        } else {
            ench.put(Enchantments.ALL_DAMAGE_PROTECTION, 4);
            ench.put(Enchantments.THORNS, 3);
            if (item == Items.NETHERITE_HELMET) {
                ench.put(Enchantments.RESPIRATION, 3);
                ench.put(Enchantments.AQUA_AFFINITY, 1);
            } else if (item == Items.NETHERITE_LEGGINGS) {
                ench.put(Enchantments.SWIFT_SNEAK, 3);
            } else if (item == Items.NETHERITE_BOOTS) {
                ench.put(Enchantments.FALL_PROTECTION, 4);
                ench.put(Enchantments.DEPTH_STRIDER, 3);
                ench.put(Enchantments.SOUL_SPEED, 3);
            }
        }
        ench.forEach(stack::enchant);
        stack.setHoverName(Component.translatable("zombicity.rune.fate.prize", stack.getItem().getDescription())
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        return stack;
    }
}
