package com.zombicity.tower;

import com.zombicity.ModItems;
import com.zombicity.entity.BruteZombie;
import com.zombicity.entity.HammerZombie;
import com.zombicity.entity.NecromancerZombie;
import com.zombicity.entity.SnowyZombie;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Pedazos de Grieta que sueltan los zombis: 1 el normal, 2 el nevado, 2 el del martillo, 1 el corredor,
 * 3 el bruto y 3 el nigromante.
 * Los invocados por el nigromante no sueltan nada.
 * Parpadean en el piso (cada vez mas rapido) y se borran a los pocos segundos.
 */
public final class ShardDrops {
    /** Ticks que dura un pedazo en el piso (10 segundos). */
    public static final int LIFESPAN = 200;
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0F, 0.15F, 0.15F), 0.9F);
    private static final List<ItemEntity> TRACKED = new ArrayList<>();

    private ShardDrops() {}

    public static int amountFor(LivingEntity zombie) {
        if (zombie instanceof NecromancerZombie || zombie instanceof BruteZombie || zombie instanceof com.zombicity.entity.MummyZombie) return 3;
        if (zombie instanceof com.zombicity.entity.ShieldZombie || zombie instanceof com.zombicity.entity.ExplosiveZombie) return 2;
        return zombie instanceof SnowyZombie || zombie instanceof HammerZombie ? 2 : 1;
    }

    public static ItemEntity create(LivingEntity zombie) {
        return create(zombie, 0);
    }

    /** {@code extra}: pedazos de mas (por la inteligencia de quien lo mato). */
    public static ItemEntity create(LivingEntity zombie, int extra) {
        ItemEntity item = new ItemEntity(zombie.level(), zombie.getX(), zombie.getY(), zombie.getZ(),
                new ItemStack(ModItems.GRIETA_SHARD.get(), Math.max(1, Math.round((amountFor(zombie) + extra) * (float) com.zombicity.ModConfigs.d(com.zombicity.ModConfigs.SHARD_MULTIPLIER)))));
        item.setDefaultPickUpDelay();
        item.lifespan = LIFESPAN;
        TRACKED.add(item);
        return item;
    }

    /** Parpadeo + particulas. Se llama cada tick de La Grieta. */
    public static void tick(ServerLevel level) {
        TRACKED.removeIf(ItemEntity::isRemoved);
        for (ItemEntity item : TRACKED) {
            if (item.level() != level) continue;
            int left = item.lifespan - item.getAge();
            int period = left > 100 ? 10 : left > 40 ? 5 : 2;
            item.setGlowingTag((item.getAge() / period) % 2 == 0);
            if (item.getAge() % 4 == 0) {
                com.zombicity.fx.Particles.send(level, RED, item.getX(), item.getY() + 0.3D, item.getZ(), 2, 0.15D, 0.15D, 0.15D, 0.0D);
            }
            if (left <= 2) {
                com.zombicity.fx.Particles.send(level, ParticleTypes.SMOKE, item.getX(), item.getY() + 0.2D, item.getZ(), 6, 0.1D, 0.1D, 0.1D, 0.01D);
            }
        }
    }
}
