package com.zombicity.effect;

import com.zombicity.ZombiCity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.joml.Vector3f;

/** Efectos propios: Fortuna de la Grieta (mas pedazos y suerte) e Invulnerable (nada te hace dano). */
@Mod.EventBusSubscriber(modid = ZombiCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ZombiCity.MODID);

    /** +50 % de pedazos por nivel en lo que mates y +1 de Suerte por nivel (mejores espadas en la tienda). */
    public static final RegistryObject<MobEffect> FORTUNE = EFFECTS.register("fortune", () ->
            new SimpleEffect(MobEffectCategory.BENEFICIAL, 0x4FD14A, false)
                    .addAttributeModifier(Attributes.LUCK, "0b5a8a3e-6c1d-4f0e-9d7a-3c2b1a0f9e81", 1.0D, AttributeModifier.Operation.ADDITION));

    /** Ningun dano te afecta (salvo caer al vacio o /kill). */
    public static final RegistryObject<MobEffect> INVULNERABLE = EFFECTS.register("invulnerable", () ->
            new SimpleEffect(MobEffectCategory.BENEFICIAL, 0xFFD23F, true));

    private ModEffects() {}

    public static float fortuneMultiplier(LivingEntity e) {
        var inst = e.getEffect(FORTUNE.get());
        return inst == null ? 1.0F : 1.0F + 0.5F * (inst.getAmplifier() + 1);
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity e = event.getEntity();
        if (!e.hasEffect(INVULNERABLE.get()) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        if (e.level() instanceof ServerLevel level) {
            com.zombicity.fx.Particles.send(level, ParticleTypes.ENCHANTED_HIT, e.getX(), e.getY(0.6D), e.getZ(), 8, 0.4D, 0.5D, 0.4D, 0.2D);
            level.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.6F);
        }
    }

    private static final class SimpleEffect extends MobEffect {
        private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.25F), 1.2F);
        private final boolean shimmer;

        SimpleEffect(MobEffectCategory category, int color, boolean shimmer) {
            super(category, color);
            this.shimmer = shimmer;
        }

        @Override
        public boolean isDurationEffectTick(int duration, int amplifier) {
            return shimmer && duration % 2 == 0;
        }

        /** Invulnerable: un escudo de chispas doradas gira alrededor. */
        @Override
        public void applyEffectTick(LivingEntity e, int amplifier) {
            if (!(e.level() instanceof ServerLevel level)) return;
            double a = e.tickCount * 0.5D;
            for (int i = 0; i < 3; i++) {
                double ang = a + i * Math.PI * 2 / 3;
                com.zombicity.fx.Particles.send(level, GOLD, e.getX() + Math.cos(ang) * 0.8D, e.getY() + 0.2D + (e.tickCount % 20) * 0.09D,
                        e.getZ() + Math.sin(ang) * 0.8D, 1, 0, 0, 0, 0);
            }
        }
    }
}
