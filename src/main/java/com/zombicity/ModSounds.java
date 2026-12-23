package com.zombicity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ZombiCity.MODID);

    public static final RegistryObject<SoundEvent> HAMMER_SMASH = register("hammer_smash");
    public static final RegistryObject<SoundEvent> FLOOR_CLEARED = register("floor_cleared");
    public static final RegistryObject<SoundEvent> BOSS_LAUGH = register("boss_laugh");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ZombiCity.MODID, name)));
    }

    private ModSounds() {}
}
