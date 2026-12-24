package com.zombicity.magic;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Runa de un solo uso: click derecho y se rompe.
 * Unos son consumibles instantaneos (vida, regeneracion, absorcion, velocidad), otros lanzan
 * bolas de fuego o proyectiles de hielo, y el del Destino puede darte un objeto OP... o matarte.
 */
public class RuneItem extends Item {
    public enum Kind {
        HEAL, REGEN, ABSORPTION, SPEED,
        FIRE_1, FIRE_2, FIRE_3,
        ICE_1, ICE_2, ICE_3,
        FATE, WOLVES,
        LIGHTNING, EARTH, VORTEX, BARRIER, METEOR
    }

    private final Kind kind;

    public RuneItem(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        ServerLevel server = (ServerLevel) level;
        if (!cast(server, player)) return InteractionResultHolder.fail(stack);
        player.awardStat(Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(this, 10);
        server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
        com.zombicity.fx.Particles.send(server, new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, stack.copyWithCount(1)),
                player.getX(), player.getY(1.2D), player.getZ(), 12, 0.25D, 0.25D, 0.25D, 0.08D);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResultHolder.consume(stack);
    }

    /** Hace el efecto. Devuelve false si no se pudo usar (y entonces no se gasta). */
    public boolean cast(ServerLevel level, Player player) {
        switch (kind) {
            case HEAL -> {
                if (player.getHealth() >= player.getMaxHealth()) {
                    player.displayClientMessage(Component.translatable("zombicity.rune.full_health").withStyle(ChatFormatting.GRAY), true);
                    return false;
                }
                player.setHealth(player.getMaxHealth());
                aura(level, player, ParticleTypes.HEART, 10);
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.6F);
            }
            case REGEN -> buff(level, player, new MobEffectInstance(MobEffects.REGENERATION, 15 * 20, 1));
            case ABSORPTION -> buff(level, player, new MobEffectInstance(MobEffects.ABSORPTION, 120 * 20, 2));
            case SPEED -> buff(level, player, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 45 * 20, 1));
            case FIRE_1 -> shoot(level, player, false, 6.0F, 1);
            case FIRE_2 -> shoot(level, player, false, 10.0F, 1);
            case FIRE_3 -> shoot(level, player, false, 10.0F, 3);
            case ICE_1 -> shoot(level, player, true, 4.0F, 1);
            case ICE_2 -> shoot(level, player, true, 7.0F, 1);
            case ICE_3 -> shoot(level, player, true, 7.0F, 3);
            case FATE -> FateRune.roll(level, player, level.random);
            case WOLVES -> {
                // 3 lobos fantasma alrededor del jugador
                for (int i = 0; i < 3; i++) {
                    double a = Math.toRadians(player.getYRot() + 90 + (i - 1) * 60);
                    com.zombicity.entity.SpectralWolf.summon(level, player, player.getX() + Math.cos(a) * 1.6D,
                            player.getY(), player.getZ() + Math.sin(a) * 1.6D);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, 1.0F, 1.2F);
                level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.0F, 0.8F);
            }
            case LIGHTNING -> {
                return RuneSpells.lightning(level, player);
            }
            case EARTH -> {
                return RuneSpells.earth(level, player);
            }
            case VORTEX -> {
                return RuneSpells.vortex(level, player);
            }
            case BARRIER -> {
                return RuneSpells.barrier(level, player);
            }
            case METEOR -> {
                return RuneSpells.meteor(level, player);
            }
        }
        return true;
    }

    private static void buff(ServerLevel level, Player player, MobEffectInstance effect) {
        player.addEffect(effect);
        aura(level, player, ParticleTypes.ENCHANT, 40);
        level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    static void aura(ServerLevel level, Player player, net.minecraft.core.particles.ParticleOptions particle, int count) {
        com.zombicity.fx.Particles.send(level, particle, player.getX(), player.getY(0.45D), player.getZ(), count, 0.5D, 0.6D, 0.5D, 0.1D);
    }

    /** Lanza {@code count} proyectiles en abanico hacia donde mira el jugador. */
    public static void shoot(ServerLevel level, Player player, boolean ice, float damage, int count) {
        float spread = 12.0F;
        for (int i = 0; i < count; i++) {
            float yaw = player.getYRot() + (count == 1 ? 0.0F : (i - (count - 1) / 2.0F) * spread);
            SpellBolt bolt = new SpellBolt(level, player, ice, damage);
            bolt.shootFromRotation(player, player.getXRot(), yaw, 0.0F, 1.6F, 0.0F);
            level.addFreshEntity(bolt);
        }
        Vec3 eye = player.getEyePosition();
        level.playSound(null, eye.x, eye.y, eye.z, ice ? SoundEvents.PLAYER_HURT_FREEZE : SoundEvents.BLAZE_SHOOT,
                SoundSource.PLAYERS, 1.0F, ice ? 1.4F : 1.0F);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("zombicity.rune.single_use").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }
}
