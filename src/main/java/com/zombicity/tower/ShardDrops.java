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

    /** Pedazo de un zombi: lo recoge uno y lo cobra todo el equipo. */
    static final String TAG_SHARED = "zombicity_shared";
    /** Botin personal de un jefe: solo lo recoge su duenno. */
    private static final String TAG_OWNER = "zombicity_loot_for";
    /** Fracciones de pedazo que le quedaron pendientes a cada jugador. */
    private static final java.util.Map<java.util.UUID, Float> CARRY = new java.util.HashMap<>();

    private ShardDrops() {}

    /**
     * Reparto en equipo: con 4 jugadores salen el doble de zombis que con 1 (no el cuadruple), asi que si los pedazos
     * fueran de quien los recoge cada uno ganaria la mitad que subiendo solo. Por eso un pedazo recogido le paga a todo
     * el equipo: a cada quien la parte {@link GrietaProgress#share} (zombis de uno solo / zombis del equipo), que da
     * justo lo que ganaria solo. Devuelve lo que le toco a quien lo recogio.
     */
    public static int payTeam(net.minecraft.server.level.ServerPlayer picker, int amount) {
        ServerLevel level = picker.serverLevel();
        List<net.minecraft.server.level.ServerPlayer> players = List.of(picker);
        GrietaProgress team = GrietaProgress.of(picker);
        if (com.zombicity.ModConfigs.b(com.zombicity.ModConfigs.SHARED_LOOT) && com.zombicity.world.ModWorldGen.isGrieta(level)) {
            List<net.minecraft.server.level.ServerPlayer> active = TowerManager.activePlayers(level, team);
            if (active.contains(picker)) players = active;
        }
        if (players.size() == 1) {
            ShardWallet.add(picker, amount);
            return amount;
        }
        // (si varios cayeron, los que siguen en pie se reparten su parte)
        float share = Math.max(team.share, 1.0F / players.size());
        int mine = 0;
        for (net.minecraft.server.level.ServerPlayer p : players) {
            float total = amount * share + CARRY.getOrDefault(p.getUUID(), 0.0F);
            int n = (int) (total + 1.0E-3F);
            CARRY.put(p.getUUID(), total - n);
            ShardWallet.add(p, n);
            if (p == picker) mine = n;
        }
        return mine;
    }

    /** Parte de cada pedazo para cada uno en esa torre: lo que sale una sola vez (elites, minijefe) se divide entre esto. */
    public static float share(LivingEntity zombie) {
        return com.zombicity.ModConfigs.b(com.zombicity.ModConfigs.SHARED_LOOT) ? Math.max(0.05F, GrietaProgress.at(zombie).share) : 1.0F;
    }

    /** Botin de jefe para un jugador concreto: aparece a sus pies y nadie mas lo puede recoger. */
    public static ItemEntity personal(net.minecraft.server.level.ServerPlayer owner, ItemStack stack) {
        double a = owner.getRandom().nextDouble() * Math.PI * 2;
        ItemEntity item = new ItemEntity(owner.level(), owner.getX() + Math.cos(a), owner.getY() + 0.6D, owner.getZ() + Math.sin(a), stack);
        item.setDeltaMovement(-Math.cos(a) * 0.03D, 0.25D, -Math.sin(a) * 0.03D);
        item.setGlowingTag(true);
        item.setPickUpDelay(20);
        item.setTarget(owner.getUUID()); // (y no se juntan con los de otro)
        item.getPersistentData().putUUID(TAG_OWNER, owner.getUUID());
        return item;
    }

    /** Botin personal de otro jugador (los ultimos 10 segundos antes de borrarse ya es de cualquiera). */
    static boolean belongsToOther(ItemEntity item, net.minecraft.world.entity.player.Player player) {
        return item.getPersistentData().hasUUID(TAG_OWNER) && !item.getPersistentData().getUUID(TAG_OWNER).equals(player.getUUID())
                && item.lifespan - item.getAge() > 200;
    }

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
        item.getPersistentData().putBoolean(TAG_SHARED, true);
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
