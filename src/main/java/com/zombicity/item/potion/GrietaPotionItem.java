package com.zombicity.item.potion;

import com.zombicity.effect.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/** Pociones de La Grieta: se usan al instante con click derecho (sin animacion de beber). */
public class GrietaPotionItem extends Item {
    public enum Kind {
        HEAL_SMALL(0xE5484D), HEAL(0xD52A35), HEAL_BIG(0xFF5A6E),
        STRENGTH(0xC8303A), FURY(0x8E1020),
        AGILITY(0x3AA0E8), AGILITY_BIG(0x1FC8FF),
        LUCK(0x4FD14A), LUCK_BIG(0x7CF05A),
        MYSTERY(0xA040FF), INVULNERABLE(0xFFD23F);

        public final int color;

        Kind(int color) {
            this.color = color;
        }
    }

    /** Lo bueno y lo malo que puede salir de la poción misteriosa. */
    private record Roll(Supplier<MobEffect> effect, int ticks, int amp) {}

    private static final Roll[] GOOD = {
            new Roll(() -> MobEffects.HEAL, 1, 1), new Roll(() -> MobEffects.DAMAGE_BOOST, 600, 1), new Roll(() -> MobEffects.MOVEMENT_SPEED, 600, 1),
            new Roll(() -> ModEffects.FORTUNE.get(), 1200, 0), new Roll(() -> MobEffects.REGENERATION, 200, 1),
            new Roll(() -> MobEffects.DAMAGE_RESISTANCE, 400, 1), new Roll(() -> MobEffects.INVISIBILITY, 600, 0),
            new Roll(() -> MobEffects.FIRE_RESISTANCE, 1200, 0), new Roll(() -> ModEffects.INVULNERABLE.get(), 60, 0),
            new Roll(() -> MobEffects.ABSORPTION, 1200, 2)};
    private static final Roll[] BAD = {
            new Roll(() -> MobEffects.MOVEMENT_SLOWDOWN, 200, 1), new Roll(() -> MobEffects.BLINDNESS, 100, 0),
            new Roll(() -> MobEffects.WEAKNESS, 300, 0), new Roll(() -> MobEffects.LEVITATION, 60, 0),
            new Roll(() -> MobEffects.CONFUSION, 160, 0)};

    public static final int INVULNERABLE_TICKS = 80;
    public static final int INVULNERABLE_COOLDOWN = 1200;

    private final Kind kind;

    public GrietaPotionItem(Kind kind, Properties props) {
        super(props.stacksTo(16));
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (kind == Kind.HEAL_SMALL || kind == Kind.HEAL || kind == Kind.HEAL_BIG) {
            if (player.getHealth() >= player.getMaxHealth() && kind != Kind.HEAL_BIG) {
                if (!level.isClientSide) player.displayClientMessage(Component.translatable("zombicity.potion.full").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(stack);
            }
        }
        if (!level.isClientSide) {
            apply(player);
            ServerLevel server = (ServerLevel) level;
            float r = ((kind.color >> 16) & 255) / 255F, g = ((kind.color >> 8) & 255) / 255F, b = (kind.color & 255) / 255F;
            com.zombicity.fx.Particles.send(server, new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(r, g, b), 1.3F),
                    player.getX(), player.getY(1.0D), player.getZ(), 24, 0.45D, 0.6D, 0.45D, 0);
            com.zombicity.fx.Particles.send(server, ParticleTypes.EFFECT, player.getX(), player.getY(0.6D), player.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.1D);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.8F, 1.3F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        // Pequena espera entre pociones; la de invulnerabilidad, mucho mas
        player.getCooldowns().addCooldown(this, kind == Kind.INVULNERABLE ? INVULNERABLE_COOLDOWN : 10);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Lo que hace cada poción. */
    public void apply(Player p) {
        switch (kind) {
            case HEAL_SMALL -> p.heal(6.0F);
            case HEAL -> {
                p.heal(12.0F);
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
            }
            case HEAL_BIG -> {
                p.setHealth(p.getMaxHealth());
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1200, 0));
            }
            case STRENGTH -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1200, 0));
            case FURY -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 900, 1));
            case AGILITY -> {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1800, 0));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP, 1800, 0));
            }
            case AGILITY_BIG -> {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 1));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP, 1200, 1));
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 1200, 0));
            }
            case LUCK -> p.addEffect(new MobEffectInstance(ModEffects.FORTUNE.get(), 2400, 0));
            case LUCK_BIG -> p.addEffect(new MobEffectInstance(ModEffects.FORTUNE.get(), 2400, 1));
            case MYSTERY -> {
                boolean good = p.getRandom().nextFloat() < 0.8F;
                Roll[] pool = good ? GOOD : BAD;
                Roll roll = pool[p.getRandom().nextInt(pool.length)];
                MobEffect effect = roll.effect().get();
                if (effect.isInstantenous()) effect.applyInstantenousEffect(null, null, p, roll.amp(), 1.0D);
                else p.addEffect(new MobEffectInstance(effect, roll.ticks(), roll.amp()));
                p.displayClientMessage(Component.translatable(good ? "zombicity.potion.mystery.good" : "zombicity.potion.mystery.bad",
                        effect.getDisplayName()).withStyle(good ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_RED), true);
            }
            case INVULNERABLE -> {
                p.addEffect(new MobEffectInstance(ModEffects.INVULNERABLE.get(), INVULNERABLE_TICKS, 0));
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.5F, 1.6F);
            }
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return kind == Kind.INVULNERABLE || kind == Kind.MYSTERY || kind == Kind.LUCK_BIG || kind == Kind.FURY;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("zombicity.potion.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
