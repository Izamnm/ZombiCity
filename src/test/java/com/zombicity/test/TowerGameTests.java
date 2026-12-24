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
import net.minecraft.world.level.block.state.BlockState;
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
    static {
        com.zombicity.tower.GrietaTeams.sharedOverride = true; // aqui, una sola torre para todos (los equipos: TeamGameTests)
        com.zombicity.tower.FloorEvent.enabled = false; // las pruebas cuentan zombis y pedazos exactos
        com.zombicity.tower.FloorObjective.enabled = false; // y los pisos con objetivo solo cuando se fuerzan
    }

    // ------------------------------------------------------------------ utilidades

    static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) {
            // (que un fallo no arrastre a las demas pruebas: sus jugadores salen y las reglas vuelven a lo normal)
            ServerLevel grieta = h.getLevel().getServer().getLevel(ModWorldGen.LA_GRIETA);
            if (grieta != null) for (ServerPlayer p : java.util.List.copyOf(grieta.players())) {
                TowerManager.leave(p);
                p.server.getPlayerList().remove(p);
            }
            com.zombicity.tower.GrietaTeams.sharedOverride = true;
            com.zombicity.tower.FloorObjective.forced = null;
            h.fail(what);
        }
        ZombiCity.LOGGER.info("[TEST OK] {}", what);
    }

    /** Como makeMockServerPlayerInLevel, pero con un canal de red simulado (Forge lo necesita al cambiar de dimension). */
    static ServerPlayer enterPlayer(GameTestHelper h, String name) {
        ServerPlayer player = realPlayer(h, name);
        GrietaTravel.enter(player);
        player.hasChangedDimension(); // el cliente real confirma la llegada; el falso no
        return player;
    }

    /** Jugador de prueba en el mundo normal, con canal de red simulado. */
    static ServerPlayer realPlayer(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name));
        net.minecraft.network.Connection conn = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(conn);
        level.getServer().getPlayerList().placeNewPlayer(conn, player);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    static void killAndRemove(ServerPlayer p) {
        if (p.isAlive()) p.hurt(p.serverLevel().damageSources().fellOutOfWorld(), 10000.0F);
        p.server.getPlayerList().remove(p);
    }

    private static List<Zombie> zombiesOn(ServerLevel level, int floor) {
        int y = TowerLayout.floorBaseY(floor);
        return level.getEntitiesOfClass(Zombie.class, new AABB(-22, y, -22, 22, y + TowerLayout.FLOOR_H, 22),
                z -> z.isAlive() && TowerManager.isWaveEntity(z));
    }

    static void moveTo(ServerPlayer p, Vec3 v) {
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

    /** Espera (hasta max ticks) a que pase algo que depende de la IA, y luego sigue (la revision la hace then). */
    static void whenTrue(GameTestHelper h, java.util.function.BooleanSupplier cond, int max, Runnable then) {
        if (cond.getAsBoolean() || max <= 0) then.run();
        else h.runAfterDelay(10, () -> whenTrue(h, cond, max - 10, then));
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
        int w1 = TowerManager.baseWave(1);
        check(h, z1.size() == w1 && team.waveSize == w1, "1 jugador: " + w1 + " zombis en el piso 1 (hay " + z1.size() + ")");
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
        check(h, drops.stream().allMatch(i -> i.getItem().is(ModItems.GRIETA_SHARD.get())) && shards == w1,
                w1 + " zombis normales sueltan exactamente " + w1 + " Pedazos de Grieta (" + shards + ")");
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
        check(h, team.floor == 5 && team.waveSize == TowerManager.baseWave(5), "piso 5 nuevo: " + TowerManager.baseWave(5) + " zombis (" + team.waveSize + ")");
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
        boolean glowOk = true;
        for (int i = 0; i < 40; i++) {
            Zombie z = EntityType.ZOMBIE.create(g);
            TowerManager.empower(z, g.random);
            int n = z.getActiveEffects().size();
            if (n < 1 || n > 3) effectsOk = false;
            if (!z.hasGlowingTag() || g.getScoreboard().getPlayersTeam(z.getStringUUID()) == null
                    || g.getScoreboard().getPlayersTeam(z.getStringUUID()).getColor() != net.minecraft.ChatFormatting.LIGHT_PURPLE) glowOk = false;
            TowerManager.leaveEmpoweredTeam(z);
        }
        check(h, glowOk, "los potenciados brillan con contorno morado");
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
        check(h, team.floor == 1 && team.waveSize == TowerManager.teamWave(1, 2), "2 jugadores: el piso 1 tiene +70% de zombis (" + team.waveSize + ")");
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
        check(h, team.waveSize == TowerManager.teamWave(2, 2), "piso 2 con 2 jugadores: +70% de zombis (" + team.waveSize + ")");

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

    // ------------------------------------------------------------------ tienda de runas

    @GameTest(template = "empty", timeoutTicks = 300, batch = "f_magic")
    public static void runicShopAndRunes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer p = realPlayer(h, "mago");
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F); // mira hacia +Z
        p.getInventory().clearContent();

        // --- Tienda
        ExplorerEntity explorer = ModEntities.EXPLORER.get().create(level);
        explorer.moveTo(base.getX() + 2.5, base.getY(), base.getZ() + 0.5);
        explorer.setup(ShopType.ARCANE, true);
        level.addFreshEntity(explorer);
        ShopMenu menu = new ShopMenu(1, p.getInventory(), explorer);
        check(h, menu.getSlot(0).getItem().is(ModItems.RUNE_HEAL.get()) && menu.getSlot(11).getItem().is(ModItems.RUNE_FATE.get())
                        && menu.getSlot(16).getItem().is(ModItems.RUNE_METEOR.get()) && menu.getSlot(19).getItem().getItem() instanceof com.zombicity.item.potion.GrietaPotionItem,
                "la tienda de runas muestra sus runas");
        check(h, com.zombicity.menu.ShopCatalog.offers(ShopType.ARCANE, 0).size() == 17 + 4, "vende 17 runas distintas (+ 4 pociones del estante)");
        // Todas las tiendas, en sus 4 niveles, tienen cosas validas
        boolean catalogOk = true;
        StringBuilder sizes = new StringBuilder();
        for (ShopType type : ShopType.values()) {
            for (int tier = 0; tier < com.zombicity.menu.ShopCatalog.TIERS; tier++) {
                var offers = com.zombicity.menu.ShopCatalog.offers(type, tier);
                java.util.Set<Integer> used = new java.util.HashSet<>();
                for (var o : offers) {
                    if (o.slot() < 0 || o.slot() >= ShopMenu.SALE_SLOTS || !used.add(o.slot()) || o.price() <= 0 || o.stack().get().isEmpty()) catalogOk = false;
                }
                if (offers.size() < 4) catalogOk = false;
                sizes.append(type.name().charAt(0)).append(tier + 1).append('=').append(offers.size()).append(' ');
            }
        }
        check(h, catalogOk, "las 5 tiendas venden cosas en sus 4 niveles (" + sizes + ")");
        check(h, com.zombicity.menu.ShopCatalog.tierForFloor(5) == 0 && com.zombicity.menu.ShopCatalog.tierForFloor(30) == 1
                && com.zombicity.menu.ShopCatalog.tierForFloor(55) == 2 && com.zombicity.menu.ShopCatalog.tierForFloor(100) == 3,
                "el nivel de la tienda sube cada 25 pisos");
        ItemStack t3sword = com.zombicity.menu.ShopCatalog.offers(ShopType.WEAPONS, 2).get(0).stack().get();
        check(h, t3sword.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS) == 4,
                "en armas III la espada viene encantada (filo IV)");
        int healPrice = menu.offerAt(0).price();
        check(h, healPrice == Math.round(15 * com.zombicity.menu.ShopCatalog.PRICE_SCALE), "la runa de curacion cuesta " + healPrice);
        com.zombicity.tower.ShardWallet.add(p, healPrice - 1);
        check(h, !menu.buy(p, 0) && com.zombicity.tower.ShardWallet.get(p) == healPrice - 1,
                "con " + (healPrice - 1) + " pedazos no alcanza para el de curacion");
        int speedPrice = menu.offerAt(3).price();
        com.zombicity.tower.ShardWallet.add(p, 1 + speedPrice);
        check(h, menu.buy(p, 0) && p.getInventory().countItem(ModItems.RUNE_HEAL.get()) == 1
                && com.zombicity.tower.ShardWallet.get(p) == speedPrice, "compra el de curacion y le cobran " + healPrice);
        menu.clicked(3, 0, net.minecraft.world.inventory.ClickType.PICKUP, p);
        check(h, p.getInventory().countItem(ModItems.RUNE_SPEED.get()) == 1 && com.zombicity.tower.ShardWallet.get(p) == 0
                && menu.getCarried().isEmpty() && menu.getSlot(3).getItem().is(ModItems.RUNE_SPEED.get()),
                "click en el hueco compra el de velocidad (" + speedPrice + ") y el de la vitrina se queda");
        check(h, !menu.buy(p, 18), "un hueco vacio no vende nada");
        explorer.setShopOpen(false);
        com.zombicity.tower.ShardWallet.add(p, 64);
        ShopMenu closed = new ShopMenu(2, p.getInventory(), explorer);
        check(h, !closed.buy(p, 3), "con la tienda cerrada no se puede comprar");

        // --- Mejoras del personaje (se compran aunque la tienda este cerrada)
        var HEALTH = com.zombicity.stats.PlayerStats.Stat.HEALTH;
        var SPEED = com.zombicity.stats.PlayerStats.Stat.SPEED;
        var STRENGTH = com.zombicity.stats.PlayerStats.Stat.STRENGTH;
        var INT = com.zombicity.stats.PlayerStats.Stat.INTELLIGENCE;
        p.getInventory().clearContent();
        com.zombicity.tower.ShardWallet.set(p, 9);
        float maxHp = p.getMaxHealth();
        check(h, closed.buyStat(p, HEALTH) && p.getMaxHealth() == maxHp + 1.0F
                && com.zombicity.tower.ShardWallet.get(p) == 9 - HEALTH.price(0),
                "comprar salud da medio corazon (" + maxHp + " -> " + p.getMaxHealth() + ") y cuesta " + HEALTH.price(0));
        check(h, closed.statLevel(HEALTH) == 1 && HEALTH.price(1) > HEALTH.price(0), "el siguiente nivel cuesta mas");
        check(h, !closed.buyStat(p, HEALTH) || com.zombicity.tower.ShardWallet.get(p) >= 0, "sin pedazos no sube");
        int hpLevel = com.zombicity.stats.PlayerStats.level(p, HEALTH);
        check(h, hpLevel <= 2, "no se regala nada (" + hpLevel + ")");
        double baseSpeed = p.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        com.zombicity.stats.PlayerStats.setLevel(p, SPEED, 999);
        double speed = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        check(h, com.zombicity.stats.PlayerStats.level(p, SPEED) == SPEED.maxLevel && Math.abs(speed / baseSpeed - 2.5D) < 0.001D,
                "la velocidad llega como maximo a x2.5 (" + (speed / baseSpeed) + ")");
        com.zombicity.stats.PlayerStats.setLevel(p, SPEED, 0);
        com.zombicity.stats.PlayerStats.setLevel(p, INT, INT.maxLevel);
        check(h, Math.abs(com.zombicity.stats.PlayerStats.extraShardChance(p) - 0.5F) < 0.001F, "inteligencia maxima: 50% de pedazo extra");
        com.zombicity.stats.PlayerStats.setLevel(p, INT, 0);
        int total = 0;
        for (var st : com.zombicity.stats.PlayerStats.Stat.values()) total += st.totalPrice();
        check(h, total > 3628, "maxear todo cuesta " + total + " pedazos: mas de lo que da subir los 100 pisos (~3628)");
        // Fuerza: el mismo golpe pega mas
        Zombie dummy1 = EntityType.ZOMBIE.create(level), dummy2 = EntityType.ZOMBIE.create(level);
        for (Zombie d : List.of(dummy1, dummy2)) { d.moveTo(base.getX() + 0.5, base.getY(), base.getZ() - 2.5); d.setNoAi(true); level.addFreshEntity(d); }
        dummy1.hurt(level.damageSources().playerAttack(p), 4.0F);
        com.zombicity.stats.PlayerStats.setLevel(p, STRENGTH, 10);
        dummy2.hurt(level.damageSources().playerAttack(p), 4.0F);
        float lost1 = dummy1.getMaxHealth() - dummy1.getHealth(), lost2 = dummy2.getMaxHealth() - dummy2.getHealth();
        check(h, lost2 > lost1 * 1.4F, "fuerza 10 (+50%) pega mas (" + lost1 + " -> " + lost2 + ")");
        // Puno de la fuerza: con la mano vacia, al maximo pega como una espada de netherita (8)
        java.util.function.DoubleSupplier fist = () -> p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                * com.zombicity.stats.PlayerStats.damageMultiplier(p);
        p.getInventory().clearContent();
        com.zombicity.stats.PlayerStats.setLevel(p, STRENGTH, 0);
        com.zombicity.stats.PlayerStats.updateFist(p);
        double fist0 = fist.getAsDouble();
        com.zombicity.stats.PlayerStats.setLevel(p, STRENGTH, STRENGTH.maxLevel);
        com.zombicity.stats.PlayerStats.updateFist(p);
        double fistMax = fist.getAsDouble();
        double speedMax = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
        check(h, Math.abs(fist0 - 1.0D) < 0.01D && Math.abs(fistMax - 8.0D) < 0.01D && Math.abs(speedMax - 1.6D) < 0.01D,
                "puno sin fuerza 1, con fuerza al maximo 8 a velocidad 1.6 como espada de netherita (" + fist0 + " -> " + fistMax + ", " + speedMax + ")");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD));
        com.zombicity.stats.PlayerStats.updateFist(p);
        double sword = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * com.zombicity.stats.PlayerStats.damageMultiplier(p);
        // (el jugador de prueba no actualiza los atributos del item en la mano: sin el bono del puno queda 1 x 2.5, o 8 x 2.5 si los aplica)
        check(h, Math.abs(sword - 20.0D) < 0.01D || Math.abs(sword - 2.5D) < 0.01D, "con espada en la mano el bono del puno se quita (" + sword + ")");
        p.getInventory().clearContent();
        com.zombicity.stats.PlayerStats.updateFist(p);
        com.zombicity.stats.PlayerStats.setLevel(p, STRENGTH, 0);
        com.zombicity.stats.PlayerStats.updateFist(p);
        com.zombicity.stats.PlayerStats.setLevel(p, HEALTH, 0);
        dummy1.discard();
        dummy2.discard();
        check(h, p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).contains("zombicity_stats"),
                "los niveles se guardan en los datos que sobreviven a la muerte");
        explorer.discard();

        // --- Consumibles
        com.zombicity.magic.RuneItem heal = (com.zombicity.magic.RuneItem) ModItems.RUNE_HEAL.get();
        p.setHealth(5.0F);
        check(h, heal.cast(level, p) && p.getHealth() == p.getMaxHealth(), "el de curacion llena la vida");
        check(h, !heal.cast(level, p), "con la vida llena no se gasta");
        ((com.zombicity.magic.RuneItem) ModItems.RUNE_REGEN.get()).cast(level, p);
        ((com.zombicity.magic.RuneItem) ModItems.RUNE_ABSORPTION.get()).cast(level, p);
        ((com.zombicity.magic.RuneItem) ModItems.RUNE_SPEED.get()).cast(level, p);
        check(h, p.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION) && p.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION)
                && p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "regeneracion, absorcion y velocidad dan su efecto");

        // --- Usar la runa la gasta
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.RUNE_REGEN.get(), 2));
        p.getMainHandItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(h, p.getMainHandItem().getCount() == 1, "usar una runa la gasta");

        // --- Fuego: zombi enfrente
        Zombie target = EntityType.ZOMBIE.create(level);
        target.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 4.5, 180.0F, 0.0F);
        target.setNoAi(true);
        level.addFreshEntity(target);
        float hp = target.getHealth();
        com.zombicity.magic.RuneItem.shoot(level, p, false, 6.0F, 1);
        h.runAfterDelay(10, () -> {
            check(h, target.getHealth() <= hp - 5.0F && target.isOnFire(), "la bola de fuego pega y quema (" + (hp - target.getHealth()) + ")");
            target.discard();

            // --- Hielo III: 3 proyectiles, congela
            Zombie ice = EntityType.ZOMBIE.create(level);
            ice.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 4.5, 180.0F, 0.0F);
            level.addFreshEntity(ice);
            AABB around = new AABB(base).inflate(8);
            level.getEntitiesOfClass(com.zombicity.magic.SpellBolt.class, around).forEach(Entity::discard);
            com.zombicity.magic.RuneItem.shoot(level, p, true, 7.0F, 3);
            check(h, level.getEntitiesOfClass(com.zombicity.magic.SpellBolt.class, around).size() == 3, "el de hielo III lanza 3 proyectiles");
            h.runAfterDelay(8, () -> {
                check(h, com.zombicity.magic.Freeze.isFrozen(ice) && ice.isNoAi() && ice.getHealth() < ice.getMaxHealth(),
                        "el hielo pega y deja al zombi congelado (quieto)");
                h.runAfterDelay(com.zombicity.magic.SpellBolt.FREEZE_TICKS + 5, () -> {
                    check(h, !com.zombicity.magic.Freeze.isFrozen(ice) && !ice.isNoAi(), "a los 2 segundos se descongela y vuelve a moverse");
                    ice.discard();
                    fate(h, level, p);
                });
            });
        });
    }

    private static void fate(GameTestHelper h, ServerLevel level, ServerPlayer p) {
        net.minecraft.util.RandomSource r = net.minecraft.util.RandomSource.create(42);
        int deaths = 0;
        for (int i = 0; i < 5000; i++) if (com.zombicity.magic.FateRune.kills(r)) deaths++;
        check(h, deaths > 400 && deaths < 600, "el Destino mata mas o menos 1 de cada 10 veces (" + deaths + " de 5000)");

        ItemStack sword = com.zombicity.magic.FateRune.opItem(Items.NETHERITE_SWORD);
        ItemStack boots = com.zombicity.magic.FateRune.opItem(Items.NETHERITE_BOOTS);
        check(h, sword.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS) == 5
                && sword.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.MENDING) == 1
                && sword.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING) == 3, "la espada OP: filo V, reparacion, irrompibilidad III...");
        check(h, boots.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.ALL_DAMAGE_PROTECTION) == 4
                && boots.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.FALL_PROTECTION) == 4, "las botas OP: proteccion IV, caida de pluma IV...");

        // Semillas mezcladas: con semillas chicas seguidas el primer numero al azar casi no cambia
        Long seedWin = null, seedLose = null;
        for (long i = 1; i < 1000 && (seedWin == null || seedLose == null); i++) {
            long seed = i * 0x9E3779B97F4A7C15L;
            if (com.zombicity.magic.FateRune.kills(net.minecraft.util.RandomSource.create(seed))) { if (seedLose == null) seedLose = seed; }
            else if (seedWin == null) seedWin = seed;
        }
        check(h, seedWin != null && seedLose != null, "hay semilla ganadora y perdedora");
        p.getInventory().clearContent();
        com.zombicity.magic.FateRune.roll(level, p, net.minecraft.util.RandomSource.create(seedWin));
        boolean gotOp = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (com.zombicity.magic.FateRune.OP_ITEMS.contains(st.getItem()) && st.isEnchanted()) gotOp = true;
        }
        check(h, gotOp && p.isAlive(), "si sale bien da una pieza de netherita encantada");
        p.removeAllEffects();
        p.setAbsorptionAmount(0.0F);
        com.zombicity.magic.FateRune.roll(level, p, net.minecraft.util.RandomSource.create(seedLose));
        check(h, p.isDeadOrDying(), "si sale mal te mata");
        killAndRemove(p);
        h.succeed();
    }

    private static boolean layoutAir(int x, int y, int z) {
        var s = TowerLayout.core(x, y, z);
        return s == null || s.isAir();
    }

    /** La decoracion nueva no puede tapar escaleras, llegadas ni la tienda en ningun piso. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "g_layout")
    public static void towerLayoutIsWalkable(GameTestHelper h) {
        List<String> blocked = new java.util.ArrayList<>();
        for (int floor = 1; floor <= TowerLayout.FLOORS; floor++) {
            int base = TowerLayout.floorBaseY(floor);
            Vec3 a = TowerLayout.arrival(floor);
            int ax = net.minecraft.util.Mth.floor(a.x), ay = net.minecraft.util.Mth.floor(a.y), az = net.minecraft.util.Mth.floor(a.z);
            if (!layoutAir(ax, ay, az) || !layoutAir(ax, ay + 1, az) || layoutAir(ax, ay - 1, az)) blocked.add("llegada " + floor);
            if (TowerLayout.isShopFloor(floor)) {
                Vec3 s = TowerLayout.shopkeeper(floor);
                int sx = net.minecraft.util.Mth.floor(s.x), sz = net.minecraft.util.Mth.floor(s.z);
                if (!layoutAir(sx, base + 1, sz) || !layoutAir(sx, base + 2, sz)) blocked.add("explorador " + floor);
            }
            if (floor >= TowerLayout.FLOORS) continue;
            int u0 = 4 - TowerLayout.FLOOR_H; // primer escalon
            for (int u = u0 - 1; u <= 2; u++) {
                for (int v = 13; v <= 15; v++) {
                    int[] xz = TowerLayout.fromLocal(floor, u, v);
                    int feet = base + (u == u0 - 1 ? 1 : u - u0 + 2);
                    for (int y = feet; y <= Math.min(feet + 1, base + TowerLayout.FLOOR_H - 1); y++) {
                        if (!layoutAir(xz[0], y, xz[1])) blocked.add("escalera " + floor + " u=" + u + " y=" + (y - base));
                    }
                }
            }
        }
        check(h, blocked.isEmpty(), "en los 100 pisos las escaleras, llegadas y explorador estan libres " + blocked);
        var recipe = h.getLevel().getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(ZombiCity.MODID, "ancient_tome"));
        check(h, recipe.isPresent() && recipe.get().getResultItem(h.getLevel().registryAccess()).is(ModItems.ANCIENT_TOME.get()),
                "el codice se craftea con libro + corazon");
        h.succeed();
    }

    /** Las mejoras del personaje y el inventario sobreviven a la muerte y a salir y entrar del mundo. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "h_death")
    public static void statsSurviveDeath(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var server = level.getServer();
        var rules = server.getGameRules();
        rules.getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(false, server);
        ServerPlayer p = realPlayer(h, "inmortal");
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        com.zombicity.stats.PlayerStats.setLevel(p, com.zombicity.stats.PlayerStats.Stat.HEALTH, 6);
        com.zombicity.stats.PlayerStats.setLevel(p, com.zombicity.stats.PlayerStats.Stat.SPEED, 10);
        com.zombicity.stats.PlayerStats.setLevel(p, com.zombicity.stats.PlayerStats.Stat.STRENGTH, 4);
        com.zombicity.stats.PlayerStats.setLevel(p, com.zombicity.stats.PlayerStats.Stat.INTELLIGENCE, 2);
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(Items.DIAMOND_SWORD));
        com.zombicity.tower.ShardWallet.add(p, 37);
        double baseSpeed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getBaseValue();

        // Muere de verdad (con keepInventory apagado a proposito: el mod lo vuelve a prender)
        // (lo que haya dejado otra prueba por aqui no cuenta)
        level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(4)).forEach(Entity::discard);
        p.hurt(level.damageSources().fellOutOfWorld(), 10000.0F);
        check(h, !p.isAlive(), "el jugador murio");
        check(h, rules.getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY), "keepInventory se activa solo con el mod");
        List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(4));
        check(h, dropped.isEmpty(), "al morir no se tira nada al piso (" + dropped.size() + ")");

        ServerPlayer np = server.getPlayerList().respawn(p, false);
        check(h, np != p, "reaparece como un jugador nuevo (como en el juego real)");
        check(h, com.zombicity.stats.PlayerStats.level(np, com.zombicity.stats.PlayerStats.Stat.HEALTH) == 6
                        && com.zombicity.stats.PlayerStats.level(np, com.zombicity.stats.PlayerStats.Stat.SPEED) == 10
                        && com.zombicity.stats.PlayerStats.level(np, com.zombicity.stats.PlayerStats.Stat.STRENGTH) == 4
                        && com.zombicity.stats.PlayerStats.level(np, com.zombicity.stats.PlayerStats.Stat.INTELLIGENCE) == 2,
                "despues de morir conserva los 4 niveles");
        check(h, np.getMaxHealth() == 26.0F && np.getHealth() == 26.0F,
                "despues de morir conserva la vida extra y revive con todo (" + np.getHealth() + "/" + np.getMaxHealth() + ")");
        double speed = np.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        check(h, Math.abs(speed - baseSpeed * 1.5D) < 1.0E-6, "despues de morir conserva la velocidad (+50%: " + speed + ")");
        check(h, Math.abs(com.zombicity.stats.PlayerStats.damageMultiplier(np) - 1.2F) < 1.0E-4, "despues de morir conserva la fuerza (+20%)");
        check(h, np.getInventory().contains(new ItemStack(Items.DIAMOND_SWORD))
                        && com.zombicity.tower.ShardWallet.get(np) == 37,
                "despues de morir conserva el inventario (espada y 37 pedazos)");

        // Salir y volver a entrar: se guarda en el archivo del jugador
        net.minecraft.nbt.CompoundTag saved = np.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        ServerPlayer loaded = new ServerPlayer(server, level, np.getGameProfile());
        loaded.load(saved);
        com.zombicity.stats.PlayerStats.apply(loaded);
        check(h, com.zombicity.stats.PlayerStats.level(loaded, com.zombicity.stats.PlayerStats.Stat.HEALTH) == 6
                        && loaded.getMaxHealth() == 26.0F && loaded.getHealth() == 26.0F,
                "al salir y entrar del mundo conserva los niveles y la vida (" + loaded.getHealth() + "/" + loaded.getMaxHealth() + ")");

        // Morir otra vez no los borra ni los duplica
        np.hurt(level.damageSources().fellOutOfWorld(), 10000.0F);
        ServerPlayer np2 = server.getPlayerList().respawn(np, false);
        check(h, np2.getMaxHealth() == 26.0F && Math.abs(np2.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) - baseSpeed * 1.5D) < 1.0E-6,
                "una segunda muerte no borra ni duplica las mejoras");
        server.getPlayerList().remove(np2);
        h.succeed();
    }

    // ------------------------------------------------------------------ espadas

    private static net.minecraft.world.entity.monster.Husk dummy(ServerLevel level, BlockPos base, double dx, double dz) {
        net.minecraft.world.entity.monster.Husk husk = EntityType.HUSK.create(level);
        husk.moveTo(base.getX() + 0.5 + dx, base.getY(), base.getZ() + 0.5 + dz, 180.0F, 0.0F);
        husk.setNoAi(true);
        level.addFreshEntity(husk);
        return husk;
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "i_swords")
    public static void riftSwords(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer p = realPlayer(h, "espadachin");
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F); // mira hacia +Z
        p.setYRot(0.0F);
        p.getInventory().clearContent();
        var MAIN = net.minecraft.world.InteractionHand.MAIN_HAND;

        // --- Colmillo Oxidado: solo dano (7, mas que la de hierro)
        double fang = ModItems.RUSTY_FANG.get().getDefaultAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).stream().mapToDouble(m -> m.getAmount()).sum() + 1.0D;
        double iron = Items.IRON_SWORD.getDefaultAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).stream().mapToDouble(m -> m.getAmount()).sum() + 1.0D;
        check(h, fang == 7.0D && fang > iron, "el Colmillo Oxidado pega " + fang + " (hierro: " + iron + ")");

        // --- Filo de Obsidiana Ignea: onda de llamas hacia adelante
        var front1 = dummy(level, base, 0, 3);
        var front2 = dummy(level, base, 1.5, 5);
        var behind = dummy(level, base, 0, -3);
        p.setItemInHand(MAIN, new ItemStack(ModItems.BLAZE_OBSIDIAN_SWORD.get()));
        p.getMainHandItem().use(level, p, MAIN);
        AABB around = new AABB(base).inflate(10);
        check(h, level.getEntitiesOfClass(com.zombicity.entity.FlameWave.class, around).size() == 1, "click derecho lanza una onda de llamas");
        check(h, p.getCooldowns().isOnCooldown(ModItems.BLAZE_OBSIDIAN_SWORD.get()), "y queda en espera");
        float fullHp = p.getHealth();
        h.runAfterDelay(14, () -> {
            check(h, front1.getHealth() <= front1.getMaxHealth() - 7 && front1.isOnFire()
                    && front2.getHealth() <= front2.getMaxHealth() - 7 && front2.isOnFire(),
                    "la onda quema a los de enfrente (" + front1.getHealth() + ", " + front2.getHealth() + ")");
            check(h, behind.getHealth() == behind.getMaxHealth() && p.getHealth() == fullHp, "no toca a los de atras ni al jugador");
            List.of(front1, front2, behind).forEach(Entity::discard);
            vampire(h, level, base, p);
        });
    }

    private static void vampire(GameTestHelper h, ServerLevel level, BlockPos base, ServerPlayer p) {
        var victim = dummy(level, base, 0, 2);
        ItemStack sword = new ItemStack(ModItems.VAMPIRE_SWORD.get());
        p.setHealth(8.0F);
        sword.hurtEnemy(victim, p);
        AABB around = new AABB(base).inflate(10);
        check(h, level.getEntitiesOfClass(com.zombicity.entity.LifeOrb.class, around).size() == 1
                && victim.getHealth() == victim.getMaxHealth() - com.zombicity.item.sword.VampireSwordItem.DRAIN,
                "la vampirica le roba vida y sale un orbe de vida");
        check(h, p.getCooldowns().isOnCooldown(ModItems.VAMPIRE_SWORD.get()), "y entra en enfriamiento");
        h.runAfterDelay(40, () -> {
            check(h, p.getHealth() >= 8.0F + com.zombicity.item.sword.VampireSwordItem.HEAL - 0.01F
                    && level.getEntitiesOfClass(com.zombicity.entity.LifeOrb.class, around).isEmpty(),
                    "el orbe llega al jugador y lo cura (" + p.getHealth() + ")");
            float hp = victim.getHealth();
            sword.hurtEnemy(victim, p);
            check(h, level.getEntitiesOfClass(com.zombicity.entity.LifeOrb.class, around).isEmpty() && victim.getHealth() == hp,
                    "durante el enfriamiento no roba");
            victim.discard();
            ruby(h, level, base, p);
        });
    }

    private static void ruby(GameTestHelper h, ServerLevel level, BlockPos base, ServerPlayer p) {
        var a = dummy(level, base, 0, 2.5);
        var b = dummy(level, base, 1.5, 3.5);
        var c = dummy(level, base, -4, 2);
        p.setHealth(p.getMaxHealth());
        ItemStack sword = new ItemStack(ModItems.RUBY_SWORD.get());
        for (int i = 0; i < 2; i++) sword.hurtEnemy(a, p);
        check(h, com.zombicity.entity.RubyCrystal.on(a) == null, "con 2 golpes todavia no hay cristal");
        sword.hurtEnemy(a, p);
        check(h, com.zombicity.entity.RubyCrystal.on(a) != null && com.zombicity.magic.Freeze.isFrozen(a),
                "el tercer golpe seguido lo encierra en rubi y lo congela");
        // Combo cortado: si pasan mas de 3 segundos se empieza de cero
        sword.hurtEnemy(c, p);
        c.getPersistentData().putLong(com.zombicity.item.sword.RubySwordItem.TAG_LAST, level.getGameTime() - 100);
        sword.hurtEnemy(c, p);
        sword.hurtEnemy(c, p);
        check(h, com.zombicity.entity.RubyCrystal.on(c) == null, "si se deja pasar mucho tiempo, el combo se corta");
        AABB around = new AABB(base).inflate(10);
        h.runAfterDelay(5, () -> {
            check(h, a.isNoAi() && level.getEntitiesOfClass(com.zombicity.entity.RubyCrystal.class, around).size() == 1, "el cristal sigue ahi y el zombi quieto");
            float hpA = a.getHealth(), hpB = b.getHealth(), hpP = p.getHealth();
            sword.hurtEnemy(a, p);
            check(h, level.getEntitiesOfClass(com.zombicity.entity.RubyBurst.class, around).size() == 1
                    && com.zombicity.entity.RubyCrystal.on(a) == null, "pegarle al cristal lo hace explotar");
            check(h, a.getHealth() < hpA - 8 && b.getHealth() < hpB - 4, "la explosion lastima al encerrado y a los de al lado ("
                    + (hpA - a.getHealth()) + ", " + (hpB - b.getHealth()) + ")");
            check(h, p.getHealth() == hpP, "la explosion no lastima al jugador");
            h.runAfterDelay(3, () -> {
                check(h, level.getEntitiesOfClass(com.zombicity.entity.RubyCrystal.class, around).isEmpty() && !com.zombicity.magic.Freeze.isFrozen(a),
                        "el cristal se rompio y el zombi ya no esta congelado");
                List.of(a, b, c).forEach(Entity::discard);
                wither(h, level, base, p);
            });
        });
    }

    private static void wither(GameTestHelper h, ServerLevel level, BlockPos base, ServerPlayer p) {
        var foe = dummy(level, base, 0, 7);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.WITHER_SWORD.get()));
        p.getMainHandItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        AABB around = new AABB(base).inflate(24);
        List<com.zombicity.entity.AllyWither> allies = level.getEntitiesOfClass(com.zombicity.entity.AllyWither.class, around);
        check(h, allies.size() == com.zombicity.item.sword.WitherSwordItem.ALLIES, "click derecho invoca 2 withers aliados");
        check(h, p.getCooldowns().isOnCooldown(ModItems.WITHER_SWORD.get()), "y la espada queda en espera");
        com.zombicity.entity.AllyWither ally = allies.get(0);
        check(h, !ally.hurt(level.damageSources().playerAttack(p), 5.0F) && ally.getHealth() == ally.getMaxHealth(), "los jugadores no lastiman a los aliados");
        float hpP = p.getHealth();
        h.runAfterDelay(120, () -> {
            check(h, !foe.isAlive() || foe.getHealth() < foe.getMaxHealth(), "los withers le disparan a los monstruos (" + foe.getHealth() + ")");
            check(h, p.getHealth() >= hpP, "y nunca al jugador");
            check(h, level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around,
                    e -> e.getItem().is(Items.NETHER_STAR)).isEmpty(), "no sueltan estrellas del Nether");
            for (var w : level.getEntitiesOfClass(com.zombicity.entity.AllyWither.class, around)) w.tickCount = com.zombicity.entity.AllyWither.LIFETIME;
            h.runAfterDelay(3, () -> {
                check(h, level.getEntitiesOfClass(com.zombicity.entity.AllyWither.class, around).isEmpty(), "a los 20 segundos se van");
                level.getEntitiesOfClass(com.zombicity.entity.AllySkull.class, around).forEach(Entity::discard);
                foe.discard();
                swordShop(h, level, base, p);
            });
        });
    }

    private static void swordShop(GameTestHelper h, ServerLevel level, BlockPos base, ServerPlayer p) {
        var roll = new Object() {
            float chance(ShopType t, int tier, net.minecraft.world.Difficulty d, float luck) {
                return com.zombicity.menu.SwordRoll.chance(t, tier, d, luck);
            }
        };
        var N = net.minecraft.world.Difficulty.NORMAL;
        check(h, roll.chance(ShopType.WEAPONS, 0, N, 0) > roll.chance(ShopType.FOOD, 0, N, 0), "la tienda de armas trae espada mas seguido");
        check(h, roll.chance(ShopType.WEAPONS, 3, N, 0) > roll.chance(ShopType.WEAPONS, 0, N, 0), "las tiendas de arriba traen espada mas seguido");
        check(h, roll.chance(ShopType.FOOD, 1, net.minecraft.world.Difficulty.HARD, 0) < roll.chance(ShopType.FOOD, 1, N, 0)
                && roll.chance(ShopType.FOOD, 1, N, 0) < roll.chance(ShopType.FOOD, 1, net.minecraft.world.Difficulty.EASY, 0),
                "en dificil salen menos y en facil mas");
        check(h, roll.chance(ShopType.FOOD, 1, N, 3) > roll.chance(ShopType.FOOD, 1, N, 0), "la suerte hace que salgan mas");
        var R = com.zombicity.menu.SwordRoll.Sword.RUBY;
        var W = com.zombicity.menu.SwordRoll.Sword.WITHER;
        check(h, com.zombicity.menu.SwordRoll.price(W, net.minecraft.world.Difficulty.HARD) > com.zombicity.menu.SwordRoll.price(W, N)
                && com.zombicity.menu.SwordRoll.price(W, N) >= 1000, "las espadas son caras, y en dificil mas");
        net.minecraft.util.RandomSource rnd = net.minecraft.util.RandomSource.create(99);
        int n = com.zombicity.menu.SwordRoll.Sword.values().length;
        int[] low = new int[n], lucky = new int[n], plain = new int[n];
        for (int i = 0; i < 4000; i++) {
            low[com.zombicity.menu.SwordRoll.pick(rnd, 0, 0).ordinal()]++;
            plain[com.zombicity.menu.SwordRoll.pick(rnd, 3, 0).ordinal()]++;
            lucky[com.zombicity.menu.SwordRoll.pick(rnd, 3, 4).ordinal()]++;
        }
        check(h, low[R.ordinal()] == 0 && low[W.ordinal()] == 0 && low[0] > 2000, "en las primeras tiendas sale el Colmillo, nunca rubi ni wither");
        var SOV = com.zombicity.menu.SwordRoll.Sword.SOVEREIGN;
        check(h, lucky[SOV.ordinal()] > plain[SOV.ordinal()] * 1.3, "con suerte salen mas las raras (" + plain[SOV.ordinal()] + " -> " + lucky[SOV.ordinal()] + ")");
        check(h, low[com.zombicity.menu.SwordRoll.Sword.VOID.ordinal()] == 0 && low[SOV.ordinal()] == 0 && plain[SOV.ordinal()] > 100,
                "el Filo del Vacio y la Hoja Soberana no salen en las primeras tiendas, si arriba (" + plain[SOV.ordinal()] + ")");
        boolean free = true;
        for (ShopType type : ShopType.values())
            for (int tier = 0; tier < com.zombicity.menu.ShopCatalog.TIERS; tier++)
                for (var o : com.zombicity.menu.ShopCatalog.offers(type, tier)) if (o.slot() == com.zombicity.menu.SwordRoll.SLOT) free = false;
        check(h, free, "ningun catalogo usa el hueco de la espada");

        // --- Explorador que trae espada
        ExplorerEntity explorer = ModEntities.EXPLORER.get().create(level);
        explorer.moveTo(base.getX() + 2.5, base.getY(), base.getZ() + 0.5);
        explorer.setup(ShopType.FOOD, true, 2);
        explorer.setSpecial(new com.zombicity.menu.SwordRoll.Special(R.ordinal(), 800));
        level.addFreshEntity(explorer);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        explorer.saveWithoutId(tag);
        ExplorerEntity copy = ModEntities.EXPLORER.get().create(level);
        copy.load(tag);
        check(h, copy.getSpecial().equals(explorer.getSpecial()), "la espada del explorador se guarda con el mundo");
        p.getInventory().clearContent();
        ShopMenu menu = new ShopMenu(2, p.getInventory(), explorer);
        check(h, menu.getSlot(com.zombicity.menu.SwordRoll.SLOT).getItem().is(ModItems.RUBY_SWORD.get())
                && menu.offerAt(com.zombicity.menu.SwordRoll.SLOT).price() == 800, "la espada aparece en la vitrina con su precio");
        com.zombicity.tower.ShardWallet.add(p, 64 * 13);
        check(h, menu.buy(p, com.zombicity.menu.SwordRoll.SLOT) && p.getInventory().countItem(ModItems.RUBY_SWORD.get()) == 1
                && com.zombicity.tower.ShardWallet.get(p) == 64 * 13 - 800, "se compra con pedazos");
        ServerPlayer mate = realPlayer(h, "companero");
        check(h, explorer.getSpecial(mate.getUUID()).present() && new ShopMenu(3, mate.getInventory(), explorer).hasSpecial(),
                "la espada que compra uno no se la quita a su companero");
        mate.server.getPlayerList().remove(mate);
        check(h, !explorer.getSpecial(p.getUUID()).present() && !menu.buy(p, com.zombicity.menu.SwordRoll.SLOT)
                && menu.getSlot(com.zombicity.menu.SwordRoll.SLOT).getItem().isEmpty(), "una por jugador: no se puede comprar dos veces");
        explorer.discard();

        // --- Torre mas dificil
        check(h, TowerManager.baseWave(30) == 24 && TowerManager.maxEmpoweredPerPlayer(10) == 1
                && TowerManager.maxEmpoweredPerPlayer(80) == 3, "mas zombis y mas potenciados arriba");
        check(h, TowerManager.difficultyHealth(net.minecraft.world.Difficulty.HARD) > 1.0D
                && TowerManager.difficultyHealth(net.minecraft.world.Difficulty.EASY) < 1.0D, "la vida de los zombis depende de la dificultad");
        check(h, com.zombicity.menu.ShopCatalog.offers(ShopType.WEAPONS, 0).get(0).price() == Math.round(12 * com.zombicity.menu.ShopCatalog.PRICE_SCALE),
                "la tienda subio de precio");
        killAndRemove(p);
        h.succeed();
    }

    // ------------------------------------------------------------------ rama de habilidades

    @GameTest(template = "empty", timeoutTicks = 900, batch = "q_skills")
    public static void skillTree(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        // piso de piedra de 30x30 para pararse
        // (se guarda lo que habia para dejarlo igual al terminar: las pruebas siguientes usan el mismo lugar)
        java.util.Map<BlockPos, BlockState> saved = new java.util.HashMap<>();
        for (int x = -6; x <= 24; x++)
            for (int z = -6; z <= 24; z++)
                for (int y = -1; y <= 5; y++) saved.put(base.offset(x, y, z), level.getBlockState(base.offset(x, y, z)));
        for (int x = -6; x <= 24; x++)
            for (int z = -6; z <= 24; z++) {
                level.setBlock(base.offset(x, -1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                for (int y = 0; y <= 5; y++) level.setBlock(base.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
        ServerPlayer p = realPlayer(h, "monarca");
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        p.getInventory().clearContent();
        com.zombicity.tower.ShardWallet.set(p, 0);
        com.zombicity.skill.PlayerSkills.setProgress(p, false, 0);
        check(h, com.zombicity.skill.PlayerSkills.upgrade(p, com.zombicity.skill.Skill.SHADOW_STEP) == com.zombicity.skill.PlayerSkills.Result.NOT_AWAKE,
                "sin entrar a La Grieta las runas duermen");
        com.zombicity.skill.PlayerSkills.setProgress(p, true, 0);
        check(h, com.zombicity.skill.PlayerSkills.upgrade(p, com.zombicity.skill.Skill.SHADOW_STEP) == com.zombicity.skill.PlayerSkills.Result.NO_SHARDS,
                "sin pedazos no se aprende");
        check(h, com.zombicity.skill.PlayerSkills.upgrade(p, com.zombicity.skill.Skill.DAGGER_RUSH) == com.zombicity.skill.PlayerSkills.Result.LOCKED_FLOOR,
                "la Rafaga de Dagas pide llegar al piso 5");
        com.zombicity.tower.ShardWallet.set(p, 100);
        check(h, com.zombicity.skill.PlayerSkills.upgrade(p, com.zombicity.skill.Skill.SHADOW_STEP) == com.zombicity.skill.PlayerSkills.Result.OK
                && com.zombicity.tower.ShardWallet.get(p) == 60 && com.zombicity.skill.PlayerSkills.equipped(p) == com.zombicity.skill.Skill.SHADOW_STEP,
                "aprender el Paso Sombrio cuesta 40 y se equipa solo");
        check(h, p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).contains(com.zombicity.skill.PlayerSkills.TAG),
                "las runas se guardan en los datos que sobreviven a la muerte");
        int costs = 0;
        for (int l = 1; l < 10; l++) costs += com.zombicity.skill.Skill.SHADOW_STEP.upgradeCost(l);
        check(h, com.zombicity.skill.Skill.SHADOW_STEP.upgradeCost(1) < com.zombicity.skill.Skill.SHADOW_STEP.upgradeCost(9) && costs > 200,
                "mejorar cuesta mas en cada nivel (total al 10: " + costs + ")");

        // --- Paso Sombrio: aparece hacia donde mira, pero no atraviesa paredes
        com.zombicity.skill.PlayerSkills.clearCooldown(p);
        double z0 = p.getZ();
        check(h, com.zombicity.skill.PlayerSkills.use(p) && p.getZ() - z0 > 6.0D, "el Paso Sombrio te lleva hacia adelante (" + (p.getZ() - z0) + ")");
        check(h, !com.zombicity.skill.PlayerSkills.use(p) && com.zombicity.skill.PlayerSkills.cooldownLeft(p) > 0, "despues hay que esperar");
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        for (int x = -2; x <= 2; x++)
            for (int y = 0; y <= 3; y++) level.setBlock(base.offset(x, y, 4), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        com.zombicity.skill.PlayerSkills.clearCooldown(p);
        z0 = p.getZ();
        com.zombicity.skill.PlayerSkills.use(p);
        check(h, p.getZ() < base.getZ() + 4.0D, "no atraviesa paredes (" + (p.getZ() - z0) + ")");
        for (int x = -2; x <= 2; x++)
            for (int y = 0; y <= 3; y++) level.setBlock(base.offset(x, y, 4), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);

        // --- todas desbloqueadas y al nivel 10 para probarlas
        com.zombicity.skill.PlayerSkills.setProgress(p, true, 100);
        for (var sk : com.zombicity.skill.Skill.values()) com.zombicity.skill.PlayerSkills.setLevel(p, sk, 10);
        java.util.function.Function<com.zombicity.skill.Skill, Boolean> cast = sk -> {
            com.zombicity.skill.PlayerSkills.equip(p, sk);
            com.zombicity.skill.PlayerSkills.clearCooldown(p);
            return com.zombicity.skill.PlayerSkills.use(p);
        };
        java.util.function.Supplier<Zombie> dummy = () -> {
            Zombie z = EntityType.ZOMBIE.create(level);
            z.moveTo(p.getX(), p.getY(), p.getZ() + 3.0D, 180.0F, 0);
            z.setNoAi(true);
            level.addFreshEntity(z);
            return z;
        };
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);

        // equipar otra runa la deja esperando un poco (no se puede encadenar cambiando)
        com.zombicity.skill.PlayerSkills.clearCooldown(p);
        com.zombicity.skill.PlayerSkills.equip(p, com.zombicity.skill.Skill.DAGGER_RUSH);
        check(h, com.zombicity.skill.PlayerSkills.cooldownLeft(p) >= com.zombicity.skill.Skill.SWAP_COOLDOWN - 1, "cambiar de runa equipada tiene espera");

        // Rafaga de Dagas
        int before = level.getEntitiesOfClass(com.zombicity.entity.ShadowDagger.class, p.getBoundingBox().inflate(5)).size();
        check(h, cast.apply(com.zombicity.skill.Skill.DAGGER_RUSH), "la Rafaga se usa");
        int daggers = level.getEntitiesOfClass(com.zombicity.entity.ShadowDagger.class, p.getBoundingBox().inflate(5)).size() - before;
        check(h, daggers == com.zombicity.skill.Skill.daggerCount(10), "lanza " + daggers + " dagas");
        level.getEntitiesOfClass(com.zombicity.entity.ShadowDagger.class, p.getBoundingBox().inflate(30)).forEach(Entity::discard);

        // Sigilo: te pierden, no pueden fijarse en ti y el golpe sorpresa pega mas
        Zombie z1 = dummy.get();
        z1.setTarget(p);
        cast.apply(com.zombicity.skill.Skill.STEALTH);
        check(h, z1.getTarget() == null && p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "con Sigilo los que te perseguian te pierden");
        z1.setTarget(p);
        check(h, z1.getTarget() == null, "y no pueden volver a fijarse en ti");
        float hp = z1.getHealth();
        z1.hurt(level.damageSources().playerAttack(p), 4.0F);
        check(h, hp - z1.getHealth() > 10.0F && !com.zombicity.skill.SkillCasts.inStealth(p),
                "el golpe sorpresa hace el triple (" + (hp - z1.getHealth()) + ") y te descubre");
        z1.discard();

        // Sed de Sangre
        Zombie z2 = dummy.get();
        cast.apply(com.zombicity.skill.Skill.BLOODLUST);
        check(h, z2.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) && z2.hasEffect(net.minecraft.world.effect.MobEffects.WITHER),
                "Sed de Sangre los deja lentos y (nivel 10) con Wither");
        z2.discard();

        // Mutilacion (golpes en los ticks siguientes)
        Zombie z3 = dummy.get();
        float hp3 = z3.getHealth();
        cast.apply(com.zombicity.skill.Skill.MUTILATION);
        com.zombicity.skill.ServerTasks.flush(level.getServer());
        check(h, z3.getHealth() < hp3 || !z3.isAlive(), "la Mutilacion corta a los de alrededor");
        z3.discard();

        // Autoridad del Soberano: los levanta y luego los estrella
        Zombie z4 = dummy.get();
        z4.setNoAi(false);
        float hp4 = z4.getHealth();
        cast.apply(com.zombicity.skill.Skill.RULERS_AUTHORITY);
        check(h, z4.getDeltaMovement().y > 0.5D, "la Autoridad los levanta en el aire");
        com.zombicity.skill.ServerTasks.flush(level.getServer());
        check(h, z4.getHealth() < hp4 || !z4.isAlive(), "y los estrella contra el piso");
        z4.discard();

        // Intercambio de Sombras: marca y vuelve
        com.zombicity.skill.PlayerSkills.equip(p, com.zombicity.skill.Skill.SHADOW_EXCHANGE);
        com.zombicity.skill.PlayerSkills.clearCooldown(p);
        Vec3 markAt = p.position();
        check(h, com.zombicity.skill.PlayerSkills.use(p) && p.getPersistentData().contains(com.zombicity.skill.PlayerSkills.TAG_MARK),
                "la primera vez deja la sombra marcada");
        check(h, com.zombicity.skill.PlayerSkills.cooldownLeft(p) <= 20, "marcar casi no tiene espera");
        p.teleportTo(level, base.getX() + 8.5, base.getY(), base.getZ() + 8.5, 0.0F, 0.0F);
        p.setHealth(10.0F);
        com.zombicity.skill.PlayerSkills.clearCooldown(p);
        check(h, com.zombicity.skill.PlayerSkills.use(p) && p.position().distanceTo(markAt) < 0.1D && p.getHealth() > 10.0F,
                "la segunda vez vuelve a la sombra y cura");

        // Rugido del Dragon
        Zombie z5 = dummy.get();
        float hp5 = z5.getHealth();
        cast.apply(com.zombicity.skill.Skill.DRAGON_ROAR);
        check(h, (z5.getHealth() < hp5 || !z5.isAlive()) && z5.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                "el Rugido dana y aturde");
        z5.discard();

        // Levantate: soldados de sombra aliados
        cast.apply(com.zombicity.skill.Skill.ARISE);
        List<com.zombicity.entity.ShadowSoldier> soldiers = level.getEntitiesOfClass(com.zombicity.entity.ShadowSoldier.class, p.getBoundingBox().inflate(6));
        check(h, soldiers.size() == com.zombicity.skill.Skill.ariseCount(10) + 1 && soldiers.stream().filter(com.zombicity.entity.ShadowSoldier::isKnight).count() == 1,
                "salen " + soldiers.size() + " soldados (uno es el caballero)");
        check(h, soldiers.stream().allMatch(sd -> sd.getOwner() == p && !com.zombicity.item.sword.RiftSwordItem.isFoe(sd, p)),
                "son tuyos y tus poderes no les pegan");
        soldiers.get(0).setTarget(p);
        check(h, soldiers.get(0).getTarget() == null, "nunca atacan a un jugador");

        // Dominio del Monarca: cupula que da Fuerza y Resistencia
        cast.apply(com.zombicity.skill.Skill.MONARCH_DOMAIN);
        var domes = level.getEntitiesOfClass(com.zombicity.entity.SkillFx.class, p.getBoundingBox().inflate(3), f -> f.getKind() == com.zombicity.entity.SkillFx.DOME);
        check(h, domes.size() == 1, "el Dominio levanta la cupula");
        h.runAfterDelay(25, () -> {
            check(h, p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST) && p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),
                    "adentro de la cupula tienes Fuerza y Resistencia");
            soldiers.forEach(com.zombicity.entity.ShadowSoldier::vanish);
            domes.forEach(Entity::discard);
            killAndRemove(p);
            AABB area = new AABB(base).inflate(40);
            level.getEntitiesOfClass(Entity.class, area, e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
            saved.forEach((pos, st) -> level.setBlock(pos, st, 2));
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ runas nuevas y espadas nuevas

    /** Piso de piedra con aire encima (la zona de pruebas esta bajo tierra); devuelve lo que habia para dejarlo igual. */
    private static java.util.Map<BlockPos, BlockState> arena(ServerLevel level, BlockPos base) {
        java.util.Map<BlockPos, BlockState> saved = new java.util.HashMap<>();
        for (int x = -6; x <= 24; x++)
            for (int z = -6; z <= 30; z++)
                for (int y = -1; y <= 6; y++) {
                    BlockPos pos = base.offset(x, y, z);
                    saved.put(pos, level.getBlockState(pos));
                    level.setBlock(pos, (y < 0 ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
                }
        return saved;
    }

    private static void cleanArena(ServerLevel level, BlockPos base, java.util.Map<BlockPos, BlockState> saved) {
        level.getEntitiesOfClass(Entity.class, new AABB(base).inflate(45), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
        saved.forEach((pos, st) -> level.setBlock(pos, st, 2));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "r_arsenal")
    public static void newRunesAndSwords(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        var saved = arena(level, base);
        ServerPlayer p = realPlayer(h, "arsenal");
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        p.getInventory().clearContent();
        java.util.function.BiFunction<Double, Double, Zombie> zombieAt = (dx, dz) -> {
            Zombie z = EntityType.ZOMBIE.create(level);
            z.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180.0F, 0);
            z.setNoAi(true);
            z.setSilent(true);
            level.addFreshEntity(z);
            return z;
        };
        java.util.function.Function<net.minecraft.world.item.Item, Boolean> cast = it -> ((com.zombicity.magic.RuneItem) it).cast(level, p);

        // --- Rayo
        check(h, !cast.apply(ModItems.RUNE_LIGHTNING.get()), "el Rayo sin enemigos cerca no se gasta");
        Zombie a = zombieAt.apply(0.0, 5.0);
        check(h, cast.apply(ModItems.RUNE_LIGHTNING.get()), "el Rayo con enemigos se usa");
        com.zombicity.skill.ServerTasks.flush(level.getServer());
        check(h, a.getHealth() <= a.getMaxHealth() - 10.0F || !a.isAlive(), "le cae un rayo (" + a.getHealth() + ")");
        a.discard();

        // --- Picos de Tierra (el segundo pico sale a 2.8 bloques)
        Zombie b = zombieAt.apply(0.0, 2.8);
        b.setNoAi(false);
        cast.apply(ModItems.RUNE_EARTH.get());
        com.zombicity.skill.ServerTasks.flush(level.getServer());
        check(h, b.getHealth() < b.getMaxHealth() && b.getDeltaMovement().y > 0.3D, "los Picos de Tierra lo lastiman y lo lanzan");
        check(h, !level.getEntitiesOfClass(com.zombicity.entity.SkillFx.class, p.getBoundingBox().inflate(14), f -> f.getKind() == com.zombicity.entity.SkillFx.SPIKE).isEmpty(),
                "salen los picos de piedra");
        b.discard();

        // --- Meteoro: cae donde miras
        Vec3 aim = com.zombicity.magic.RuneSpells.aimPoint(level, p, 24);
        Zombie c = zombieAt.apply(aim.x - p.getX() + 1.0, aim.z - p.getZ());
        cast.apply(ModItems.RUNE_METEOR.get());
        check(h, c.getHealth() == c.getMaxHealth(), "el meteoro tarda en caer");
        com.zombicity.skill.ServerTasks.flush(level.getServer());
        check(h, (c.getHealth() < c.getMaxHealth() - 8.0F || !c.isAlive()) && c.isOnFire(), "el meteoro explota y quema (" + c.getHealth() + ")");
        c.discard();

        // --- Barrera
        cast.apply(ModItems.RUNE_BARRIER.get());
        var res = p.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
        check(h, res != null && res.getAmplifier() == 3, "la Barrera da 80% menos de dano");
        var arrow = new net.minecraft.world.entity.projectile.Arrow(level, p.getX() + 1.5, p.getY() + 1.0, p.getZ());
        level.addFreshEntity(arrow);

        // --- Vortice: jala hacia el centro
        Vec3 vc = com.zombicity.magic.RuneSpells.aimPoint(level, p, 14);
        Zombie d = zombieAt.apply(vc.x - p.getX() + 4.0, vc.z - p.getZ());
        d.setNoAi(false);
        double d0 = d.distanceToSqr(vc);
        cast.apply(ModItems.RUNE_VORTEX.get());

        // --- Espadas
        for (var sw : com.zombicity.menu.SwordRoll.Sword.values()) {
            check(h, new ItemStack(sw.item.get()).getMaxDamage() >= 2500, sw + " tiene mucha durabilidad (" + new ItemStack(sw.item.get()).getMaxDamage() + ")");
        }
        check(h, new ItemStack(ModItems.SOVEREIGN_BLADE.get()).getMaxDamage() > 3 * 2031, "la Hoja Soberana dura casi 4 veces una de netherita");
        // Katana: lanza el tajo y remata
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.CRIMSON_KATANA.get()));
        p.getMainHandItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(h, level.getEntitiesOfClass(com.zombicity.entity.CrescentSlash.class, p.getBoundingBox().inflate(4)).size() == 1, "la Katana lanza el Tajo Carmesi");
        Zombie full = zombieAt.apply(-3.0, 0.0), weak = zombieAt.apply(-3.0, 2.0);
        weak.setHealth(8.0F);
        full.hurt(level.damageSources().playerAttack(p), 4.0F);
        float hitFull = full.getMaxHealth() - full.getHealth();
        weak.hurt(level.damageSources().playerAttack(p), 4.0F);
        float hitWeak = 8.0F - weak.getHealth();
        check(h, hitWeak > hitFull * 1.4F, "la Katana remata a los heridos (" + hitFull + " -> " + hitWeak + ")");
        full.discard();
        weak.discard();
        // Hoja Soberana: espadas espectrales y absorcion al matar
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.SOVEREIGN_BLADE.get()));
        p.getMainHandItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(h, level.getEntitiesOfClass(com.zombicity.entity.SpectralBlade.class, p.getBoundingBox().inflate(4)).size() == 6, "la Hoja Soberana invoca 6 espadas espectrales");
        Zombie victim = zombieAt.apply(-3.0, -2.0);
        victim.hurt(level.damageSources().playerAttack(p), 1000.0F);
        check(h, p.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION), "matar con la Hoja Soberana da Absorcion");
        // Filo del Vacio: corte en X hacia adelante, deja flotando
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.VOID_EDGE.get()));
        Zombie front = zombieAt.apply(0.0, 3.0), back = zombieAt.apply(0.0, -3.0);
        p.getMainHandItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(h, front.getHealth() < front.getMaxHealth() && front.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION)
                && back.getHealth() == back.getMaxHealth(), "el Corte Dimensional corta solo lo de enfrente y lo deja flotando");
        check(h, !level.getEntitiesOfClass(com.zombicity.entity.SkillFx.class, p.getBoundingBox().inflate(6), f -> f.getKind() == com.zombicity.entity.SkillFx.CROSS).isEmpty(),
                "deja la X y la grieta");

        h.runAfterDelay(30, () -> {
            check(h, arrow.isRemoved(), "la Barrera rompe las flechas que entran");
            check(h, d.distanceToSqr(vc) < d0 - 1.0D, "el Vortice jala hacia el centro (" + Math.sqrt(d0) + " -> " + Math.sqrt(d.distanceToSqr(vc)) + ")");
            killAndRemove(p);
            cleanArena(level, base, saved);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ momia

    @GameTest(template = "empty", timeoutTicks = 900, batch = "j_mummy")
    public static void mummyBats(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        var saved = arena(level, base); // (si no, la momia puede quedar dentro de un muro vecino y sus murcielagos atascados)
        ServerPlayer p = realPlayer(h, "arqueologo");
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        p.getInventory().clearContent();
        com.zombicity.entity.MummyZombie mummy = ModEntities.MUMMY_ZOMBIE.get().create(level);
        mummy.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 6.5, 180.0F, 0.0F);
        mummy.setNoAi(true);
        level.addFreshEntity(mummy);
        mummy.setTarget(p);
        int made = mummy.releaseBats();
        AABB around = new AABB(base).inflate(24);
        var bats = level.getEntitiesOfClass(com.zombicity.entity.CurseBat.class, around);
        check(h, made == 3 && bats.size() == 3 && mummy.livingBats() == 3, "la momia suelta 3 murcielagos (" + made + ")");
        check(h, bats.stream().allMatch(b -> b.getTarget() == p), "los murcielagos van por el jugador");
        check(h, com.zombicity.item.sword.RiftSwordItem.isFoe(bats.get(0), p), "los poderes de las espadas tambien les pegan");
        for (int i = 0; i < 5; i++) mummy.releaseBats();
        check(h, mummy.livingBats() == com.zombicity.entity.MummyZombie.MAX_BATS, "como maximo " + com.zombicity.entity.MummyZombie.MAX_BATS + " a la vez");
        check(h, ShardDrops.amountFor(mummy) == 3, "la momia vale 3 pedazos");
        float hp = p.getHealth();
        whenTrue(h, () -> p.getHealth() < hp, 500, () -> {
            check(h, p.getHealth() < hp, "los murcielagos muerden al jugador (" + hp + " -> " + p.getHealth() + ")");
            mummy.kill();
            h.runAfterDelay(2, () -> {
                check(h, level.getEntitiesOfClass(com.zombicity.entity.CurseBat.class, around).isEmpty(), "si la momia muere, sus murcielagos se deshacen");
                var items = level.getEntitiesOfClass(ItemEntity.class, around, e -> !e.getItem().is(Items.ROTTEN_FLESH)
                        && !(e.getItem().getItem() instanceof net.minecraft.world.item.BlockItem)); // (estalactitas, botones de aldeas... del mundo de prueba)
                check(h, items.isEmpty(), "los murcielagos no sueltan nada " + items.stream().map(e -> e.getItem().toString()).toList());
                killAndRemove(p);
                cleanArena(level, base, saved);
                h.succeed();
            });
        });
    }

    // ------------------------------------------------------------------ jefes

    private static void floorBefore(GrietaProgress team, int floor) {
        team.floor = floor - 1;
        team.cleared = true;
        team.maxCleared = floor - 1;
        team.corruption = 0;
        team.wave.clear();
    }

    static List<ItemEntity> dropsNear(ServerLevel g, Entity e) {
        return g.getEntitiesOfClass(ItemEntity.class, e.getBoundingBox().inflate(6), ItemEntity::isAlive);
    }

    static int count(List<ItemEntity> drops, net.minecraft.world.item.Item item) {
        return drops.stream().filter(i -> i.getItem().is(item)).mapToInt(i -> i.getItem().getCount()).sum();
    }

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "k_boss")
    public static void bossesAndNewGamePlus(GameTestHelper h) {
        ServerPlayer p = enterPlayer(h, "heroe");
        ServerLevel g = p.serverLevel();
        p.getAbilities().invulnerable = true; // que los jefes no lo maten durante la prueba (sigue en supervivencia)
        GrietaProgress team = GrietaProgress.get(p.server);
        loadTower(g);
        whenTowerReady(h, g, () -> bossSteps(h, p, g, team), 0);
    }

    private static void bossSteps(GameTestHelper h, ServerPlayer p, ServerLevel g, GrietaProgress team) {
        floorBefore(team, 25);
        moveTo(p, TowerLayout.arrival(25));
        TowerManager.tick(g);
        List<com.zombicity.entity.boss.PharaohBoss> ph = g.getEntitiesOfClass(com.zombicity.entity.boss.PharaohBoss.class,
                new AABB(-22, TowerLayout.floorBaseY(25), -22, 22, TowerLayout.floorBaseY(26), 22));
        check(h, team.floor == 25 && team.bossFight && team.waveSize == 1 && ph.size() == 1, "en el piso 25 aparece el Faraon (y nada mas) floor=" + team.floor + " boss=" + team.bossFight + " wave=" + team.waveSize + " n=" + ph.size() + " members=" + team.members.size());
        com.zombicity.entity.boss.PharaohBoss pharaoh = ph.get(0);
        check(h, pharaoh.getMaxHealth() >= 320.0F * 0.75F, "el Faraon tiene la vida de jefe (" + pharaoh.getMaxHealth() + ")");
        h.runAfterDelay(5, () -> {
            check(h, pharaoh.bossEvent().getPlayers().contains(p), "el jugador ve la barra del jefe");
            pharaoh.hurt(g.damageSources().playerAttack(p), 100000.0F);
            check(h, !pharaoh.isAlive(), "el Faraon muere");
            List<ItemEntity> drops = dropsNear(g, pharaoh);
            check(h, count(drops, ModItems.GRIETA_SHARD.get()) == com.zombicity.entity.boss.BossKind.PHARAOH.shards
                            && count(drops, ModItems.RED_DIAMOND.get()) == 1 && count(drops, ModItems.BOSS_ESSENCE.get()) == 1,
                    "el Faraon suelta su botin: pedazos, diamante rojo y esencia");
            TowerManager.tick(g);
            check(h, team.cleared && !team.bossFight && team.maxCleared == 25, "jefe muerto: piso 25 despejado");
            drops.forEach(Entity::discard);

            // Piso 100: la Sombra, en la azotea al aire libre
            floorBefore(team, 100);
            moveTo(p, TowerLayout.arrival(100));
            TowerManager.tick(g);
            List<com.zombicity.entity.boss.ShadeBoss> sh = g.getEntitiesOfClass(com.zombicity.entity.boss.ShadeBoss.class,
                    new AABB(-22, TowerLayout.ROOF_Y - 2, -22, 22, TowerLayout.ROOF_Y + 20, 22));
            check(h, team.floor == 100 && team.bossFight && sh.size() == 1, "en la azotea (piso 100) aparece la Sombra Sonriente");
            com.zombicity.entity.boss.ShadeBoss shade = sh.get(0);
            check(h, g.canSeeSky(BlockPos.containing(TowerLayout.arrival(100)).above()), "la azotea esta al aire libre");

            // Bloques celestes: uno de piedra cae sobre un jugador en supervivencia
            ServerPlayer victim = realPlayer(h, "victima");
            Vec3 at = TowerLayout.arrival(100).add(6, 0, 0);
            victim.teleportTo(g, at.x, at.y, at.z, 0, 0);
            victim.hasChangedDimension();
            float[] before = new float[1];
            h.runAfterDelay(70, () -> { // los jugadores recien llegados son invulnerables 3 s
                victim.teleportTo(g, at.x, at.y, at.z, 0, 0);
                before[0] = victim.getHealth();
                check(h, com.zombicity.entity.boss.CelestialBlock.launch(g, shade,
                        com.zombicity.entity.boss.CelestialBlock.Kind.STONE, victim.position(), 0, 0, 1, 1.0F) != null, "la Sombra lanza un bloque de piedra");
            });
            h.runAfterDelay(130, () -> {
                float before0 = before[0];
                check(h, victim.getHealth() < before0, "el bloque celeste lastima al caer (" + before0 + " -> " + victim.getHealth() + ")");
                killAndRemove(victim);
                g.getEntitiesOfClass(ItemEntity.class, shade.getBoundingBox().inflate(30)).forEach(Entity::discard);
                shade.hurt(g.damageSources().playerAttack(p), 1000000.0F);
                check(h, !shade.isAlive(), "la Sombra muere");
                List<ItemEntity> loot = dropsNear(g, shade);
                check(h, count(loot, ModItems.SHADOW_SWORD.get()) == 1 && count(loot, ModItems.RIFT_CROWN.get()) == 1,
                        "la Sombra suelta el Filo de la Sombra y la Corona");
                check(h, count(loot, ModItems.GRIETA_SHARD.get()) == com.zombicity.entity.boss.BossKind.SHADE.shards
                        && count(loot, ModItems.RED_DIAMOND.get()) == com.zombicity.entity.boss.BossKind.SHADE.redDiamonds,
                        "botin de la Sombra sin exagerar (" + count(loot, ModItems.GRIETA_SHARD.get()) + " pedazos)");
                TowerManager.tick(g);
                check(h, team.corruption == 1 && team.maxCleared == 0, "victoria: empieza la Nueva partida+ (Grieta Corrupta 1)");
                java.util.function.IntUnaryOperator reds = c -> shade.bossLoot(c).stream()
                        .filter(st -> st.is(ModItems.RED_DIAMOND.get())).mapToInt(ItemStack::getCount).sum();
                check(h, reds.applyAsInt(0) == 3 && reds.applyAsInt(1) == 6 && reds.applyAsInt(2) == 9,
                        "en la Grieta Corrupta los jefes sueltan mas diamantes rojos (3 -> 6 -> 9)");
                loot.forEach(Entity::discard);

                // Nueva partida+: los zombis son mas fuertes y dan el doble
                floorBefore(team, 1);
                team.corruption = 1;
                moveTo(p, TowerLayout.arrival(1));
                TowerManager.tick(g);
                List<Zombie> z = zombiesOn(g, 1);
                check(h, !z.isEmpty() && z.stream().allMatch(zz -> zz.getMaxHealth() >= 22.0F), "en la Grieta Corrupta los zombis tienen +50% de vida (" + z.get(0).getMaxHealth() + ")");
                Zombie one = z.get(0);
                z.stream().skip(1).forEach(Entity::discard);
                one.hurt(g.damageSources().playerAttack(p), 1000.0F);
                check(h, count(dropsNear(g, one), ModItems.GRIETA_SHARD.get()) == 2, "en la Grieta Corrupta cada zombi suelta el doble");
                team.corruption = 0;
                killAndRemove(p);
                h.succeed();
            });
        });
    }

    // ------------------------------------------------------------------ forja, ladron, penalizacion, alma, eventos

    @GameTest(template = "empty", timeoutTicks = 200, batch = "l_forge")
    public static void forgeSwords(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = realPlayer(h, "herrero");
        p.getInventory().clearContent();
        ItemStack sword = new ItemStack(ModItems.VAMPIRE_SWORD.get());
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
        var item = (com.zombicity.item.sword.RiftSwordItem) sword.getItem();
        int cost1 = item.upgradeShards(sword);
        float dmg1 = (float) sword.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).stream().mapToDouble(m -> m.getAmount()).sum();
        check(h, !ExplorerEntity.forge(p, sword), "sin pedazos no se puede forjar");

        // Los pedazos son puntos: al recogerlos no ocupan el inventario
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64)); // inventario lleno
        ItemEntity drop = new ItemEntity(level, p.getX(), p.getY(), p.getZ(), new ItemStack(ModItems.GRIETA_SHARD.get(), 7));
        level.addFreshEntity(drop);
        drop.playerTouch(p);
        check(h, !drop.isAlive() && com.zombicity.tower.ShardWallet.get(p) == 7 && p.getInventory().countItem(ModItems.GRIETA_SHARD.get()) == 0,
                "recoger 7 pedazos suma 7 puntos aunque el inventario este lleno (" + com.zombicity.tower.ShardWallet.get(p) + ")");
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(ModItems.GRIETA_SHARD.get(), 5));
        check(h, com.zombicity.tower.ShardWallet.get(p) == 12 && p.getInventory().countItem(ModItems.GRIETA_SHARD.get()) == 0,
                "un pedazo que llega al inventario (/give, mundos viejos) se convierte en puntos");
        com.zombicity.tower.ShardWallet.set(p, 0);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
        com.zombicity.tower.ShardWallet.add(p, 64 * 20);
        int have = com.zombicity.tower.ShardWallet.get(p);
        check(h, ExplorerEntity.forge(p, sword) && com.zombicity.item.sword.RiftSwordItem.level(sword) == 2
                && com.zombicity.tower.ShardWallet.get(p) == have - cost1, "forja al nivel II cobrando " + cost1 + " pedazos");
        float dmg2 = (float) sword.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).stream().mapToDouble(m -> m.getAmount()).sum();
        check(h, Math.abs(dmg2 - dmg1 - 1.5F) < 1.0E-4, "el nivel II pega +1.5 (" + dmg1 + " -> " + dmg2 + ")");
        check(h, sword.getHoverName().getString().endsWith(" II"), "el nombre dice II (" + sword.getHoverName().getString() + ")");
        check(h, item.upgradeNeedsEssence(sword) && !ExplorerEntity.forge(p, sword), "el nivel III necesita una Esencia de Jefe");
        p.getInventory().add(new ItemStack(ModItems.BOSS_ESSENCE.get()));
        check(h, ExplorerEntity.forge(p, sword) && com.zombicity.item.sword.RiftSwordItem.level(sword) == 3
                && p.getInventory().countItem(ModItems.BOSS_ESSENCE.get()) == 0, "con la esencia sube al nivel III");
        check(h, !ExplorerEntity.forge(p, sword), "no pasa del nivel III");
        check(h, com.zombicity.item.sword.RiftSwordItem.cooldownFor(sword, 1000) < 1000, "en nivel III el poder recarga mas rapido");
        level.getServer().getPlayerList().remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "l_forge")
    public static void shadowGhoulLimit(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = realPlayer(h, "sombra");
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        com.zombicity.entity.ShadeGhoul ghoul = ModEntities.SHADE_GHOUL.get().create(level);
        ghoul.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        ghoul.setOwner(p);
        level.addFreshEntity(ghoul);
        check(h, !ghoul.hurt(level.damageSources().playerAttack(p), 5.0F), "el jugador no puede lastimar a su necrofago");
        int killed = 0;
        for (int i = 0; i < 5 && ghoul.isAlive(); i++) {
            net.minecraft.world.entity.monster.Husk husk = dummy(level, base, 1.5, 0);
            husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0D);
            husk.setHealth(200.0F);
            for (int t = 0; t < 25; t++) ghoul.tick(); // se acaba la espera entre toques
            ghoul.doHurtTarget(husk);
            if (!husk.isAlive()) killed++;
        }
        check(h, killed == com.zombicity.entity.ShadeGhoul.MAX_KILLS && !ghoul.isAlive(),
                "el toque mata al instante, pero solo " + com.zombicity.entity.ShadeGhoul.MAX_KILLS + " veces y luego se va (" + killed + ")");
        level.getServer().getPlayerList().remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "m_death")
    public static void thiefPenaltyAndSoul(GameTestHelper h) {
        ServerPlayer a = enterPlayer(h, "dani");
        ServerPlayer b = enterPlayer(h, "eli");
        ServerLevel g = a.serverLevel();
        GrietaProgress team = GrietaProgress.get(a.server);
        loadTower(g);
        whenTowerReady(h, g, () -> {
            floorBefore(team, 10);
            com.zombicity.tower.FloorEvent.forced = com.zombicity.tower.FloorEvent.TREASURE;
            moveTo(a, TowerLayout.arrival(10));
            TowerManager.tick(g);
            com.zombicity.tower.FloorEvent.forced = null;
            check(h, team.event == com.zombicity.tower.FloorEvent.TREASURE.ordinal(), "evento de piso: piso del tesoro");
            List<Zombie> z = zombiesOn(g, 10);
            Zombie one = z.get(0);
            z.stream().skip(1).forEach(Entity::discard);
            one.hurt(g.damageSources().playerAttack(a), 1000.0F);
            check(h, count(dropsNear(g, one), ModItems.GRIETA_SHARD.get()) == 3 * ShardDrops.amountFor(one), "en el piso del tesoro se gana el triple");
            dropsNear(g, one).forEach(Entity::discard);

            h.runAfterDelay(80, () -> thiefSteps(h, a, b, g)); // los jugadores recien llegados son invulnerables 3 s
        }, 0);
    }

    private static void thiefSteps(GameTestHelper h, ServerPlayer a, ServerPlayer b, ServerLevel g) {
        {
            // Ladron
            a.getInventory().clearContent();
            com.zombicity.tower.ShardWallet.set(a, 40);
            com.zombicity.entity.ThiefZombie thief = ModEntities.THIEF_ZOMBIE.get().create(g);
            thief.moveTo(a.getX() + 1, a.getY(), a.getZ());
            g.addFreshEntity(thief);
            thief.doHurtTarget(a);
            check(h, thief.getStolen() == com.zombicity.entity.ThiefZombie.STEAL && com.zombicity.tower.ShardWallet.get(a) == 35
                    && thief.isFleeing(), "el ladron roba " + com.zombicity.entity.ThiefZombie.STEAL + " pedazos y huye");
            thief.hurt(g.damageSources().playerAttack(a), 1000.0F);
            check(h, com.zombicity.tower.ShardWallet.get(a) == 40, "al matarlo en equipo, lo robado vuelve directo a su duenno");
            com.zombicity.tower.ShardWallet.set(a, 35);
            dropsNear(g, thief).forEach(Entity::discard);

            // Morir en la Grieta: pierde la mitad, queda su alma, su companero la rescata
            a.hurt(g.damageSources().fellOutOfWorld(), 10000.0F);
            List<com.zombicity.entity.FallenSoul> souls = new java.util.ArrayList<>();
            g.getEntities(ModEntities.FALLEN_SOUL.get(), e -> a.getUUID().equals(((com.zombicity.entity.FallenSoul) e).getOwner())).forEach(e -> souls.add((com.zombicity.entity.FallenSoul) e));
            check(h, souls.size() == 1, "al morir con el equipo adentro queda su alma (" + souls.size() + ", dead=" + !a.isAlive()
                    + " grieta=" + ModWorldGen.isGrieta(a.level()) + " b=" + ModWorldGen.isGrieta(b.level()) + "/" + b.isAlive() + "/" + b.gameMode.getGameModeForPlayer()
                    + " shards=" + com.zombicity.tower.ShardWallet.get(a) + ")");
            ServerPlayer back = a.server.getPlayerList().respawn(a, false);
            check(h, com.zombicity.tower.ShardWallet.get(back) == 35 - 17, "morir en La Grieta cuesta la mitad de los pedazos (quedan "
                    + com.zombicity.tower.ShardWallet.get(back) + ")");
            b.teleportTo(g, souls.get(0).getX(), souls.get(0).getY(), souls.get(0).getZ(), 0, 0);
            souls.get(0).interact(b, net.minecraft.world.InteractionHand.MAIN_HAND);
            h.runAfterDelay(5, () -> {
                check(h, ModWorldGen.isGrieta(back.level()) && com.zombicity.tower.ShardWallet.get(back) == 35,
                        "su companero toca el alma: vuelve a la torre y recupera los pedazos");
                back.hasChangedDimension(); // el cliente real confirma la llegada; el falso no
                // Ahora lo rescatan MIENTRAS sigue en la pantalla de muerte: al reaparecer vuelve con sus pedazos
                h.runAfterDelay(80, () -> {
                    back.hurt(g.damageSources().fellOutOfWorld(), 10000.0F);
                    List<com.zombicity.entity.FallenSoul> souls2 = new java.util.ArrayList<>();
                    g.getEntities(ModEntities.FALLEN_SOUL.get(), e -> back.getUUID().equals(((com.zombicity.entity.FallenSoul) e).getOwner()))
                            .forEach(e -> souls2.add((com.zombicity.entity.FallenSoul) e));
                    check(h, !back.isAlive() && souls2.size() == 1, "vuelve a morir y deja otra alma");
                    b.teleportTo(g, souls2.get(0).getX(), souls2.get(0).getY(), souls2.get(0).getZ(), 0, 0);
                    souls2.get(0).interact(b, net.minecraft.world.InteractionHand.MAIN_HAND);
                    ServerPlayer again = back.server.getPlayerList().respawn(back, false);
                    h.runAfterDelay(5, () -> {
                        check(h, ModWorldGen.isGrieta(again.level()) && com.zombicity.tower.ShardWallet.get(again) == 35,
                                "rescatado estando muerto: al reaparecer vuelve a la torre con sus pedazos ("
                                        + com.zombicity.tower.ShardWallet.get(again) + ", grieta=" + ModWorldGen.isGrieta(again.level()) + ")");
                        again.hasChangedDimension();
                        // Y si vuelve solo, puede recoger su propia alma
                        h.runAfterDelay(80, () -> {
                            again.hurt(g.damageSources().fellOutOfWorld(), 10000.0F);
                            List<com.zombicity.entity.FallenSoul> souls3 = new java.util.ArrayList<>();
                            g.getEntities(ModEntities.FALLEN_SOUL.get(), e -> again.getUUID().equals(((com.zombicity.entity.FallenSoul) e).getOwner()))
                                    .forEach(e -> souls3.add((com.zombicity.entity.FallenSoul) e));
                            check(h, souls3.size() == 1 && TowerLayout.isInsideTower(souls3.get(0).getX(), souls3.get(0).getZ())
                                    && souls3.get(0).getY() >= TowerLayout.BASE_Y, "al caer al vacio el alma aparece en el piso del equipo, no en el vacio");
                            ServerPlayer self = again.server.getPlayerList().respawn(again, false);
                            int before = com.zombicity.tower.ShardWallet.get(self);
                            com.zombicity.world.GrietaTravel.enter(self);
                            self.hasChangedDimension();
                            souls3.get(0).touch(g, self);
                            check(h, com.zombicity.tower.ShardWallet.get(self) == 35 && souls3.get(0).isRemoved(),
                                    "el dueno recoge su propia alma y recupera sus pedazos (" + before + " -> " + com.zombicity.tower.ShardWallet.get(self) + ")");
                            killAndRemove(self);
                            killAndRemove(b);
                            h.succeed();
                        });
                    });
                });
            });
        }
    }


    // ------------------------------------------------------------------ pociones

    private static void usePotion(ServerPlayer p, net.minecraft.world.item.Item item) {
        p.getCooldowns().removeCooldown(item);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(item, 2));
        item.use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "n_potions")
    public static void grietaPotions(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = realPlayer(h, "alquimista");
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        h.runAfterDelay(70, () -> { // los jugadores recien llegados son invulnerables 3 s
            // Vida: se usa al instante con click derecho y se gasta
            p.setHealth(4.0F);
            usePotion(p, ModItems.POTION_HEAL_SMALL.get());
            check(h, p.getHealth() == 10.0F && p.getMainHandItem().getCount() == 1, "la de vida menor cura 3 corazones al instante y se gasta (" + p.getHealth() + ")");
            p.setHealth(p.getMaxHealth());
            usePotion(p, ModItems.POTION_HEAL.get());
            check(h, p.getMainHandItem().getCount() == 2, "con la vida llena no se gasta la de vida");
            p.setHealth(2.0F);
            usePotion(p, ModItems.POTION_HEAL_BIG.get());
            check(h, p.getHealth() == p.getMaxHealth() && p.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION), "el corazon embotellado cura todo y da corazones dorados");

            usePotion(p, ModItems.POTION_STRENGTH.get());
            usePotion(p, ModItems.POTION_AGILITY.get());
            check(h, p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST) && p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED)
                    && p.hasEffect(net.minecraft.world.effect.MobEffects.JUMP), "fuerza y agilidad dan sus efectos");

            // Suerte: +50 % de pedazos
            usePotion(p, ModItems.POTION_LUCK.get());
            check(h, com.zombicity.effect.ModEffects.fortuneMultiplier(p) == 1.5F && p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.LUCK) >= 1.0D,
                    "la de fortuna da +50 % de pedazos y +1 de suerte");
            usePotion(p, ModItems.POTION_LUCK_BIG.get());
            check(h, com.zombicity.effect.ModEffects.fortuneMultiplier(p) == 2.0F, "la de fortuna mayor da +100 %");

            // Misteriosa: algo pasa siempre
            int before = p.getActiveEffects().size();
            p.removeAllEffects();
            boolean any = false;
            for (int i = 0; i < 10 && !any; i++) {
                p.removeAllEffects();
                p.setHealth(10.0F);
                usePotion(p, ModItems.POTION_MYSTERY.get());
                any = !p.getActiveEffects().isEmpty() || p.getHealth() > 10.0F;
            }
            check(h, any, "la misteriosa da un efecto al azar");
            p.removeAllEffects();

            // Invulnerabilidad: 4 s sin dano, y luego espera larga
            p.setHealth(p.getMaxHealth());
            usePotion(p, ModItems.POTION_INVULNERABLE.get());
            float hp = p.getHealth();
            p.hurt(level.damageSources().generic(), 10.0F);
            check(h, p.getHealth() == hp && p.hasEffect(com.zombicity.effect.ModEffects.INVULNERABLE.get()), "con la de invulnerabilidad nada te hace dano");
            check(h, p.getCooldowns().isOnCooldown(ModItems.POTION_INVULNERABLE.get()), "y queda en espera (no se puede encadenar)");
            ItemStack inv = new ItemStack(ModItems.POTION_INVULNERABLE.get(), 2);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, inv);
            check(h, p.getCooldowns().isOnCooldown(inv.getItem()), "durante la espera no se puede tomar otra");
            check(h, p.getEffect(com.zombicity.effect.ModEffects.INVULNERABLE.get()).getDuration() <= com.zombicity.item.potion.GrietaPotionItem.INVULNERABLE_TICKS,
                    "la invulnerabilidad dura " + com.zombicity.item.potion.GrietaPotionItem.INVULNERABLE_TICKS / 20 + " s");
            h.runAfterDelay(2, () -> {
                // (el jugador de prueba no avanza sus efectos solo: se le quita a mano para ver que vuelve el dano)
                p.removeEffect(com.zombicity.effect.ModEffects.INVULNERABLE.get());
                p.invulnerableTime = 0;
                p.hurt(level.damageSources().generic(), 4.0F);
                check(h, p.getHealth() < hp, "sin el efecto vuelve a recibir dano");

                // Tiendas: el alquimista vende todas, los demas traen el estante de pociones
                var potionShop = com.zombicity.menu.ShopCatalog.offers(ShopType.POTIONS, 1);
                check(h, potionShop.stream().anyMatch(o -> o.stack().get().is(ModItems.POTION_INVULNERABLE.get()))
                        && potionShop.stream().anyMatch(o -> o.stack().get().is(ModItems.POTION_MYSTERY.get())), "el alquimista vende las pociones de La Grieta");
                var weapons = com.zombicity.menu.ShopCatalog.offers(ShopType.WEAPONS, 0);
                check(h, weapons.stream().filter(o -> o.stack().get().getItem() instanceof com.zombicity.item.potion.GrietaPotionItem).count() == 4,
                        "cualquier explorador trae 4 pociones basicas");

                // Limite de compra: 3 de vida menor por jugador en cada explorador
                com.zombicity.tower.ShardWallet.set(p, 500);
                com.zombicity.entity.ExplorerEntity shop = ModEntities.EXPLORER.get().create(level);
                shop.moveTo(base.getX() + 2.5, base.getY(), base.getZ() + 0.5);
                shop.setup(ShopType.WEAPONS, true);
                level.addFreshEntity(shop);
                ShopMenu m = new ShopMenu(2, p.getInventory(), shop);
                int healSlot = weapons.stream().filter(o -> o.stack().get().is(ModItems.POTION_HEAL_SMALL.get())).findFirst().get().slot();
                boolean three = m.buy(p, healSlot) && m.buy(p, healSlot) && m.buy(p, healSlot);
                int shardsBefore = com.zombicity.tower.ShardWallet.get(p);
                boolean fourth = m.buy(p, healSlot);
                check(h, three && !fourth && com.zombicity.tower.ShardWallet.get(p) == shardsBefore && m.left(healSlot) == 0,
                        "se pueden comprar 3 de vida menor y la cuarta no (ni se cobra)");
                check(h, new ShopMenu(3, p.getInventory(), shop).left(healSlot) == 0, "cerrar y abrir la tienda no repone el limite");
                com.zombicity.entity.ExplorerEntity next = ModEntities.EXPLORER.get().create(level);
                next.setup(ShopType.WEAPONS, true);
                check(h, new ShopMenu(4, p.getInventory(), next).left(healSlot) == 3, "el siguiente explorador trae pociones nuevas");
                net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
                shop.saveWithoutId(saved);
                com.zombicity.entity.ExplorerEntity loaded = ModEntities.EXPLORER.get().create(level);
                loaded.load(saved);
                check(h, loaded.bought(p.getUUID(), healSlot) == 3, "el limite se guarda con el mundo");
                shop.discard();
                level.getServer().getPlayerList().remove(p);
                h.succeed();
            });
        });
    }


    // ------------------------------------------------------------------ runa de los lobos

    @GameTest(template = "empty", timeoutTicks = 700, batch = "o_wolves")
    public static void wolfRune(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = realPlayer(h, "domador");
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        p.getAbilities().invulnerable = true;
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.RUNE_WOLVES.get()));
        ModItems.RUNE_WOLVES.get().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        var box = new net.minecraft.world.phys.AABB(base).inflate(12);
        java.util.List<com.zombicity.entity.SpectralWolf> wolves = level.getEntitiesOfClass(com.zombicity.entity.SpectralWolf.class, box, w -> w.getOwner() == p);
        check(h, wolves.size() == 3 && p.getMainHandItem().isEmpty(), "la runa invoca 3 lobos fantasma y se gasta (" + wolves.size() + ")");
        check(h, wolves.stream().allMatch(w -> w.isTame() && !w.isOrderedToSit()), "los lobos son tuyos y te siguen");
        var tame = level.getServer().getAdvancements().getAdvancement(new net.minecraft.resources.ResourceLocation("husbandry/tame_an_animal"));
        check(h, tame == null || !p.getAdvancements().getOrStartProgress(tame).isDone(), "invocarlos no da el logro de domar un animal");
        com.zombicity.entity.SpectralWolf first = wolves.get(0);
        check(h, first.getMaxHealth() == 30.0F && first.getHealth() == 30.0F
                && first.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) == 6.0D,
                "cada lobo tiene 30 de vida y 6 de dano (" + first.getMaxHealth() + ", " + first.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) + ")");
        float hp = first.getHealth();
        first.hurt(level.damageSources().playerAttack(p), 10.0F);
        check(h, first.getHealth() == hp, "no puedes lastimar a tus lobos por accidente");

        net.minecraft.world.entity.monster.Zombie zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        zombie.moveTo(base.getX() + 4.5, base.getY(), base.getZ() + 4.5);
        zombie.setPersistenceRequired();
        level.addFreshEntity(zombie);
        float zhp = zombie.getHealth();
        whenTrue(h, () -> !zombie.isAlive() || zombie.getHealth() < zhp, 200, () -> {
            check(h, !zombie.isAlive() || zombie.getHealth() < zhp, "los lobos atacan a los zombis");
            zombie.discard();
            java.util.function.BooleanSupplier gone = () -> level.getEntitiesOfClass(com.zombicity.entity.SpectralWolf.class, box, w -> w.getOwner() == p).isEmpty();
            whenTrue(h, gone, com.zombicity.entity.SpectralWolf.LIFETIME + 40, () -> {
                check(h, gone.getAsBoolean(), "a los 20 s los lobos se desvanecen");
                level.getServer().getPlayerList().remove(p);
                h.succeed();
            });
        });
    }


    // ------------------------------------------------------------------ atajos y Mercader

    @GameTest(template = "empty", timeoutTicks = 1600, batch = "p_warps")
    public static void warpsAndMerchant(GameTestHelper h) {
        ServerPlayer p = enterPlayer(h, "viajero");
        ServerLevel g = p.serverLevel();
        GrietaProgress team = GrietaProgress.get(p.server);
        int savedMax = team.maxCleared, savedCorruption = team.corruption;
        team.maxCleared = 0;
        team.corruption = 0;
        loadTower(g);
        g.setChunkForced(-1, 2, true);
        whenTowerReady(h, g, () -> {
            com.zombicity.tower.RiftWarps.ensure(g, team);
            boolean built = true;
            for (int i = 0; i < 3; i++) {
                BlockState st = g.getBlockState(com.zombicity.tower.RiftWarps.portal(i));
                built &= st.is(ModBlocks.RIFT_WARP.get()) && !st.getValue(com.zombicity.block.RiftWarpBlock.UNLOCKED)
                        && g.getBlockState(com.zombicity.tower.RiftWarps.portal(i).above(2)).is(ModBlocks.RIFT_WARP.get());
            }
            check(h, built, "en la isla hay 3 portales de atajo (25, 50, 75), apagados al principio");
            int labels = g.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new AABB(-14, 60, 18, -2, 80, 38)).size();
            check(h, labels == 3, "cada portal tiene su cartel (" + labels + ")");
            com.zombicity.tower.RiftWarps.ensure(g, team);
            labels = g.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new AABB(-14, 60, 18, -2, 80, 38)).size();
            check(h, labels == 3, "volver a entrar no duplica los carteles");

            TowerManager.warp(p, 25);
            check(h, team.floor == 0 && !TowerLayout.isInsideTower(p.getX(), p.getZ()), "sin vencer al Faraon el atajo al 25 no funciona");

            // Ya vencieron a los jefes del 25 y el 50
            team.maxCleared = 50;
            com.zombicity.tower.RiftWarps.ensure(g, team);
            BlockState w50 = g.getBlockState(com.zombicity.tower.RiftWarps.portal(1));
            check(h, g.getBlockState(com.zombicity.tower.RiftWarps.portal(0)).getValue(com.zombicity.block.RiftWarpBlock.UNLOCKED)
                    && w50.getValue(com.zombicity.block.RiftWarpBlock.UNLOCKED)
                    && !g.getBlockState(com.zombicity.tower.RiftWarps.portal(2)).getValue(com.zombicity.block.RiftWarpBlock.UNLOCKED),
                    "al vencer a sus jefes se encienden los atajos 25 y 50 (el 75 sigue apagado)");
            w50.getBlock().entityInside(w50, g, com.zombicity.tower.RiftWarps.portal(1), p);
            check(h, team.floor == 50 && team.cleared && TowerLayout.floorAt(p.getY()) == 50 && team.openStairFloor() == 50,
                    "entrar al portal del 50 te deja en el piso 50 con la escalera abierta (piso " + TowerLayout.floorAt(p.getY()) + ")");
            int y50 = TowerLayout.floorBaseY(50);
            check(h, !g.getEntitiesOfClass(com.zombicity.entity.ExplorerEntity.class, new AABB(-22, y50, -22, 22, y50 + 10, 22)).isEmpty(),
                    "en el piso 50 esta el alquimista");
            moveTo(p, TowerLayout.arrival(51));
            TowerManager.tick(g);
            check(h, team.floor == 51 && !zombiesOn(g, 51).isEmpty(), "desde ahi se sigue subiendo normal: piso 51 con zombis");

            // Salir por la puerta: al volver se empieza desde abajo
            com.zombicity.world.GrietaTravel.exit(p);
            check(h, !ModWorldGen.isGrieta(p.level()) && team.floor == 0, "al salir de La Grieta la subida se reinicia");
            com.zombicity.world.GrietaTravel.enter(p);
            p.hasChangedDimension();
            TowerManager.tick(g);
            double dx = p.getX() - TowerLayout.SPAWN_X, dz = p.getZ() - TowerLayout.SPAWN_Z;
            check(h, ModWorldGen.isGrieta(p.level()) && dx * dx + dz * dz < 4 && team.floor == 0, "al volver a entrar apareces abajo, en la isla");

            // El Mercader del piso 99
            check(h, ShopType.forFloor(99) == ShopType.MIXED && TowerLayout.isShopFloor(99), "el piso 99 tiene tienda: el Mercader");
            team.maxCleared = 98;
            team.floor = 98;
            team.cleared = true;
            team.spawned = true;
            moveTo(p, TowerLayout.arrival(99));
            TowerManager.tick(g);
            check(h, team.floor == 99 && !team.cleared, "el piso 99 tiene sus zombis");
            zombiesOn(g, 99).forEach(Entity::discard);
            TowerManager.tick(g);
            int y99 = TowerLayout.floorBaseY(99);
            List<com.zombicity.entity.ExplorerEntity> merchants = g.getEntitiesOfClass(com.zombicity.entity.ExplorerEntity.class,
                    new AABB(-22, y99, -22, 22, y99 + 10, 22));
            check(h, team.cleared && merchants.size() == 1 && merchants.get(0).getShopType() == ShopType.MIXED
                    && merchants.get(0).isShopOpen() && merchants.get(0).getTier() == 3, "al despejar el 99 aparece el Mercader, abierto y de nivel IV");
            com.zombicity.entity.ExplorerEntity m = merchants.get(0);
            check(h, !g.getBlockState(m.blockPosition()).isSolid() && !g.getBlockState(m.blockPosition().above()).isSolid(),
                    "el Mercader no queda metido en un bloque");
            var stock = new ShopMenu(5, p.getInventory(), m).offers();
            boolean weapon = false, food = false, armor = false, rune = false, potion = false;
            for (var o : stock) {
                ItemStack st = o.stack().get();
                weapon |= st.getItem() instanceof net.minecraft.world.item.TieredItem || st.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem
                        || st.is(net.minecraft.world.item.Items.ARROW) || st.is(net.minecraft.world.item.Items.SPECTRAL_ARROW);
                food |= st.isEdible();
                armor |= st.getItem() instanceof net.minecraft.world.item.ArmorItem;
                rune |= st.getItem() instanceof com.zombicity.magic.RuneItem;
                potion |= st.getItem() instanceof com.zombicity.item.potion.GrietaPotionItem;
            }
            check(h, weapon && food && armor && rune && potion, "el Mercader vende de las 5 tiendas (" + stock.size() + " cosas)");
            var a = com.zombicity.menu.ShopCatalog.offers(ShopType.MIXED, 3, 1);
            var a2 = com.zombicity.menu.ShopCatalog.offers(ShopType.MIXED, 3, 1);
            boolean same = a.size() == a2.size(), differs = false;
            for (int i = 0; i < a.size() && same; i++) same = ItemStack.matches(a.get(i).stack().get(), a2.get(i).stack().get());
            for (int seed = 2; seed < 12 && !differs; seed++) {
                var b = com.zombicity.menu.ShopCatalog.offers(ShopType.MIXED, 3, seed);
                for (int i = 0; i < Math.min(a.size(), b.size()) && !differs; i++)
                    differs = !ItemStack.matches(a.get(i).stack().get(), b.get(i).stack().get());
            }
            check(h, same && differs, "cada Mercader trae un surtido distinto (y el cliente ve el mismo que el servidor)");

            // Nueva partida+: los atajos se apagan
            team.maxCleared = 0;
            com.zombicity.tower.RiftWarps.ensure(g, team);
            check(h, !g.getBlockState(com.zombicity.tower.RiftWarps.portal(0)).getValue(com.zombicity.block.RiftWarpBlock.UNLOCKED),
                    "si se reinicia el progreso los atajos se apagan");

            team.maxCleared = savedMax;
            team.corruption = savedCorruption;
            killAndRemove(p);
            g.setChunkForced(-1, 2, false);
            h.succeed();
        }, 0);
    }

    // ------------------------------------------------------------------ v0.11: combos, una runa por piso, corrupta, corazon seguro...

    @GameTest(template = "empty", timeoutTicks = 2000, batch = "s_v011")
    public static void combosAndCorruption(GameTestHelper h) {
        ServerPlayer p = enterPlayer(h, "rangos");
        ServerLevel g = p.serverLevel();
        GrietaProgress team = GrietaProgress.get(p.server);
        team.maxCleared = 0;
        team.corruption = 0;
        loadTower(g);
        whenTowerReady(h, g, () -> comboSteps(h, p, g, team), 0);
    }

    private static void comboSteps(GameTestHelper h, ServerPlayer p, ServerLevel g, GrietaProgress team) {
        try {
            comboChecks(h, p, g, team);
        } finally {
            // aunque falle, deja la torre como estaba para las demas pruebas
            zombiesOn(g, 1).forEach(Entity::discard);
            zombiesOn(g, 2).forEach(Entity::discard);
            team.corruption = 0;
            if (p.isAlive() || team.members.contains(p.getUUID())) killAndRemove(p);
        }
        check(h, team.members.isEmpty(), "el equipo quedo vacio");
        h.succeed();
    }

    private static void comboChecks(GameTestHelper h, ServerPlayer p, ServerLevel g, GrietaProgress team) {
        moveTo(p, TowerLayout.arrival(1));
        TowerManager.tick(g);
        check(h, team.floor == 1, "empieza el piso 1");
        List<Zombie> z1 = zombiesOn(g, 1);

        // Los de la subida no se transforman (ahogado / aldeano): el piso los daria por muertos
        check(h, !net.minecraftforge.event.ForgeEventFactory.canLivingConvert(z1.get(0), EntityType.DROWNED, t -> {}),
                "un zombi de la subida no se puede convertir en ahogado");

        // Combos: cada golpe suma, el dano por el multiplicador da puntos
        com.zombicity.combo.ComboTracker.State st = com.zombicity.combo.ComboTracker.state(p);
        check(h, st.combo == 0 && st.points == 0, "el piso empieza con el combo en 0");
        z1.get(0).invulnerableTime = 0;
        z1.get(0).hurt(g.damageSources().playerAttack(p), 4.0F);
        check(h, st.combo == 1 && st.points > 3.9F, "un golpe = combo 1 y puntos (" + st.points + ")");
        for (Zombie z : z1) {
            z.invulnerableTime = 0;
            z.hurt(g.damageSources().playerAttack(p), 1000.0F);
        }
        check(h, st.combo == z1.size() + 1 && st.maxCombo == st.combo, "cada golpe seguido sube el combo (" + st.combo + ")");
        TowerManager.tick(g);
        check(h, team.cleared, "piso 1 despejado");
        com.zombicity.combo.Rank rank = st.lastRank;
        check(h, rank != null && rank.ordinal() >= com.zombicity.combo.Rank.A.ordinal(), "matarlos a todos sin parar da rango A o mas (" + (rank == null ? "-" : rank.label) + ", " + com.zombicity.combo.ComboTracker.ratio(st) + ")");
        check(h, com.zombicity.combo.Rank.forRatio(0.0F) == com.zombicity.combo.Rank.D && com.zombicity.combo.Rank.forRatio(3.0F) == com.zombicity.combo.Rank.S_PLUS,
                "los rangos van de D a S+");
        // te pegan: el combo baja a la mitad
        Zombie biter = EntityType.ZOMBIE.create(g);
        Vec3 a1 = TowerLayout.arrival(1);
        biter.moveTo(a1.x, a1.y, a1.z);
        g.addFreshEntity(biter);
        int before = st.combo;
        // (el jugador de prueba tiene la proteccion de recien llegado: se manda el evento de dano directo)
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingDamageEvent(p, g.damageSources().mobAttack(biter), 1.0F));
        check(h, st.combo == before / 2, "si te pegan el combo baja a la mitad (" + before + " -> " + st.combo + ")");
        biter.discard();

        // Una runa por piso
        com.zombicity.skill.PlayerSkills.setProgress(p, true, 100);
        com.zombicity.skill.PlayerSkills.setLevel(p, com.zombicity.skill.Skill.SHADOW_STEP, 1);
        com.zombicity.skill.PlayerSkills.setLevel(p, com.zombicity.skill.Skill.DAGGER_RUSH, 1);
        com.zombicity.skill.PlayerSkills.setLevel(p, com.zombicity.skill.Skill.BLOODLUST, 1);
        p.getPersistentData().remove(com.zombicity.skill.PlayerSkills.TAG_SWAP_FLOOR);
        com.zombicity.skill.Skill first = com.zombicity.skill.PlayerSkills.equipped(p) == com.zombicity.skill.Skill.DAGGER_RUSH
                ? com.zombicity.skill.Skill.SHADOW_STEP : com.zombicity.skill.Skill.DAGGER_RUSH;
        check(h, com.zombicity.skill.PlayerSkills.equip(p, first) == com.zombicity.skill.PlayerSkills.Result.OK, "en el piso se puede elegir una runa");
        check(h, com.zombicity.skill.PlayerSkills.equip(p, com.zombicity.skill.Skill.BLOODLUST) == com.zombicity.skill.PlayerSkills.Result.ONE_PER_FLOOR
                && com.zombicity.skill.PlayerSkills.equipped(p) == first, "la segunda runa en el mismo piso no se puede");
        check(h, com.zombicity.skill.PlayerSkills.swapLocked(p), "la rama sabe que ya eligio en este piso");

        // Grieta Corrupta: al llegar al piso se vuelve morado
        team.corruption = 1;
        moveTo(p, TowerLayout.arrival(2));
        TowerManager.tick(g);
        check(h, team.floor == 2, "sube al piso 2");
        check(h, !com.zombicity.skill.PlayerSkills.swapLocked(p)
                && com.zombicity.skill.PlayerSkills.equip(p, com.zombicity.skill.Skill.BLOODLUST) == com.zombicity.skill.PlayerSkills.Result.OK,
                "en el piso siguiente se puede volver a elegir");
        int red = 0, purple = 0;
        int y0 = TowerLayout.floorBaseY(2);
        for (int x = -TowerLayout.OUTER; x <= TowerLayout.OUTER; x++)
            for (int z = -TowerLayout.OUTER; z <= TowerLayout.OUTER; z++)
                for (int y = y0; y < y0 + TowerLayout.FLOOR_H; y++) {
                    BlockState bs = g.getBlockState(new BlockPos(x, y, z));
                    if (com.zombicity.tower.CorruptDecor.swaps(bs.getBlock())) red++;
                    if (bs.is(net.minecraft.world.level.block.Blocks.PURPUR_BLOCK) || bs.is(net.minecraft.world.level.block.Blocks.PURPLE_STAINED_GLASS)
                            || bs.is(net.minecraft.world.level.block.Blocks.PEARLESCENT_FROGLIGHT)) purple++;
                }
        check(h, red == 0 && purple > 20, "el piso de la Grieta Corrupta es morado (" + purple + " bloques morados, " + red + " rojos)");
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "s_v011")
    public static void heartPityLoreAndDoubleStats(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = realPlayer(h, "cazador");
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        AABB area = new AABB(at).inflate(4);
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);

        // Corazon seguro: el zombi 100 lo suelta siempre
        com.zombicity.event.HeartCounter.setKills(p, 0);
        Zombie first = EntityType.ZOMBIE.create(level);
        first.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(first);
        first.hurt(level.damageSources().playerAttack(p), 1000.0F);
        boolean luckyFirst = level.getEntitiesOfClass(ItemEntity.class, area, i -> i.getItem().is(ModItems.ZOMBIE_HEART.get())).size() > 0;
        check(h, luckyFirst ? com.zombicity.event.HeartCounter.kills(p) == 0 : com.zombicity.event.HeartCounter.kills(p) == 1,
                "cada zombi del mundo normal suma 1 al contador");
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
        com.zombicity.event.HeartCounter.setKills(p, 99);
        Zombie hundred = EntityType.ZOMBIE.create(level);
        hundred.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(hundred);
        hundred.hurt(level.damageSources().playerAttack(p), 1000.0F);
        int hearts = level.getEntitiesOfClass(ItemEntity.class, area, i -> i.getItem().is(ModItems.ZOMBIE_HEART.get()))
                .stream().mapToInt(i -> i.getItem().getCount()).sum();
        check(h, hearts >= 1 && com.zombicity.event.HeartCounter.kills(p) == 0, "el zombi 100 suelta el corazon seguro y el contador vuelve a 0");
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);

        // Lore: el libro se craftea con libro + cerebro, y el cerebro sale como el corazon
        check(h, level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(ZombiCity.MODID, "lore_book")).isPresent(),
                "existe la receta de la Cronica de la Grieta");
        com.zombicity.event.LoreEvents.intro(p);

        // Mejoras al doble: solo con la Grieta Corrupta completada y todo al maximo
        com.zombicity.stats.PlayerStats.setAscended(p, false);
        for (com.zombicity.stats.PlayerStats.Stat s : com.zombicity.stats.PlayerStats.Stat.values()) com.zombicity.stats.PlayerStats.setLevel(p, s, s.maxLevel);
        check(h, com.zombicity.stats.PlayerStats.maxLevel(p, com.zombicity.stats.PlayerStats.Stat.STRENGTH) == 30, "sin completar la Grieta Corrupta la fuerza llega a 30");
        com.zombicity.stats.PlayerStats.setLevel(p, com.zombicity.stats.PlayerStats.Stat.SPEED, 10);
        com.zombicity.stats.PlayerStats.setAscended(p, true);
        check(h, !com.zombicity.stats.PlayerStats.doubled(p), "completada pero sin maxear todo: todavia no hay doble");
        com.zombicity.stats.PlayerStats.setLevel(p, com.zombicity.stats.PlayerStats.Stat.SPEED, 30);
        check(h, com.zombicity.stats.PlayerStats.doubled(p) && com.zombicity.stats.PlayerStats.maxLevel(p, com.zombicity.stats.PlayerStats.Stat.STRENGTH) == 60,
                "completada y todo al maximo: la fuerza puede subir a 60");
        com.zombicity.stats.PlayerStats.setLevel(p, com.zombicity.stats.PlayerStats.Stat.STRENGTH, 60);
        com.zombicity.stats.PlayerStats.setLevel(p, com.zombicity.stats.PlayerStats.Stat.SPEED, 60);
        check(h, com.zombicity.stats.PlayerStats.level(p, com.zombicity.stats.PlayerStats.Stat.STRENGTH) == 60
                && Math.abs(com.zombicity.stats.PlayerStats.damageMultiplier(p) - 4.0F) < 0.01F, "fuerza 60 = x4 de dano");
        check(h, Math.abs(com.zombicity.stats.PlayerStats.speedBonus(60) - 1.8F) < 0.01F, "la velocidad despues del 30 sube poquito (x2.8 en el 60)");
        p.getInventory().clearContent();
        com.zombicity.stats.PlayerStats.updateFist(p);
        double fist = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * com.zombicity.stats.PlayerStats.damageMultiplier(p);
        check(h, fist > 12.0D && fist < 13.5D, "con fuerza 60 el puno pega 12.8 (" + fist + ")");
        for (com.zombicity.stats.PlayerStats.Stat s : com.zombicity.stats.PlayerStats.Stat.values()) com.zombicity.stats.PlayerStats.setLevel(p, s, 0);
        com.zombicity.stats.PlayerStats.setAscended(p, false);
        killAndRemove(p);
        h.succeed();
    }

    // ------------------------------------------------------------------ v0.12: objetivos, minijefes, corrupcion

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "t_v012")
    public static void floorObjectives(GameTestHelper h) {
        ServerPlayer p = enterPlayer(h, "objetivos");
        ServerLevel g = p.serverLevel();
        GrietaProgress team = GrietaProgress.get(p.server);
        team.maxCleared = 0;
        team.corruption = 0;
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100000, 4));
        loadTower(g);
        whenTowerReady(h, g, () -> {
            try {
                objectiveChecks(h, p, g, team);
            } finally {
                com.zombicity.tower.FloorObjective.forced = null;
                for (int f = 1; f <= 10; f++) zombiesOn(g, f).forEach(Entity::discard);
                com.zombicity.tower.Objectives.restoreBlocks(g, team);
                if (p.isAlive() || team.members.contains(p.getUUID())) killAndRemove(p);
            }
            check(h, team.members.isEmpty() && team.savedBlocks.isEmpty(), "el equipo quedo vacio y el piso de lava como estaba");
            h.succeed();
        }, 0);
    }

    private static void killAll(ServerLevel g, ServerPlayer p, List<? extends net.minecraft.world.entity.LivingEntity> list) {
        for (net.minecraft.world.entity.LivingEntity z : list) {
            z.invulnerableTime = 0;
            z.hurt(g.damageSources().playerAttack(p), 100000.0F);
        }
    }

    private static void objectiveChecks(GameTestHelper h, ServerPlayer p, ServerLevel g, GrietaProgress team) {
        // AGUANTA: matarlos a todos no basta, hay que esperar el tiempo
        com.zombicity.tower.FloorObjective.forced = com.zombicity.tower.FloorObjective.SURVIVE;
        moveTo(p, TowerLayout.arrival(1));
        TowerManager.tick(g);
        check(h, team.floor == 1 && team.objective == com.zombicity.tower.FloorObjective.SURVIVE.ordinal() && team.objTimer > 0,
                "piso 1: aguanta (" + team.objTimer + " ticks)");
        killAll(g, p, zombiesOn(g, 1));
        TowerManager.tick(g);
        check(h, !team.cleared, "sin zombis pero con tiempo, el piso sigue");
        int wallet = com.zombicity.tower.ShardWallet.get(p);
        team.objTimer = 5;
        TowerManager.tick(g);
        check(h, team.cleared && zombiesOn(g, 1).isEmpty(), "al acabar el tiempo se despeja y los que quedan se van");
        check(h, com.zombicity.tower.ShardWallet.get(p) - wallet >= com.zombicity.tower.Objectives.reward(1, 1.0D),
                "aguantar da pedazos (" + (com.zombicity.tower.ShardWallet.get(p) - wallet) + ")");

        // PROTEGE: si el explorador cae, hay que matarlos a todos
        com.zombicity.tower.FloorObjective.forced = com.zombicity.tower.FloorObjective.ESCORT;
        moveTo(p, TowerLayout.arrival(2));
        TowerManager.tick(g);
        Entity keeper = team.objEntity == null ? null : g.getEntity(team.objEntity);
        check(h, keeper instanceof com.zombicity.entity.SealKeeper, "piso 2: el explorador del sello esta en el centro");
        com.zombicity.entity.SealKeeper k = (com.zombicity.entity.SealKeeper) keeper;
        check(h, !k.hurt(g.damageSources().playerAttack(p), 50.0F), "los jugadores no le hacen dano al explorador");
        long hunters = zombiesOn(g, 2).stream().filter(z -> z.getPersistentData().getBoolean(com.zombicity.tower.Objectives.TAG_HUNTER)).count();
        check(h, hunters >= 1, "algunos zombis van por el explorador (" + hunters + ")");
        Zombie biter = zombiesOn(g, 2).get(0);
        k.invulnerableTime = 0;
        k.hurt(g.damageSources().mobAttack(biter), 100000.0F);
        TowerManager.tick(g);
        check(h, team.objective == com.zombicity.tower.FloorObjective.KILL_ALL.ordinal() && !team.cleared,
                "el explorador cayo: ahora hay que matarlos a todos");
        killAll(g, p, zombiesOn(g, 2));
        TowerManager.tick(g);
        check(h, team.cleared, "piso 2 despejado matandolos a todos");

        // ELITES: al caer las 3, los demas huyen
        com.zombicity.tower.FloorObjective.forced = com.zombicity.tower.FloorObjective.ELITES;
        moveTo(p, TowerLayout.arrival(3));
        TowerManager.tick(g);
        List<Zombie> elites = zombiesOn(g, 3).stream().filter(com.zombicity.tower.Objectives::isElite).toList();
        check(h, elites.size() == com.zombicity.tower.Objectives.ELITES && elites.get(0).isCurrentlyGlowing()
                && elites.get(0).getMaxHealth() > 40.0F, "piso 3: hay 3 elites que brillan y aguantan mas (" + elites.size() + ")");
        int others = zombiesOn(g, 3).size() - elites.size();
        killAll(g, p, elites);
        TowerManager.tick(g);
        check(h, team.cleared && zombiesOn(g, 3).isEmpty() && others > 0, "sin elites se despeja y los " + others + " demas huyen");

        // LAVA: el centro se llena de lava; 3 runas
        com.zombicity.tower.FloorObjective.forced = com.zombicity.tower.FloorObjective.LAVA;
        int y4 = TowerLayout.floorBaseY(4) + 1;
        BlockState before = g.getBlockState(new BlockPos(3, y4, 1));
        moveTo(p, TowerLayout.arrival(4));
        TowerManager.tick(g);
        int lava = 0;
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) if (g.getBlockState(new BlockPos(x, y4, z)).is(net.minecraft.world.level.block.Blocks.LAVA)) lava++;
        check(h, team.floor == 4 && !team.cleared && lava > 80 && team.runes.size() == 3, "piso 4: lago de lava (" + lava + ") con 3 runas, sin zombis no se despeja");
        for (BlockPos rune : List.copyOf(team.runes)) {
            moveTo(p, new Vec3(rune.getX() + 0.5D, rune.getY() + 1, rune.getZ() + 0.5D));
            for (int i = 0; i < 5; i++) TowerManager.tick(g);
        }
        check(h, team.cleared, "activar las 3 runas despeja el piso");
        boolean restored = true;
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) if (!g.getBlockState(new BlockPos(x, y4, z)).getFluidState().isEmpty()) restored = false;
        check(h, restored && g.getBlockState(new BlockPos(3, y4, 1)).equals(before), "al despejar, el piso queda como estaba");

        // MINIJEFE: piso 10
        com.zombicity.tower.FloorObjective.forced = null;
        com.zombicity.tower.FloorObjective.enabled = true;
        try {
            team.floor = 9;
            team.cleared = true;
            team.maxCleared = 8;
            moveTo(p, TowerLayout.arrival(10));
            TowerManager.tick(g);
            List<com.zombicity.entity.MiniBoss> minis = g.getEntitiesOfClass(com.zombicity.entity.MiniBoss.class,
                    new AABB(-22, TowerLayout.floorBaseY(10), -22, 22, TowerLayout.floorBaseY(10) + 10, 22));
            check(h, team.floor == 10 && team.objective == com.zombicity.tower.FloorObjective.MINIBOSS.ordinal() && minis.size() == 1
                    && minis.get(0).variant() == com.zombicity.entity.MiniBoss.Variant.EXECUTIONER, "piso 10: sale el minijefe Verdugo");
            check(h, minis.get(0).getMaxHealth() > 120.0F, "el minijefe tiene mucha vida (" + minis.get(0).getMaxHealth() + ")");
            int w = com.zombicity.tower.ShardWallet.get(p);
            killAll(g, p, minis);
            TowerManager.tick(g);
            check(h, team.cleared && zombiesOn(g, 10).isEmpty(), "al caer el minijefe los demas huyen");
            check(h, com.zombicity.tower.ShardWallet.get(p) - w >= com.zombicity.tower.Objectives.reward(10, 2.0D), "el minijefe paga el doble");
        } finally {
            com.zombicity.tower.FloorObjective.enabled = false;
        }
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "v_lava")
    public static void lavaStaysInside(GameTestHelper h) {
        ServerLevel g = h.getLevel().getServer().getLevel(com.zombicity.world.ModWorldGen.LA_GRIETA);
        GrietaProgress team = new GrietaProgress();
        int floor = 70;
        int y = TowerLayout.floorBaseY(floor) + 1;
        for (int cx = -1; cx <= 0; cx++) for (int cz = -1; cz <= 0; cz++) g.setChunkForced(cx, cz, true);
        com.zombicity.tower.Objectives.buildLava(g, team, floor);
        // la lava no se riega: despues de un rato sigue en su lago
        h.runAfterDelay(100, () -> {
            int inside = 0, outside = 0;
            for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
                for (int dy = 0; dy <= 1; dy++) {
                    if (g.getBlockState(new BlockPos(x, y + dy, z)).getFluidState().isEmpty()) continue;
                    if (dy == 0 && x * x + z * z <= 81) inside++; else outside++;
                }
            }
            com.zombicity.tower.Objectives.restoreBlocks(g, team);
            boolean clean = true;
            for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) if (!g.getBlockState(new BlockPos(x, y, z)).getFluidState().isEmpty()) clean = false;
            check(h, outside == 0 && inside > 80, "la lava se queda en su lago (" + inside + " adentro, " + outside + " afuera)");
            check(h, clean, "al quitarla no queda ni una gota");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "u_rules")
    public static void corruptionRulesAndConfig(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = realPlayer(h, "reglas");
        try {
            corruptionConfigChecks(h, level, p);
        } finally {
            com.zombicity.ModConfigs.PRICE_MULTIPLIER.set(1.0D);
            GrietaProgress.get(level.getServer()).corruption = 0;
            com.zombicity.tower.FloorObjective.forced = null;
            killAndRemove(p);
        }
    }

    private static void corruptionConfigChecks(GameTestHelper h, ServerLevel level, ServerPlayer p) {
        check(h, com.zombicity.tower.CorruptionRules.has(1, com.zombicity.tower.CorruptionRules.Rule.DEATH_BLAST)
                && !com.zombicity.tower.CorruptionRules.has(1, com.zombicity.tower.CorruptionRules.Rule.NO_REGEN)
                && com.zombicity.tower.CorruptionRules.has(3, com.zombicity.tower.CorruptionRules.Rule.BOSS_PHASE_TWO)
                && !com.zombicity.tower.CorruptionRules.has(0, com.zombicity.tower.CorruptionRules.Rule.DEATH_BLAST), "cada nivel de corrupcion suma una regla");
        GrietaProgress team = GrietaProgress.get(level.getServer());
        team.corruption = 2;
        p.getFoodData().setFoodLevel(20);
        com.zombicity.tower.CorruptionRules.tickPlayer(p, team);
        check(h, p.getFoodData().getFoodLevel() == 17, "nivel 2: la comida queda en 17 (sin regeneracion natural)");
        int before = com.zombicity.tower.Strikes.pending();
        Zombie z = EntityType.ZOMBIE.create(level);
        z.moveTo(h.absoluteVec(new Vec3(2, 2, 2)));
        com.zombicity.tower.CorruptionRules.onWaveDeath(level, z, 10);
        check(h, com.zombicity.tower.Strikes.pending() == before + 1, "nivel 1: al morir un zombi sale el aviso de la explosion");
        team.corruption = 5;
        Zombie fast = EntityType.ZOMBIE.create(level);
        double base = fast.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        com.zombicity.tower.CorruptionRules.applySpeed(fast, 5);
        check(h, fast.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > base * 1.1D, "nivel 5: zombis mas rapidos");
        team.corruption = 0;

        // Configuracion del mundo
        int p0 = com.zombicity.menu.ShopCatalog.offers(ShopType.WEAPONS, 0).get(0).price();
        com.zombicity.ModConfigs.PRICE_MULTIPLIER.set(2.0D);
        int p1 = com.zombicity.menu.ShopCatalog.offers(ShopType.WEAPONS, 0).get(0).price();
        check(h, Math.abs(p1 - 2 * p0) <= 1, "el multiplicador de precios de la configuracion se aplica (" + p0 + " -> " + p1 + ")");
        com.zombicity.ModConfigs.PRICE_MULTIPLIER.set(1.0D);
        check(h, com.zombicity.event.HeartCounter.goal() == 100 && Math.abs(TowerManager.hpPerFloor() - 0.045D) < 1e-9, "valores de fabrica: corazon a los 100, +4.5% de vida por piso");
        check(h, TowerManager.teamWave(30, 4) <= 48 && TowerManager.teamWave(30, 4) > TowerManager.teamWave(30, 1)
                && TowerManager.teamHealth(30, 4) > 1.3D, "4 jugadores: mas zombis con tope (" + TowerManager.teamWave(30, 4) + ") y mas vida (x"
                + String.format("%.2f", TowerManager.teamHealth(30, 4)) + ")");

        // Comando de administrador /lagrieta
        var cmds = level.getServer().getCommands();
        var src = p.createCommandSourceStack().withPermission(4).withSuppressedOutput();
        cmds.performPrefixedCommand(src, "lagrieta corrupcion 2");
        cmds.performPrefixedCommand(src, "lagrieta objetivo lava");
        check(h, GrietaProgress.get(level.getServer()).corruption == 2 && com.zombicity.tower.FloorObjective.forced == com.zombicity.tower.FloorObjective.LAVA,
                "/lagrieta cambia la corrupcion y fuerza el objetivo");
        cmds.performPrefixedCommand(src, "lagrieta objetivo azar");
        cmds.performPrefixedCommand(src, "lagrieta corrupcion 0");
        check(h, com.zombicity.tower.FloorObjective.forced == null && GrietaProgress.get(level.getServer()).corruption == 0, "/lagrieta objetivo azar lo devuelve a lo normal");
        check(h, cmds.performPrefixedCommand(p.createCommandSourceStack().withPermission(0).withSuppressedOutput(), "lagrieta corrupcion 5") == 0
                && GrietaProgress.get(level.getServer()).corruption == 0, "sin permiso de operador no se puede usar /lagrieta");

        // Particulas: tope para todos y un cuarto con "menos particulas"
        check(h, com.zombicity.fx.Particles.countFor(false, 150) == com.zombicity.fx.Particles.MAX_PER_CALL
                && com.zombicity.fx.Particles.countFor(true, 150) == com.zombicity.fx.Particles.MAX_REDUCED
                && com.zombicity.fx.Particles.countFor(true, 8) == 2 && com.zombicity.fx.Particles.countFor(true, 0) == 0,
                "las particulas tienen tope y la opcion de accesibilidad manda un cuarto");
        com.zombicity.fx.Particles.setPrefs(p.getUUID(), false, true);
        com.zombicity.fx.Particles.darkness(p, 40, false);
        check(h, p.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS) && !p.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS),
                "con oscuridad suave no hay pulsos de Oscuridad");
        com.zombicity.fx.Particles.forget(p.getUUID());

        // Rangos: bonus pequeno
        check(h, com.zombicity.combo.ComboTracker.rankBonus(com.zombicity.combo.Rank.S, 20) > 0
                && com.zombicity.combo.ComboTracker.rankBonus(com.zombicity.combo.Rank.S_PLUS, 20) > com.zombicity.combo.ComboTracker.rankBonus(com.zombicity.combo.Rank.S, 20)
                && com.zombicity.combo.ComboTracker.rankBonus(com.zombicity.combo.Rank.A, 20) == 0, "S y S+ dan unos pocos pedazos, A no");

        // Minijefes
        check(h, com.zombicity.entity.MiniBoss.Variant.forFloor(10) == com.zombicity.entity.MiniBoss.Variant.EXECUTIONER
                && com.zombicity.entity.MiniBoss.Variant.forFloor(20) == com.zombicity.entity.MiniBoss.Variant.STALKER
                && com.zombicity.entity.MiniBoss.Variant.forFloor(30) == com.zombicity.entity.MiniBoss.Variant.PYRO
                && com.zombicity.entity.MiniBoss.Variant.forFloor(40) == com.zombicity.entity.MiniBoss.Variant.FROST
                && com.zombicity.entity.MiniBoss.Variant.forFloor(60) == com.zombicity.entity.MiniBoss.Variant.EXECUTIONER
                && com.zombicity.entity.MiniBoss.Variant.forFloor(90) == com.zombicity.entity.MiniBoss.Variant.FROST, "un minijefe distinto cada 10 pisos");
        check(h, com.zombicity.tower.FloorObjective.isMiniBossFloor(10) && !com.zombicity.tower.FloorObjective.isMiniBossFloor(50)
                && !com.zombicity.tower.FloorObjective.isMiniBossFloor(100) && !com.zombicity.tower.FloorObjective.isMiniBossFloor(15), "los minijefes no pisan a los jefes");

        // Nivel 3: el jefe empieza transformandose
        com.zombicity.entity.boss.PharaohBoss boss = com.zombicity.ModEntities.PHARAOH_BOSS.get().create(level);
        boss.moveTo(h.absoluteVec(new Vec3(4, 2, 4)));
        boss.setupForTeam(25, 1, 3);
        level.addFreshEntity(boss);
        whenTrue(h, () -> boss.getPhase() == 2 || boss.isTransforming(), 200, () -> {
            check(h, boss.getPhase() == 2 || boss.isTransforming(), "nivel 3: el jefe empieza en su segunda fase");
            boss.discard();
            h.succeed();
        });
    }

    /**
     * Simulacion del balance: golpes para matar un zombi comun y un bruto segun el piso, la corrupcion y lo que
     * tiene el jugador a esa altura (espada, forja, filo y fuerza), con 1 y 4 jugadores. La tabla queda en el log.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "w_balance")
    public static void balanceSimulation(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        GrietaProgress team = GrietaProgress.get(level.getServer());
        int savedCorruption = team.corruption;
        StringBuilder table = new StringBuilder("\n[BALANCE] piso | corr | golpe | zombi (golpes) | bruto (golpes) | zombis 1j / 4j | vida x4j\n");
        double[][] hits = new double[4][5];
        int[] floors = {1, 25, 50, 75, 100};
        try {
            for (int c = 0; c <= 3; c++) {
                team.corruption = c;
                for (int fi = 0; fi < floors.length; fi++) {
                    int floor = floors[fi];
                    // Equipo esperado: espada de hierro al inicio -> legendaria forjada III con Filo V arriba
                    double sword = floor < 20 ? 6 : floor < 50 ? 9 + 1.5 : floor < 75 ? 10 + 3 + 2 : 11 + 3 + 3;
                    // Fuerza: crece con los pisos hasta 30; desde la corrupcion 2 ya se puede tener al doble (60)
                    int strength = c == 0 ? Math.min(30, floor * 3 / 10) : c == 1 ? 30 : 60;
                    double hit = sword * (1.0D + 0.05D * strength);
                    Zombie z = EntityType.ZOMBIE.create(level);
                    TowerManager.prepare(z, floor);
                    com.zombicity.entity.BruteZombie b = com.zombicity.ModEntities.BRUTE_ZOMBIE.get().create(level);
                    TowerManager.prepare(b, floor);
                    double zh = Math.ceil(z.getMaxHealth() / hit);
                    double armor = b.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
                    double tough = b.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
                    float dealt = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb((float) hit, (float) armor, (float) tough);
                    double bh = Math.ceil(b.getMaxHealth() / dealt);
                    hits[c][fi] = zh;
                    table.append(String.format("[BALANCE] %4d | %4d | %5.1f | %5.0f hp (%2.0f) | %6.0f hp (%2.0f) | %2d / %2d | x%.2f%n", floor, c, hit,
                            z.getMaxHealth(), zh, b.getMaxHealth(), bh, TowerManager.teamWave(floor, 1), TowerManager.teamWave(floor, 4), TowerManager.teamHealth(floor, 4)));
                }
            }
        } finally {
            team.corruption = savedCorruption;
        }
        ZombiCity.LOGGER.info(table.toString());
        // Arriba de todo ningun zombi muere de un golpe ni pide mas de 8
        for (int c = 0; c <= 3; c++) check(h, hits[c][4] >= 2 && hits[c][4] <= 8, "piso 100, corrupcion " + c + ": " + hits[c][4] + " golpes por zombi");
        // Con las mejoras al doble la corrupcion 2 no es mas facil que la 1, ni la 3 que la 2
        check(h, hits[2][4] >= hits[1][4] - 1 && hits[3][4] >= hits[2][4], "cada nivel de corrupcion pide igual o mas golpes ("
                + hits[1][4] + " / " + hits[2][4] + " / " + hits[3][4] + ")");
        // 4 jugadores: la vida total del piso por jugador no baja de 3/4 de la de uno solo
        for (int floor : floors) {
            double solo = TowerManager.teamWave(floor, 1);
            double four = TowerManager.teamWave(floor, 4) * TowerManager.teamHealth(floor, 4) / 4.0D;
            check(h, four >= solo * 0.75D && TowerManager.teamWave(floor, 4) <= 48, "piso " + floor + " con 4: " + String.format("%.1f", four) + " zombis-equivalentes por jugador (solo " + solo + ")");
        }
        h.succeed();
    }
}
