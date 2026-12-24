package com.zombicity.item.sword;

import com.zombicity.entity.RubyBurst;
import com.zombicity.entity.RubyCrystal;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * Espada de Rubi: 3 golpes seguidos (sin dejar pasar mas de 3 segundos) encierran al enemigo en un cristal de rubi.
 * Si le pegas mientras esta encerrado, el cristal explota y lastima a todos los monstruos de alrededor.
 */
public class RubySwordItem extends RiftSwordItem {
    public static final String TAG_HITS = "zombicity_ruby_hits";
    public static final String TAG_LAST = "zombicity_ruby_last";
    public static final int COMBO = 3;
    public static final int COMBO_WINDOW = 60;
    public static final int ENCASE_TICKS = 60;
    private static final DustParticleOptions RUBY = new DustParticleOptions(new Vector3f(0.95F, 0.05F, 0.15F), 1.2F);

    public RubySwordItem(Properties props) {
        super(6500, 9, 1.5F, 3, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof Player player && player.level() instanceof ServerLevel level) {
            RubyCrystal crystal = RubyCrystal.on(target);
            if (crystal != null) {
                // Golpe al cristal: explota
                RubyBurst.explode(level, target, player);
                crystal.discard();
                clear(target);
            } else if (target.isAlive()) {
                CompoundTag data = target.getPersistentData();
                long now = level.getGameTime();
                int hits = now - data.getLong(TAG_LAST) <= COMBO_WINDOW ? data.getInt(TAG_HITS) + 1 : 1;
                data.putLong(TAG_LAST, now);
                data.putInt(TAG_HITS, hits);
                com.zombicity.fx.Particles.send(level, RUBY, target.getX(), target.getY(target.getBbHeight() > 1 ? 0.6 : 0.5), target.getZ(),
                        6 * hits, target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.0D);
                if (hits >= (level(stack) >= 3 ? COMBO - 1 : COMBO)) {
                    RubyCrystal.encase(level, target, ENCASE_TICKS);
                    clear(target);
                }
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    private static void clear(LivingEntity target) {
        target.getPersistentData().remove(TAG_HITS);
        target.getPersistentData().remove(TAG_LAST);
    }
}
