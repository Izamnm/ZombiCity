package com.zombicity;

import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Logros que se dan desde el codigo (los que no tienen un disparador de vanilla). */
public final class ModAdvancements {
    private ModAdvancements() {}

    public static void award(ServerPlayer player, String id) {
        Advancement adv = player.server.getAdvancements().getAdvancement(new ResourceLocation(ZombiCity.MODID, id));
        if (adv == null) return;
        var progress = player.getAdvancements().getOrStartProgress(adv);
        if (progress.isDone()) return;
        for (String c : progress.getRemainingCriteria()) player.getAdvancements().award(adv, c);
    }
}
