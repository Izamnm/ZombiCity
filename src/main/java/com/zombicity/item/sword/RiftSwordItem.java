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

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= descLines; i++) {
            lines.add(Component.translatable(getDescriptionId() + ".desc" + i).withStyle(i == 1 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        }
    }

    /** A quien pueden lastimar los poderes de las espadas: monstruos, nunca jugadores, aliados ni el explorador. */
    public static boolean isFoe(Entity e, @Nullable Entity owner) {
        if (!(e instanceof LivingEntity living) || !living.isAlive() || e == owner) return false;
        if (e instanceof Player || e instanceof com.zombicity.entity.AllyWither || e instanceof com.zombicity.entity.ExplorerEntity) return false;
        return e instanceof Enemy;
    }
}
