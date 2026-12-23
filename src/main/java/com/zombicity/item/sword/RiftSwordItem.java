package com.zombicity.item.sword;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeTier;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Espadas de La Grieta: solo se consiguen con los exploradores de la torre (ver {@code SwordRoll}).
 * Cada una tiene su descripcion en el idioma del juego: item.zombicity.ID.desc1, desc2...
 */
public class RiftSwordItem extends SwordItem {
    private final int descLines;

    /**
     * @param damage   dano total que se ve en la descripcion (como el "7 de dano" de la espada de diamante)
     * @param speed    golpes por segundo (las espadas normales: 1.6)
     */
    public RiftSwordItem(int uses, int damage, float speed, int descLines, Properties props) {
        super(tier(uses), damage - 1, speed - 4.0F, props);
        this.descLines = descLines;
    }

    private static Tier tier(int uses) {
        return new ForgeTier(4, uses, 9.0F, 0.0F, 15, BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.EMPTY);
    }

    // ------------------------------------------------------------------ forja (niveles I a III)

    public static final String TAG_LEVEL = "ZombiCityLevel";
    public static final int MAX_LEVEL = 3;
    private static final java.util.UUID LEVEL_DAMAGE = java.util.UUID.fromString("7d1f4c2e-9a3b-4e5f-8c6d-1a2b3c4d5e6f");

    public static int level(ItemStack stack) {
        return net.minecraft.util.Mth.clamp(stack.getOrCreateTag().getInt(TAG_LEVEL), 1, MAX_LEVEL);
    }

    public static void setLevel(ItemStack stack, int level) {
        stack.getOrCreateTag().putInt(TAG_LEVEL, net.minecraft.util.Mth.clamp(level, 1, MAX_LEVEL));
    }

    /** Espera del poder: 15% menos por cada nivel de forja. */
    public static int cooldownFor(ItemStack stack, int base) {
        return Math.round(base * (1.0F - 0.15F * (level(stack) - 1)));
    }

    /** Precio base para la forja (el de la tienda). */
    public int forgeBase() {
        for (com.zombicity.menu.SwordRoll.Sword s : com.zombicity.menu.SwordRoll.Sword.values()) {
            if (s.item.get() == this) return s.basePrice;
        }
        return 1200;
    }

    /** Pedazos para subir al siguiente nivel (II: la mitad del precio, III: tres cuartos + una esencia de jefe). */
    public int upgradeShards(ItemStack stack) {
        return level(stack) == 1 ? forgeBase() / 2 : forgeBase() * 3 / 4;
    }

    public boolean upgradeNeedsEssence(ItemStack stack) {
        return level(stack) >= 2;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = super.getName(stack);
        int lvl = stack.hasTag() ? level(stack) : 1;
        return lvl <= 1 ? name : Component.empty().append(name).append(lvl == 2 ? " II" : " III");
    }

    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier> getAttributeModifiers(
            net.minecraft.world.entity.EquipmentSlot slot, ItemStack stack) {
        var base = super.getAttributeModifiers(slot, stack);
        int lvl = stack.hasTag() ? level(stack) : 1;
        if (slot != net.minecraft.world.entity.EquipmentSlot.MAINHAND || lvl <= 1) return base;
        var builder = com.google.common.collect.ImmutableMultimap.<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>builder();
        builder.putAll(base);
        builder.put(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                LEVEL_DAMAGE, "Forge level", 1.5D * (lvl - 1), net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
        return builder.build();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= descLines; i++) {
            lines.add(Component.translatable(getDescriptionId() + ".desc" + i).withStyle(i == 1 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        }
        int lvl = level(stack);
        lines.add(Component.translatable("zombicity.forge.level", lvl, MAX_LEVEL).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (lvl < MAX_LEVEL) {
            lines.add(Component.translatable(upgradeNeedsEssence(stack) ? "zombicity.forge.hint_essence" : "zombicity.forge.hint",
                    upgradeShards(stack)).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** A quien pueden lastimar los poderes de las espadas: monstruos, nunca jugadores, aliados ni el explorador. */
    public static boolean isFoe(Entity e, @Nullable Entity owner) {
        if (!(e instanceof LivingEntity living) || !living.isAlive() || e == owner) return false;
        if (e instanceof Player || e instanceof com.zombicity.entity.AllyWither || e instanceof com.zombicity.entity.ExplorerEntity
                || e instanceof com.zombicity.entity.ShadeGhoul) return false;
        return e instanceof Enemy;
    }
}
