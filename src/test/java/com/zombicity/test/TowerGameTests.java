package com.zombicity.test;

import com.zombicity.ModBlocks;
import com.zombicity.ModEntities;
import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.block.GrietaSealBlock;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.entity.BruteZombie;
import com.zombicity.entity.HammerZombie;
import com.zombicity.entity.RunnerZombie;
import com.zombicity.entity.NecromancerZombie;
import com.zombicity.entity.SummonRise;
import com.zombicity.entity.ShopType;
import com.zombicity.entity.SnowyZombie;
import com.zombicity.menu.ShopMenu;
import com.zombicity.tower.GrietaProgress;
import com.zombicity.tower.ShardDrops;
import com.zombicity.tower.TowerManager;
import com.zombicity.world.GrietaTravel;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ZombiCity.MODID)
@PrefixGameTestTemplate(false)
public class TowerGameTests {

    // ------------------------------------------------------------------ utilidades

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
        ZombiCity.LOGGER.info("[TEST OK] {}", what);
    }

    /** Como makeMockServerPlayerInLevel, pero con un canal de red simulado (Forge lo necesita al cambiar de dimension). */
    private static ServerPlayer enterPlayer(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name));
        net.minecraft.network.Connection conn = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(conn);
        level.getServer().getPlayerList().placeNewPlayer(conn, player);
        player.setGameMode(GameType.SURVIVAL);
        GrietaTravel.enter(player);
        player.hasChangedDimension(); // el cliente real confirma la llegada; el falso no
        return player;
    }

    private static void killAndRemove(ServerPlayer p) {
        if (p.isAlive()) p.hurt(p.serverLevel().damageSources().fellOutOfWorld(), 10000.0F);
        p.server.getPlayerList().remove(p);
    }

    private static List<Zombie> zombiesOn(ServerLevel level, int floor) {
        int y = TowerLayout.floorBaseY(floor);
        return level.getEntitiesOfClass(Zombie.class, new AABB(-22, y, -22, 22, y + 8, 22),
                z -> z.isAlive() && TowerManager.isWaveEntity(z));
    }

    private static void moveTo(ServerPlayer p, Vec3 v) {
        p.teleportTo(p.serverLevel(), v.x, v.y, v.z, 0.0F, 0.0F);
    }

    private static BlockPos sealAbove(ServerLevel level, int stairFloor) {
        int y = TowerLayout.floorBaseY(stairFloor + 1);
        for (int x = -16; x <= 16; x++)
            for (int z = -16; z <= 16; z++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos).is(ModBlocks.GRIETA_SEAL.get())) return pos;
            }
        return null;
    }

    /** Espera a que los chunks de la torre esten activos (en el juego real los activa el jugador). */
    private static void whenTowerReady(GameTestHelper h, ServerLevel g, Runnable then, int waited) {
        boolean ready = true;
        for (int cx = -2; cx <= 1 && ready; cx++)
            for (int cz = -2; cz <= 1 && ready; cz++)
                ready = g.isPositionEntityTicking(new BlockPos(cx * 16 + 8, 65, cz * 16 + 8));
        if (ready) then.run();
        else if (waited > 1500) h.fail("la torre nunca termino de cargar");
        else h.runAfterDelay(10, () -> whenTowerReady(h, g, then, waited + 10));
    }

    private static void loadTower(ServerLevel g) {
        for (int cx = -2; cx <= 1; cx++)
            for (int cz = -2; cz <= 1; cz++) g.setChunkForced(cx, cz, true);
    }

    // ------------------------------------------------------------------ un jugador

    @GameTest(template = "empty", timeoutTicks = 2000, batch = "a_solo")
    public static void soloClimb(GameTestHelper h) {
        ServerPlayer p = enterPlayer(h, "solo");
        ServerLevel g = p.serverLevel();
        check(h, ModWorldGen.isGrieta(g), "el jugador entra a La Grieta");
        GrietaProgress team = GrietaProgress.get(p.server);
        team.maxCleared = 0;
        check(h, team.floor == 0 && team.members.contains(p.getUUID()), "la subida empieza en la isla y el jugador es del equipo");
        loadTower(g);
        whenTowerReady(h, g, () -> soloSteps(h, p, g, team), 0);
    }

    private static void soloSteps(GameTestHelper h, ServerPlayer p, ServerLevel g, GrietaProgress team) {
        moveTo(p, TowerLayout.arrival(1));
        TowerManager.tick(g);
        check(h, team.floor == 1 && !team.cleared, "al llegar al piso 1 empieza el piso");
        List<Zombie> z1 = zombiesOn(g, 1);
        check(h, z1.size() == 4 && team.waveSize == 4, "1 jugador: 4 zombis en el piso 1 (hay " + z1.size() + ")");
        check(h, zombiesOn(g, 2).isEmpty(), "en el piso 2 no hay zombis todavia");
        BlockPos seal1 = sealAbove(g, 1);
        check(h, seal1 != null && !GrietaSealBlock.canPass(p, seal1), "el sello no deja pasar con zombis vivos");

        moveTo(p, TowerLayout.arrival(3));
        TowerManager.tick(g);
        check(h, TowerLayout.floorAt(p.getY()) == 1, "si te cuelas al piso 3 te regresa al 1");

        // Drops: siempre 1 por zombi normal, con tiempo limitado (se limpia lo que dejo otra prueba)
        g.getEntitiesOfClass(ItemEntity.class, new AABB(-22, 60, -22, 22, 80, 22)).forEach(Entity::discard);
        z1.forEach(z -> z.hurt(g.damageSources().playerAttack(p), 1000.0F));
        List<ItemEntity> drops = g.getEntitiesOfClass(ItemEntity.class, new AABB(-22, 60, -22, 22, 80, 22), ItemEntity::isAlive);
        int shards = drops.stream().mapToInt(i -> i.getItem().getCount()).sum();
        check(h, drops.stream().allMatch(i -> i.getItem().is(ModItems.GRIETA_SHARD.get())) && shards == 4,
                "4 zombis normales sueltan exactamente 4 Pedazos de Grieta (" + shards + ")");
        check(h, drops.stream().allMatch(i -> i.lifespan == ShardDrops.LIFESPAN), "los pedazos se borran a los " + ShardDrops.LIFESPAN / 20 + " segundos");
        TowerManager.tick(g);
        check(h, team.cleared && team.maxCleared == 1 && GrietaSealBlock.canPass(p, seal1), "piso 1 despejado y el sello deja pasar");

        moveTo(p, TowerLayout.arrival(2));
        TowerManager.tick(g);
        check(h, team.floor == 2 && !GrietaSealBlock.canPass(p, seal1), "sube al 2 y no puede volver a bajar");
        moveTo(p, TowerLayout.arrival(1));
        TowerManager.tick(g);
        check(h, TowerLayout.floorAt(p.getY()) == 2, "si baja al piso 1 lo regresa al 2");

        // Piso 5: tienda
        zombiesOn(g, 2).forEach(Entity::discard);
        team.floor = 4;
        team.cleared = true;
        team.maxCleared = 4;
        moveTo(p, TowerLayout.arrival(5));
        TowerManager.tick(g);
        List<Zombie> z5 = zombiesOn(g, 5);
        check(h, team.floor == 5 && team.waveSize == 8, "piso 5 nuevo: 8 zombis (" + team.waveSize + ")");
        long empowered = z5.stream().filter(z -> z.getPersistentData().getBoolean(TowerManager.TAG_EMPOWERED)).count();
        check(h, empowered <= 1, "como maximo 1 zombi potenciado con 1 jugador (" + empowered + ")");
        z5.forEach(Entity::discard);
        TowerManager.tick(g);
        Vec3 shop = TowerLayout.shopkeeper(5);
        List<ExplorerEntity> ex = g.getEntitiesOfClass(ExplorerEntity.class, new AABB(shop, shop).inflate(2));
        check(h, ex.size() == 1 && ex.get(0).getShopType() == ShopType.WEAPONS && ex.get(0).isShopOpen(),
                "al despejar el piso 5 llega el explorador con la tienda de armas abierta");
        ExplorerEntity explorer = ex.get(0);
        explorer.setShopOpen(false);
        ShopMenu menu = new ShopMenu(1, p.getInventory(), explorer);
        p.getInventory().add(new ItemStack(Items.DIAMOND, 9));
        check(h, !menu.clickMenuButton(p, ShopMenu.BUTTON_PAY_DIAMONDS), "con 9 diamantes no alcanza");
        p.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        check(h, menu.clickMenuButton(p, ShopMenu.BUTTON_PAY_DIAMONDS) && explorer.isShopOpen()
                && p.getInventory().countItem(Items.DIAMOND) == 2, "con 10 diamantes se abre (cobra exactamente 10)");

        // Morir solo: se reinicia la subida, se queda lo desbloqueado
        p.hurt(g.damageSources().fellOutOfWorld(), 1000.0F);
        check(h, team.floor == 0 && team.maxCleared == 5 && team.members.isEmpty(), "al morir el ultimo del equipo se reinicia (maximo 5 se queda)");
        check(h, !explorer.isAlive(), "el explorador se va al reiniciar");
        killAndRemove(p);

        // Volver a entrar: pisos superados con 1-3 zombis
        ServerPlayer p2 = enterPlayer(h, "solo2");
        moveTo(p2, TowerLayout.arrival(1));
        TowerManager.tick(g);
        check(h, team.floor == 1 && team.waveSize >= 1 && team.waveSize <= 3, "piso ya superado: " + team.waveSize + " zombis (1 a 3)");
        killAndRemove(p2);

        // Martillo y nieve
        HammerZombie hz = ModEntities.HAMMER_ZOMBIE.get().create(g);
        hz.moveTo(0.5, 65, 25.5);
        hz.finalizeSpawn(g, g.getCurrentDifficultyAt(hz.blockPosition()), MobSpawnType.EVENT, null, null);
        g.addFreshEntity(hz);
        hz.tick();
        double dmg = hz.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        check(h, hz.getMainHandItem().is(ModItems.ZOMBIE_HAMMER.get()) && Math.abs(dmg - 7.0D) < 0.01D,
                "el zombi con martillo lleva su martillo y pega 7 (" + dmg + ")");
        check(h, ShardDrops.amountFor(hz) == 2, "el del martillo suelta 2 pedazos");
        SnowyZombie sz = ModEntities.SNOWY_ZOMBIE.get().create(g);
        check(h, ShardDrops.amountFor(sz) == 2, "el nevado suelta 2 pedazos");
        Zombie husk = EntityType.HUSK.create(g);
        check(h, ShardDrops.amountFor(husk) == 1, "el husk suelta 1 pedazo");

        // Potenciar: de 1 a 3 efectos distintos
        boolean effectsOk = true;
        for (int i = 0; i < 40; i++) {
            Zombie z = EntityType.ZOMBIE.create(g);
            TowerManager.empower(z, g.random);
            int n = z.getActiveEffects().size();
            if (n < 1 || n > 3) effectsOk = false;
        }
        check(h, effectsOk, "los zombis potenciados tienen de 1 a 3 efectos");
        Zombie regen = EntityType.ZOMBIE.create(g);
        regen.moveTo(2.5, 65, 27.5);
        g.addFreshEntity(regen);
        regen.getPersistentData().putBoolean(TowerManager.TAG_EMPOWERED, true);
        regen.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION,
                net.minecraft.world.effect.MobEffectInstance.INFINITE_DURATION, 0));
        regen.setHealth(10.0F);
        for (int i = 0; i < 60; i++) regen.tick();
        check(h, regen.getHealth() > 10.0F, "la regeneracion si cura a un zombi potenciado (" + regen.getHealth() + ")");
        regen.discard();
        hz.discard();

        BlockPos snowPos = new BlockPos(0, 65, 26);
        g.setBlockAndUpdate(snowPos, ModBlocks.GRIETA_SNOW.get().defaultBlockState());
        h.runAfterDelay(105, () -> {
            check(h, g.getBlockState(snowPos).isAir(), "la nieve se derritio a los 5 segundos");
            GrietaProgress t = GrietaProgress.get(g.getServer());
            check(h, t.members.isEmpty(), "el equipo quedo vacio al terminar");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ mundo normal

    @GameTest(template = "empty", timeoutTicks = 200, batch = "c_overworld")
    public static void overworldDropsUntouched(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        check(h, !ModWorldGen.isGrieta(level), "la prueba corre en el mundo normal");
        net.minecraft.world.entity.player.Player killer = h.makeMockSurvivalPlayer();
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        AABB area = new AABB(at).inflate(4);
        for (int i = 0; i < 40; i++) {
            Zombie z = (i % 2 == 0 ? EntityType.ZOMBIE : EntityType.HUSK).create(level);
            z.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            level.addFreshEntity(z);
            z.hurt(level.damageSources().playerAttack(killer), 1000.0F);
        }
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, area, ItemEntity::isAlive);
        int flesh = drops.stream().filter(i -> i.getItem().is(Items.ROTTEN_FLESH)).mapToInt(i -> i.getItem().getCount()).sum();
        boolean shards = drops.stream().anyMatch(i -> i.getItem().is(ModItems.GRIETA_SHARD.get()));
        boolean timed = drops.stream().anyMatch(i -> i.lifespan == ShardDrops.LIFESPAN);
        check(h, flesh > 0, "los zombis del mundo normal sueltan su carne podrida (" + flesh + " de 40 zombis)");
        check(h, !shards, "en el mundo normal NO sueltan Pedazos de Grieta");
        check(h, !timed, "en el mundo normal los drops no desaparecen rapido");
        drops.forEach(Entity::discard);
        h.succeed();
    }

    // ------------------------------------------------------------------ equipo

    @GameTest(template = "empty", timeoutTicks = 2000, batch = "b_team")
    public static void teamClimb(GameTestHelper h) {
        ServerPlayer a = enterPlayer(h, "ana");
        ServerPlayer b = enterPlayer(h, "beto");
        ServerLevel g = a.serverLevel();
        GrietaProgress team = GrietaProgress.get(a.server);
        team.maxCleared = 0;
        check(h, team.members.size() == 2, "2 jugadores en el equipo");
        loadTower(g);
        whenTowerReady(h, g, () -> teamSteps(h, a, b, g, team), 0);
    }

    private static void teamSteps(GameTestHelper h, ServerPlayer a, ServerPlayer b, ServerLevel g, GrietaProgress team) {
        moveTo(a, TowerLayout.arrival(1));
        TowerManager.tick(g);
        check(h, team.floor == 1 && team.waveSize == 8, "2 jugadores: el piso 1 tiene 8 zombis en vez de 4 (" + team.waveSize + ")");
        List<Zombie> z1 = zombiesOn(g, 1);
        long empowered = z1.stream().filter(z -> z.getPersistentData().getBoolean(TowerManager.TAG_EMPOWERED)).count();
        check(h, empowered <= 2, "como maximo 1 potenciado por jugador (" + empowered + ")");
        BlockPos seal1 = sealAbove(g, 1);
        check(h, !GrietaSealBlock.canPass(b, seal1), "el sello esta cerrado para todo el equipo");
        z1.forEach(z -> z.hurt(g.damageSources().playerAttack(a), 1000.0F));
        TowerManager.tick(g);
        check(h, GrietaSealBlock.canPass(a, seal1) && GrietaSealBlock.canPass(b, seal1), "despejado: el sello se abre para los dos");

        // Ana sube; Beto se habia quedado en el piso 1 -> aparece arriba con ella
        moveTo(b, TowerLayout.arrival(1));
        moveTo(a, TowerLayout.arrival(2));
        TowerManager.tick(g);
        TowerManager.tick(g);
        check(h, team.floor == 2 && TowerLayout.floorAt(b.getY()) == 2, "el que se quedo abajo aparece en el piso del equipo");
        check(h, team.waveSize == 10, "piso 2 con 2 jugadores: 10 zombis (" + team.waveSize + ")");

        // Beto muere: el equipo sigue
        b.hurt(g.damageSources().fellOutOfWorld(), 1000.0F);
        check(h, team.floor == 2 && team.members.size() == 1, "si muere uno, el equipo sigue en el piso 2");

        // Entra Caro: aparece en el piso del equipo
        ServerPlayer c = enterPlayer(h, "caro");
        check(h, TowerLayout.floorAt(c.getY()) == 2 && TowerLayout.isInsideTower(c.getX(), c.getZ()),
                "quien entra con la subida en marcha aparece en el piso del equipo");

        // Salen todos: se reinicia
        killAndRemove(a);
        check(h, team.floor == 2, "mientras quede alguien dentro no se reinicia");
        killAndRemove(c);
        killAndRemove(b);
        check(h, team.floor == 0 && team.maxCleared == 1 && zombiesOn(g, 2).isEmpty(),
                "sin nadie dentro se reinicia la subida (se queda el piso 1) y se van los zombis");
        h.succeed();
    }

    // ------------------------------------------------------------------ nigromante

    @GameTest(template = "empty", timeoutTicks = 2000, batch = "d_necro")
    public static void necromancer(GameTestHelper h) {
        ServerPlayer p = enterPlayer(h, "nigro");
        ServerLevel g = p.serverLevel();
        // Que no lo maten durante la prueba
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,
                net.minecraft.world.effect.MobEffectInstance.INFINITE_DURATION, 10));
        GrietaProgress team = GrietaProgress.get(p.server);
        loadTower(g);
        whenTowerReady(h, g, () -> necroSteps(h, p, g, team), 0);
    }

    private static void necroSteps(GameTestHelper h, ServerPlayer p, ServerLevel g, GrietaProgress team) {
        team.floor = 15;
        team.cleared = true;
        team.maxCleared = 15;
        moveTo(p, TowerLayout.arrival(16));
        TowerManager.tick(g);
        check(h, team.floor == 16, "llega al piso 16");
        zombiesOn(g, 16).forEach(Entity::discard);
        check(h, ShardDrops.amountFor(ModEntities.NECROMANCER_ZOMBIE.get().create(g)) == 3, "el nigromante suelta 3 pedazos");

        Vec3 at = TowerLayout.arrival(16);
        NecromancerZombie necro = ModEntities.NECROMANCER_ZOMBIE.get().create(g);
        necro.moveTo(at.x, at.y, at.z - 6.0D, 0.0F, 0.0F);
        necro.finalizeSpawn(g, g.getCurrentDifficultyAt(necro.blockPosition()), MobSpawnType.EVENT, null, null);
        necro.getPersistentData().putBoolean(TowerManager.TAG_WAVE, true);
        necro.getPersistentData().putInt(TowerManager.TAG_FLOOR, 16);
        g.addFreshEntity(necro);
        team.wave.clear();
        team.wave.add(necro.getUUID());
        team.waveSize = 1;
        necro.setTarget(p);

        // Su IA invoca sola en cuanto ve al jugador (2 s de espera + 1.5 s de hechizo)
        h.runAfterDelay(110, () -> {
            check(h, necro.livingSummons() == 2 && team.waveSize == 3,
                    "el nigromante invoca 2 zombis por su cuenta y cuentan para el piso (" + necro.livingSummons() + ", total " + team.waveSize + ")");
            check(h, !necro.isCasting(), "termino el hechizo");
            int more = necro.performSummon();
            check(h, more == 2 && necro.livingSummons() == 4, "invoca otros 2 (" + more + ")");
            check(h, necro.performSummon() == 0, "no pasa de " + NecromancerZombie.MAX_SUMMONS + " invocados vivos");
            List<Zombie> fresh = necro.getSummons().subList(2, 4).stream().map(id -> (Zombie) g.getEntity(id)).toList();
            check(h, fresh.stream().allMatch(z -> SummonRise.isRising(z) && z.isInvulnerable() && z.isNoAi()),
                    "los nuevos estan saliendo del piso: quietos e invulnerables");
            double floorY = TowerLayout.floorBaseY(16) + 1;
            check(h, fresh.stream().allMatch(z -> z.getY() < floorY - 1.0D), "empiezan enterrados bajo el piso");
            check(h, fresh.stream().allMatch(z -> z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                    .getModifiers().size() > 0), "los invocados se refuerzan con la altura como los demas");
            h.runAfterDelay(SummonRise.RISE_TICKS + 5, () -> {
                check(h, fresh.stream().allMatch(z -> z.isAlive() && !SummonRise.isRising(z) && !z.isInvulnerable() && !z.isNoAi()),
                        "al terminar de salir ya se mueven y se les puede pegar");
                check(h, fresh.stream().allMatch(z -> Math.abs(z.getY() - floorY) < 0.6D),
                        "quedaron parados sobre el piso (" + fresh.get(0).getY() + " vs " + floorY + ")");
                TowerManager.tick(g);
                check(h, !team.cleared, "con el nigromante y sus invocados vivos el piso no se despeja");

                g.getEntitiesOfClass(ItemEntity.class, new AABB(-22, 60, -22, 22, 400, 22)).forEach(Entity::discard);
                List<Zombie> all = necro.getSummons().stream().map(id -> (Zombie) g.getEntity(id)).toList();
                necro.hurt(g.damageSources().playerAttack(p), 1000.0F);
                check(h, all.stream().noneMatch(Zombie::isAlive), "al morir el nigromante sus invocados se deshacen");
                List<ItemEntity> drops = g.getEntitiesOfClass(ItemEntity.class, new AABB(-22, 60, -22, 22, 400, 22), ItemEntity::isAlive);
                int shards = drops.stream().mapToInt(i -> i.getItem().getCount()).sum();
                check(h, shards == 3 && drops.stream().allMatch(i -> i.getItem().is(ModItems.GRIETA_SHARD.get())),
                        "solo caen los 3 pedazos del nigromante; los invocados no sueltan nada (" + shards + ")");
                TowerManager.tick(g);
                check(h, team.cleared, "sin nigromante ni invocados el piso queda despejado");
                killAndRemove(p);
                h.succeed();
            });
        });
    }

    // ------------------------------------------------------------------ corredor y bruto

    private static double attr(Zombie z, net.minecraft.world.entity.ai.attributes.Attribute a) {
        return z.getAttributeValue(a);
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "e_types")
    public static void runnerAndBrute(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        Zombie normal = EntityType.ZOMBIE.create(level);
        RunnerZombie runner = ModEntities.RUNNER_ZOMBIE.get().create(level);
        BruteZombie brute = ModEntities.BRUTE_ZOMBIE.get().create(level);
        var speed = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
        var damage = net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
        var health = net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH;
        var knock = net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE;

        check(h, attr(runner, speed) > attr(normal, speed) * 1.4D, "el corredor es mucho mas rapido (" + attr(runner, speed) + " vs " + attr(normal, speed) + ")");
        check(h, attr(runner, damage) < attr(normal, damage), "el corredor pega menos (" + attr(runner, damage) + " vs " + attr(normal, damage) + ")");
        check(h, attr(brute, speed) < attr(normal, speed), "el bruto es mas lento (" + attr(brute, speed) + ")");
        check(h, attr(brute, health) >= attr(normal, health) * 2.0D, "el bruto tiene mucha mas vida (" + attr(brute, health) + ")");
        check(h, attr(brute, damage) > attr(normal, damage), "el bruto pega mas fuerte (" + attr(brute, damage) + ")");
        check(h, attr(brute, knock) >= 0.8D, "al bruto casi no lo empujan");
        check(h, brute.getBbHeight() > normal.getBbHeight(), "el bruto es mas grande (" + brute.getBbHeight() + ")");

        // Mismo golpe a los dos: el bruto absorbe parte del dano
        net.minecraft.world.entity.player.Player hitter = h.makeMockSurvivalPlayer();
        for (Zombie z : List.of(normal, brute)) {
            z.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            level.addFreshEntity(z);
        }
        float n0 = normal.getHealth(), b0 = brute.getHealth();
        normal.hurt(level.damageSources().playerAttack(hitter), 8.0F);
        brute.invulnerableTime = 0;
        brute.hurt(level.damageSources().playerAttack(hitter), 8.0F);
        float lostN = n0 - normal.getHealth(), lostB = b0 - brute.getHealth();
        check(h, lostB < lostN * 0.7F, "con el mismo golpe el bruto pierde mucho menos vida (" + lostB + " vs " + lostN + ")");

        check(h, ShardDrops.amountFor(runner) == 1, "el corredor suelta 1 pedazo");
        check(h, ShardDrops.amountFor(brute) == 3, "el bruto suelta 3 pedazos");
        normal.discard();
        brute.discard();
        h.succeed();
    }
}
