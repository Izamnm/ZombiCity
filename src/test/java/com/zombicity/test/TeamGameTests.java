package com.zombicity.test;

import com.zombicity.ModEntities;
import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.entity.ShopType;
import com.zombicity.menu.SwordRoll;
import com.zombicity.tower.FloorEvent;
import com.zombicity.tower.FloorObjective;
import com.zombicity.tower.GrietaProgress;
import com.zombicity.tower.GrietaTeams;
import com.zombicity.tower.LavaField;
import com.zombicity.tower.Objectives;
import com.zombicity.tower.ShardDrops;
import com.zombicity.tower.ShardWallet;
import com.zombicity.tower.TowerManager;
import com.zombicity.world.Arrivals;
import com.zombicity.world.ModWorldGen;
import com.zombicity.world.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.zombicity.test.TowerGameTests.check;
import static com.zombicity.test.TowerGameTests.enterPlayer;
import static com.zombicity.test.TowerGameTests.killAndRemove;
import static com.zombicity.test.TowerGameTests.moveTo;
import static com.zombicity.test.TowerGameTests.realPlayer;

/** Equipos: una torre por equipo, invitaciones, reparto del botin, espadas por jugador, lava y pisos tranquilos. */
@GameTestHolder(ZombiCity.MODID)
@PrefixGameTestTemplate(false)
public class TeamGameTests {

    private static List<Zombie> zombies(ServerLevel g, GrietaProgress team, int floor) {
        int y = TowerLayout.floorBaseY(floor), ox = team.originX();
        return g.getEntitiesOfClass(Zombie.class, new AABB(ox - 22, y, -22, ox + 22, y + TowerLayout.FLOOR_H, 22),
                z -> z.isAlive() && TowerManager.isWaveEntity(z));
    }

    private static void load(ServerLevel g, GrietaProgress team, boolean on) {
        int c = team.originX() >> 4;
        for (int cx = -2; cx <= 1; cx++) for (int cz = -2; cz <= 1; cz++) g.setChunkForced(c + cx, cz, on);
    }

    private static void whenReady(GameTestHelper h, ServerLevel g, Runnable then, int waited, GrietaProgress... teams) {
        boolean ready = true;
        for (GrietaProgress t : teams) {
            int c = t.originX() >> 4;
            for (int cx = -2; cx <= 1; cx++) for (int cz = -2; cz <= 1; cz++) {
                BlockPos pos = new BlockPos((c + cx) * 16 + 8, 65, cz * 16 + 8);
                ready &= g.isPositionEntityTicking(pos) && g.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(pos).toLong());
            }
        }
        if (ready) then.run();
        else if (waited > 1500) h.fail("las torres nunca terminaron de cargar");
        else h.runAfterDelay(10, () -> whenReady(h, g, then, waited + 10, teams));
    }

    private static void killAll(ServerLevel g, ServerPlayer p, List<Zombie> list) {
        for (Zombie z : list) {
            z.invulnerableTime = 0;
            z.hurt(g.damageSources().playerAttack(p), 100000.0F);
        }
    }

    // ------------------------------------------------------------------ dos torres a la vez

    @GameTest(template = "empty", timeoutTicks = 3000, batch = "z1_towers")
    public static void twoTowersAndTeams(GameTestHelper h) {
        GrietaTeams.sharedOverride = false;
        ServerPlayer a = enterPlayer(h, "alba");
        ServerPlayer b = enterPlayer(h, "bruno");
        ServerLevel g = a.serverLevel();
        GrietaProgress ta = GrietaProgress.of(a), tb = GrietaProgress.of(b);
        check(h, ta != tb && ta.slot != tb.slot, "cada jugador tiene su propia torre (" + ta.slot + " y " + tb.slot + ")");
        check(h, ta.owns(a.getX()) && tb.owns(b.getX()) && Math.abs(a.getX() - b.getX()) >= TowerLayout.SPACING - 1, "cada quien llega a su isla");
        load(g, ta, true);
        load(g, tb, true);
        whenReady(h, g, () -> {
            towerSteps(h, a, b, g, ta, tb, () -> {
                GrietaTeams.sharedOverride = true;
                h.succeed();
            });
        }, 0, ta, tb);
    }

    private static void towerSteps(GameTestHelper h, ServerPlayer a, ServerPlayer b, ServerLevel g, GrietaProgress ta, GrietaProgress tb, Runnable done) {
        GrietaTeams teams = GrietaTeams.get(a.server);
        // Las dos torres son iguales
        int same = 0, total = 0;
        for (int y = TowerLayout.BASE_Y - 5; y < TowerLayout.BASE_Y + 45; y += 3) {
            for (int x = -24; x <= 24; x += 3) for (int z = -24; z <= 24; z += 3) {
                total++;
                if (g.getBlockState(new BlockPos(ta.originX() + x, y, z)) == g.getBlockState(new BlockPos(tb.originX() + x, y, z))) same++;
            }
        }
        check(h, same == total && !g.getBlockState(new BlockPos(tb.originX(), TowerLayout.BASE_Y, 10)).isAir(), "las torres son iguales (" + same + "/" + total + ")");

        // Cada una con sus zombis; limpiar una no abre la otra
        moveTo(a, ta.arrival(1));
        moveTo(b, tb.arrival(1));
        TowerManager.tick(g);
        int za = zombies(g, ta, 1).size(), zb = zombies(g, tb, 1).size();
        check(h, ta.floor == 1 && tb.floor == 1 && za == TowerManager.baseWave(1) && zb == za, "cada torre tiene su oleada de un jugador (" + za + " y " + zb + ")");
        killAll(g, a, zombies(g, ta, 1));
        TowerManager.tick(g);
        check(h, ta.cleared && !tb.cleared && zombies(g, tb, 1).size() == zb, "despejar una torre no toca la otra");
        moveTo(a, ta.arrival(2));
        TowerManager.tick(g);
        check(h, ta.floor == 2 && tb.floor == 1 && tb.owns(b.getX()) && TowerLayout.floorAt(b.getY()) == 1, "subir en una no arrastra a los de la otra");
        killAll(g, a, zombies(g, ta, 2));
        TowerManager.tick(g);

        // Invitar: en plena pelea no se puede cambiar de equipo
        check(h, teams.invite(a, b) && !teams.invite(a, b), "se puede invitar (y no spamear)");
        check(h, teams.invitesFor(b.getUUID()).size() == 1, "la invitacion queda pendiente");
        check(h, !teams.accept(b, null) && GrietaProgress.of(b) == tb, "a media pelea no puede cambiar de equipo");
        killAll(g, b, zombies(g, tb, 1));
        TowerManager.tick(g);
        check(h, tb.cleared && tb.maxCleared == 1, "despejo su piso 1");
        check(h, teams.accept(b, "ALBA"), "acepta la invitacion por nombre");
        check(h, GrietaProgress.of(b) == ta && ta.owns(b.getX()) && TowerLayout.floorAt(b.getY()) == 2, "aparece en el piso de su nuevo equipo");
        check(h, tb.floor == 0 && tb.members.isEmpty() && tb.maxCleared == 1, "su torre se reinicio y conserva lo desbloqueado");
        check(h, teams.roster(ta.slot).size() == 2 && teams.roster(ta.slot).get(0).equals(a.getUUID()) && ta.members.size() == 2, "el equipo son 2, con Alba de lider");

        // Con dos: mas zombis, y el invitado tambien avanza en su torre
        moveTo(a, ta.arrival(3));
        TowerManager.tick(g);
        TowerManager.tick(g);
        check(h, ta.teamSize == 2 && zombies(g, ta, 3).size() == TowerManager.teamWave(3, 2) && TowerLayout.floorAt(b.getY()) == 3, "suben juntos al piso 3 con mas zombis");
        killAll(g, a, zombies(g, ta, 3));
        TowerManager.tick(g);
        check(h, ta.maxCleared == 3 && tb.maxCleared == 1, "el piso 3 no le cuenta al invitado en su torre (le falta el 2)");
        tb.maxCleared = 3;
        moveTo(a, ta.arrival(4));
        TowerManager.tick(g);
        killAll(g, a, zombies(g, ta, 4));
        TowerManager.tick(g);
        check(h, ta.maxCleared == 4 && tb.maxCleared == 4, "el 4 si: era el siguiente de su torre");

        // Botin: lo que recoge uno lo cobran los dos, y suma lo mismo que ganaria solo
        ShardWallet.set(a, 0);
        ShardWallet.set(b, 0);
        ta.share = TowerManager.baseWave(4) / (float) TowerManager.teamWave(4, 2);
        for (int i = 0; i < TowerManager.teamWave(4, 2); i++) ShardDrops.payTeam(i % 3 == 0 ? a : b, 1);
        check(h, Math.abs(ShardWallet.get(a) - TowerManager.baseWave(4)) <= 1 && Math.abs(ShardWallet.get(b) - TowerManager.baseWave(4)) <= 1,
                "un piso entero paga a cada uno lo de un jugador solo (" + ShardWallet.get(a) + ", " + ShardWallet.get(b) + " de " + TowerManager.baseWave(4) + ")");

        // Expulsar: solo el lider
        check(h, !teams.kick(b, a.getUUID()), "un invitado no puede expulsar");
        check(h, teams.kick(a, b.getUUID()) && GrietaProgress.of(b) == tb && tb.owns(b.getX()) && !ta.members.contains(b.getUUID()), "el lider lo saca y vuelve a su isla");
        // Volver a entrar y disolver
        a.server.getPlayerList().getPlayers();
        check(h, teams.invite(a, b) && teams.accept(b, null), "se puede volver a invitar");
        ServerPlayer c = realPlayer(h, "carla");
        check(h, !teams.invite(c, b), "no se puede invitar a quien ya esta en otro equipo");
        check(h, teams.invite(b, c), "un invitado tambien puede invitar");
        check(h, teams.accept(c, null) && teams.roster(ta.slot).size() == 3 && !ModWorldGen.isGrieta(c.level()), "Carla entra al equipo desde afuera");
        com.zombicity.world.GrietaTravel.enter(c);
        c.hasChangedDimension();
        check(h, ta.owns(c.getX()) && TowerLayout.floorAt(c.getY()) == 4, "y al entrar a La Grieta aparece con ellos");
        check(h, teams.leave(c) && GrietaProgress.of(c) != ta, "Carla sale del equipo");
        // Su torre nunca se habia creado: se prepara en segundo plano y la lleva en cuanto esta
        TowerGameTests.whenTrue(h, () -> GrietaProgress.of(c).owns(c.getX()), 800, () -> {
            check(h, GrietaProgress.of(c).owns(c.getX()) && GrietaProgress.of(c).members.contains(c.getUUID()) && !ta.members.contains(c.getUUID()), "y llega a su propia torre");
            check(h, teams.leave(a) && GrietaProgress.of(b) == tb && GrietaProgress.of(a) == ta && teams.roster(ta.slot).size() == 1, "el lider disuelve: cada quien a la suya");
            check(h, ta.floor == 4 && ta.members.size() == 1, "la subida del lider sigue donde iba");

            // En la torre equivocada (volando, /tp...): a la suya
            moveTo(b, ta.arrival(4));
            TowerManager.tick(g);
            check(h, tb.owns(b.getX()), "quien se cuela en la torre de otro equipo vuelve a la suya");

            // Guardar y leer
            net.minecraft.nbt.CompoundTag saved = teams.save(new net.minecraft.nbt.CompoundTag());
            check(h, saved.getList("players", net.minecraft.nbt.Tag.TAG_COMPOUND).size() >= 3, "los equipos se guardan con el mundo");

            killAndRemove(a);
            killAndRemove(b);
            killAndRemove(c);
            check(h, ta.floor == 0 && tb.floor == 0 && zombies(g, ta, 4).isEmpty(), "al salir todos, cada torre se reinicia");
            load(g, ta, false);
            load(g, tb, false);
            done.run();
        });
    }

    // ------------------------------------------------------------------ jefe final con 4

    @GameTest(template = "empty", timeoutTicks = 3000, batch = "z2_loot")
    public static void fourPlayersLootAndSwords(GameTestHelper h) {
        GrietaTeams.sharedOverride = false;
        ServerPlayer[] ps = new ServerPlayer[4];
        for (int i = 0; i < 4; i++) ps[i] = enterPlayer(h, "p" + i);
        ServerLevel g = ps[0].serverLevel();
        GrietaTeams teams = GrietaTeams.get(ps[0].server);
        GrietaProgress team = GrietaProgress.of(ps[0]);
        for (int i = 1; i < 4; i++) {
            if (!teams.invite(ps[0], ps[i]) || !teams.accept(ps[i], null)) h.fail("no pudo unirse el jugador " + i);
        }
        ServerPlayer fifth = realPlayer(h, "quinto");
        check(h, !teams.invite(ps[0], fifth), "el equipo se llena con 4");
        fifth.server.getPlayerList().remove(fifth);
        load(g, team, true);
        whenReady(h, g, () -> {
            for (ServerPlayer p : ps) p.getAbilities().invulnerable = true;
            // En su propia torre a p1 solo le falta el jefe final; a los demas les falta todo
            GrietaProgress home1 = teams.progress(teams.homeOf(ps[1])), home2 = teams.progress(teams.homeOf(ps[2]));
            home1.maxCleared = 99;
            team.maxCleared = 99;
            team.floor = 99;
            team.cleared = true;
            moveTo(ps[0], team.arrival(100));
            TowerManager.tick(g);
            TowerManager.tick(g);
            List<com.zombicity.entity.boss.GrietaBoss> bosses = g.getEntitiesOfClass(com.zombicity.entity.boss.GrietaBoss.class,
                    new AABB(team.originX() - 25, TowerLayout.ROOF_Y - 1, -25, team.originX() + 25, TowerLayout.ROOF_Y + 14, 25));
            check(h, team.bossFight && bosses.size() == 1 && Math.abs(bosses.get(0).arenaCenter().x - team.originX()) < 2, "el jefe sale en el centro de SU torre");
            com.zombicity.entity.boss.GrietaBoss boss = bosses.get(0);
            boss.setHealth(1.0F);
            boss.invulnerableTime = 0;
            boss.hurt(g.damageSources().playerAttack(ps[0]), 100000.0F);
            check(h, !boss.isAlive(), "cae la Sombra");
            for (int i = 0; i < 4; i++) {
                ServerPlayer p = ps[i];
                List<ItemEntity> mine = g.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(40), it -> it.getPersistentData().hasUUID("zombicity_loot_for")
                        && it.getPersistentData().getUUID("zombicity_loot_for").equals(p.getUUID()));
                long sword = mine.stream().filter(it -> it.getItem().is(ModItems.SHADOW_SWORD.get())).count();
                long crown = mine.stream().filter(it -> it.getItem().is(ModItems.RIFT_CROWN.get())).count();
                long essence = mine.stream().filter(it -> it.getItem().is(ModItems.BOSS_ESSENCE.get())).count();
                check(h, sword == 1 && crown == 1 && essence == 1, "el jugador " + (i + 1) + " de 4 tiene su Espada de la Sombra, su corona y su esencia");
            }
            // Nadie se lleva lo de otro
            ItemEntity his = g.getEntitiesOfClass(ItemEntity.class, ps[1].getBoundingBox().inflate(40), it -> it.getItem().is(ModItems.SHADOW_SWORD.get())
                    && it.getPersistentData().getUUID("zombicity_loot_for").equals(ps[1].getUUID())).get(0);
            his.setNoPickUpDelay();
            his.playerTouch(ps[0]);
            check(h, !his.isRemoved() && ps[0].getInventory().countItem(ModItems.SHADOW_SWORD.get()) == 0, "la espada de otro no se puede recoger");
            his.playerTouch(ps[1]);
            check(h, his.isRemoved() && ps[1].getInventory().countItem(ModItems.SHADOW_SWORD.get()) == 1, "su duenno si");

            TowerManager.tick(g);
            check(h, team.corruption == 1 && team.maxCleared == 0, "la torre del equipo se corrompe");
            check(h, home1.corruption == 1 && home1.maxCleared == 0, "a quien solo le faltaba el jefe final tambien se le corrompe la suya");
            check(h, home2.corruption == 0 && home2.maxCleared == 0, "a quien le faltaba todo, no: tiene que subir la suya");

            swords(h, g, team, ps);

            g.getEntitiesOfClass(ItemEntity.class, new AABB(team.originX() - 60, 0, -60, team.originX() + 60, 1280, 60)).forEach(Entity::discard);
            team.corruption = 0;
            home1.corruption = 0;
            for (ServerPlayer p : ps) {
                p.getAbilities().invulnerable = false;
                killAndRemove(p);
            }
            load(g, team, false);
            GrietaTeams.sharedOverride = true;
            h.succeed();
        }, 0, team);
    }

    /** Cada jugador tiene su tirada: con 1, 2, 3 o 4 las probabilidades de cada uno son las mismas. */
    private static void swords(GameTestHelper h, ServerLevel g, GrietaProgress team, ServerPlayer[] ps) {
        double expected = SwordRoll.chance(ShopType.WEAPONS, 3, g.getDifficulty(), 0);
        for (int size = 1; size <= 4; size++) {
            int[] got = new int[size];
            int teamHas = 0, tries = 1500;
            for (int t = 0; t < tries; t++) {
                ExplorerEntity e = ModEntities.EXPLORER.get().create(g);
                e.setup(ShopType.WEAPONS, true, 3);
                e.setRollsPerPlayer(true);
                boolean any = false;
                for (int i = 0; i < size; i++) {
                    e.rollFor(ps[i]);
                    SwordRoll.Special s = e.getSpecial(ps[i].getUUID());
                    e.rollFor(ps[i]);
                    if (!s.equals(e.getSpecial(ps[i].getUUID()))) h.fail("abrir la tienda otra vez no debe volver a tirar");
                    if (s.present()) {
                        got[i]++;
                        any = true;
                    }
                }
                if (any) teamHas++;
            }
            boolean fair = true;
            StringBuilder sb = new StringBuilder();
            for (int n : got) {
                fair &= Math.abs(n / (double) tries - expected) < 0.06D;
                sb.append(Math.round(100.0D * n / tries)).append("% ");
            }
            check(h, fair, "espadas con " + size + " jugador(es): cada uno " + sb + "(esperado " + Math.round(expected * 100) + "%), alguien del equipo "
                    + Math.round(100.0D * teamHas / tries) + "%");
        }
        // Comprar la tuya no toca la de los demas, y se guarda con el mundo
        ExplorerEntity e = ModEntities.EXPLORER.get().create(g);
        e.setup(ShopType.WEAPONS, true, 3);
        e.setRollsPerPlayer(true);
        for (ServerPlayer p : ps) e.rollFor(p);
        SwordRoll.Special third = e.getSpecial(ps[2].getUUID());
        e.sellSpecial(ps[0].getUUID());
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        e.saveWithoutId(tag);
        ExplorerEntity copy = ModEntities.EXPLORER.get().create(g);
        copy.load(tag);
        check(h, !copy.getSpecial(ps[0].getUUID()).present() && copy.getSpecial(ps[2].getUUID()).equals(third), "la espada de cada quien se guarda con el mundo");
    }

    // ------------------------------------------------------------------ lava dinamica

    @GameTest(template = "empty", timeoutTicks = 3000, batch = "z3_lava")
    public static void dynamicLava(GameTestHelper h) {
        GrietaTeams.sharedOverride = false;
        ServerPlayer p = enterPlayer(h, "lavandera");
        ServerLevel g = p.serverLevel();
        GrietaProgress team = GrietaProgress.of(p);
        load(g, team, true);
        whenReady(h, g, () -> {
            FloorObjective.forced = FloorObjective.LAVA;
            team.floor = 39;
            team.maxCleared = 38;
            team.cleared = true;
            moveTo(p, team.arrival(40));
            TowerManager.tick(g);
            FloorObjective.forced = null;
            check(h, team.objective == FloorObjective.LAVA.ordinal() && team.runes.size() == 3, "lago de lava en su torre");
            check(h, reachable(g, team), "todas las runas se pueden alcanzar al empezar");

            // Quedarse en una piedra: se agrieta, se hunde y vuelve
            LavaField field = field(team);
            BlockPos stone = field.anyStone();
            moveTo(p, Vec3.atBottomCenterOf(stone.above()));
            p.setOnGround(true);
            for (int i = 0; i < 3; i++) TowerManager.tick(g);
            check(h, g.getBlockState(stone).is(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), "parado en una piedra se agrieta");
            for (int i = 0; i < 4; i++) TowerManager.tick(g);
            check(h, g.getBlockState(stone).is(Blocks.LAVA), "y se hunde");
            // Cae: un golpe y a la orilla (con resistencia al fuego tambien)
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 9999));
            p.invulnerableTime = 0;
            h.runAfterDelay(80, () -> { // (los recien llegados son invulnerables 3 s)
                // (la piedra puede haber vuelto a salir mientras tanto: se hunde otra vez)
                moveTo(p, Vec3.atBottomCenterOf(stone.above()));
                p.setOnGround(true);
                for (int i = 0; i < 40 && !g.getBlockState(stone).is(Blocks.LAVA); i++) TowerManager.tick(g);
                moveTo(p, Vec3.atBottomCenterOf(stone));
                check(h, LavaField.covers(p), "esta sobre el lago");
                // (en la espera pudo alcanzarlo un chorro de fuego: aqui solo se mide la caida)
                p.setHealth(p.getMaxHealth());
                float hp = p.getHealth();
                LavaField.tickPlayers(g);
                double dx = p.getX() - team.originX() - 0.5D, dz = p.getZ() - 0.5D;
                check(h, Math.hypot(dx, dz) > LavaField.R + 1 && g.getFluidState(p.blockPosition()).isEmpty() && g.noCollision(p), "la lava lo escupe a la orilla");
                check(h, p.isAlive() && p.getHealth() < hp && p.getHealth() >= hp - LavaField.fallDamage(40) - 0.1F, "caer duele una vez y no mata (" + hp + " -> " + p.getHealth() + ")");
                p.setHealth(p.getMaxHealth());
                for (int i = 0; i < 13; i++) TowerManager.tick(g);
                check(h, g.getBlockState(stone).is(Blocks.POLISHED_BLACKSTONE_BRICKS), "la piedra vuelve a salir");

                // Reinicio del servidor a medio cruce
                net.minecraft.nbt.CompoundTag saved = team.save(new net.minecraft.nbt.CompoundTag());
                check(h, saved.getList("savedBlocks", net.minecraft.nbt.Tag.TAG_COMPOUND).size() > 200, "lo que cambio el lago queda guardado");
                restart(team);
                TowerManager.tick(g);
                check(h, field(team) != null && team.objLeft == 3 && team.runes.size() == 3 && !team.cleared, "tras un reinicio el cruce empieza de nuevo");

                // Con cada runa cambia el camino y siempre se puede llegar a las que faltan
                for (int k = 0; k < 3; k++) {
                    BlockPos rune = team.runes.get(k);
                    moveTo(p, Vec3.atBottomCenterOf(rune.above()));
                    for (int i = 0; i < 4; i++) TowerManager.tick(g);
                    if (k == 2) break;
                    check(h, team.objLeft == 2 - k && reachable(g, team), "con " + (k + 1) + " runa(s) el camino cambia y se puede llegar a las demas");
                    moveTo(p, new Vec3(team.originX() + 0.5D, rune.getY() + 1, 0.5D));
                    for (int i = 0; i < 25; i++) TowerManager.tick(g);
                    check(h, reachable(g, team), "cuando se hunde el camino viejo, el nuevo sigue sirviendo");
                    check(h, team.floor == 40 && p.isAlive(), "sigue en el piso");
                }
                check(h, team.cleared && team.savedBlocks.isEmpty(), "las 3 runas despejan el piso");
                boolean dry = true;
                int y = TowerLayout.floorBaseY(40) + 1;
                for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) dry &= g.getFluidState(new BlockPos(team.originX() + x, y, z)).isEmpty();
                check(h, dry, "no queda ni una gota de lava");
                killAndRemove(p);
                load(g, team, false);
                GrietaTeams.sharedOverride = true;
                h.succeed();
            });
        }, 0, team);
    }

    // ------------------------------------------------------------------ entrar sin congelar el servidor

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "z7_arrive")
    public static void arriveWithoutFreezing(GameTestHelper h) {
        GrietaTeams.sharedOverride = false;
        ServerPlayer a = realPlayer(h, "primera"), b = realPlayer(h, "arrepentido");
        ServerLevel from = a.serverLevel(), g = a.server.getLevel(ModWorldGen.LA_GRIETA);
        GrietaProgress team = GrietaProgress.of(a);
        check(h, !Arrivals.isReady(g, team), "su torre todavia no existe");
        long t0 = System.nanoTime();
        Arrivals.request(a);
        Arrivals.request(b);
        long ms = (System.nanoTime() - t0) / 1000000;
        check(h, Arrivals.isWaiting(a) && !ModWorldGen.isGrieta(a.level()), "el portal no congela el juego: se queda esperando (" + ms + " ms)");
        moveTo(b, b.position().add(9, 0, 0));
        TowerGameTests.whenTrue(h, () -> ModWorldGen.isGrieta(a.level()), 800, () -> {
            check(h, ModWorldGen.isGrieta(a.level()) && team.owns(a.getX()) && team.members.contains(a.getUUID()), "cruza cuando su isla esta lista");
            check(h, !Arrivals.isWaiting(b) && b.level() == from, "si te alejas del portal ya no entras");
            check(h, a.mainSupportingBlockPos.isEmpty(), "ya no recuerda el suelo del otro mundo (cargaria un chunk lejano)");
            a.hasChangedDimension();
            Arrivals.requestExit(a);
            check(h, ModWorldGen.isGrieta(a.level()), "la salida no cruza a mitad del tick");
            h.runAfterDelay(3, () -> {
                check(h, !ModWorldGen.isGrieta(a.level()) && a.isAlive() && !team.members.contains(a.getUUID()), "y sale al terminar el tick");
                a.hasChangedDimension();
                killAndRemove(a);
                killAndRemove(b);
                GrietaTeams.sharedOverride = true;
                h.succeed();
            });
        });
    }

    // ------------------------------------------------------------------ sin spoilers

    @GameTest(template = "empty", timeoutTicks = 200, batch = "z6_spoilers")
    public static void noSpoilersBeforeEntering(GameTestHelper h) {
        GrietaTeams.sharedOverride = false;
        ServerPlayer a = realPlayer(h, "nueva"), b = realPlayer(h, "nuevo");
        GrietaTeams teams = GrietaTeams.get(a.server);
        check(h, !GrietaTeams.hasEntered(a) && !GrietaTeams.hasEntered(b), "nadie ha entrado todavia");
        check(h, teams.invite(a, b) && teams.accept(b, null), "se puede armar el equipo antes de entrar");
        for (String key : List.of("shared", "invited", "busy", "busy_other", "you_joined", "you_left", "disbanded", "kicked_you")) {
            check(h, key(GrietaTeams.text(b, key)).equals("zombicity.team." + key + ".plain"), "sin spoilers: " + key);
        }
        com.zombicity.world.GrietaTravel.enter(a);
        a.hasChangedDimension();
        check(h, GrietaTeams.hasEntered(a) && key(GrietaTeams.text(a, "you_joined")).equals("zombicity.team.you_joined"), "al entrar ya sale todo");
        check(h, !GrietaTeams.hasEntered(b), "que entre un companero no le cuenta nada al otro");
        var news = com.zombicity.event.AdvancementNews.audience(a);
        check(h, news.contains(a) && !news.contains(b), "los logros del mod solo se anuncian a quienes ya entraron");
        check(h, a.server.getAdvancements().getAllAdvancements().stream().filter(x -> x.getId().getNamespace().equals(ZombiCity.MODID) && x.getDisplay() != null)
                .noneMatch(x -> x.getDisplay().shouldAnnounceChat()), "ningun logro del mod se anuncia a todo el servidor");
        com.zombicity.world.GrietaTravel.exit(a);
        a.hasChangedDimension();
        check(h, !com.zombicity.world.ModWorldGen.isGrieta(a.level()) && GrietaTeams.hasEntered(a), "al salir se sigue acordando");
        killAndRemove(a);
        killAndRemove(b);
        GrietaTeams.sharedOverride = true;
        h.succeed();
    }

    private static String key(net.minecraft.network.chat.Component c) {
        return ((net.minecraft.network.chat.contents.TranslatableContents) c.getContents()).getKey();
    }

    // ------------------------------------------------------------------ trampas y cosas de varios jugadores

    @GameTest(template = "empty", timeoutTicks = 3000, batch = "z5_fair")
    public static void bucketsShopAndGhoul(GameTestHelper h) {
        GrietaTeams.sharedOverride = false;
        ServerPlayer a = enterPlayer(h, "cubeta"), b = enterPlayer(h, "vecina");
        ServerLevel g = a.serverLevel();
        GrietaTeams teams = GrietaTeams.get(a.server);
        check(h, teams.invite(a, b) && teams.accept(b, null), "forman equipo");
        GrietaProgress team = GrietaProgress.of(a);
        load(g, team, true);
        whenReady(h, g, () -> {
            var hit = new net.minecraft.world.phys.BlockHitResult(a.position(), net.minecraft.core.Direction.UP, a.blockPosition().below(), false);
            var water = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WATER_BUCKET);
            check(h, net.minecraftforge.event.ForgeEventFactory.onBucketUse(a, g, water, hit).getResult() == net.minecraft.world.InteractionResult.FAIL,
                    "los cubos no funcionan en La Grieta (no se puede apagar la lava)");

            ExplorerEntity e = ModEntities.EXPLORER.get().create(g);
            e.moveTo(a.getX(), a.getY(), a.getZ());
            e.setup(ShopType.FOOD, false, 0);
            g.addFreshEntity(e);
            var diamonds = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 10);
            a.getInventory().add(diamonds.copy());
            b.getInventory().add(diamonds.copy());
            var ma = new com.zombicity.menu.ShopMenu(1, a.getInventory(), e);
            var mb = new com.zombicity.menu.ShopMenu(1, b.getInventory(), e);
            check(h, !mb.isOpen() && ma.clickMenuButton(a, com.zombicity.menu.ShopMenu.BUTTON_PAY_DIAMONDS), "uno paga la entrada de la tienda");
            mb.clickMenuButton(b, com.zombicity.menu.ShopMenu.BUTTON_PAY_DIAMONDS);
            check(h, mb.isOpen() && b.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 10, "al companero se le abre sin cobrarle otra vez");

            var boat = new net.minecraft.world.entity.vehicle.Boat(g, a.getX(), a.getY(), a.getZ());
            g.addFreshEntity(boat);
            check(h, !e.startRiding(boat) && !e.canBeLeashed(a), "al explorador no se lo pueden llevar");
            boat.discard();
            e.discard();

            var mini = ModEntities.MINI_BOSS.get().create(g);
            mini.moveTo(a.getX() + 3, a.getY(), a.getZ());
            g.addFreshEntity(mini);
            var ghoul = ModEntities.SHADE_GHOUL.get().create(g);
            ghoul.moveTo(a.getX() + 3, a.getY(), a.getZ());
            ghoul.setOwner(a);
            g.addFreshEntity(ghoul);
            mini.setHealth(mini.getMaxHealth());
            float hp = mini.getHealth();
            ghoul.doHurtTarget(mini);
            check(h, mini.isAlive() && mini.getHealth() < hp && mini.getHealth() >= hp - 15.1F, "el necrofago le pega 15 a un minijefe, no lo mata de un toque (" + hp + " -> " + mini.getHealth() + ")");
            mini.discard();
            ghoul.discard();
            killAndRemove(a);
            killAndRemove(b);
            load(g, team, false);
            GrietaTeams.sharedOverride = true;
            h.succeed();
        }, 0, team);
    }

    private static LavaField field(GrietaProgress team) {
        try {
            var f = GrietaProgress.class.getDeclaredField("lava");
            f.setAccessible(true);
            return (LavaField) f.get(team);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void restart(GrietaProgress team) {
        try {
            var f = GrietaProgress.class.getDeclaredField("lava");
            f.setAccessible(true);
            f.set(team, null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Saltando de piedra en piedra (hueco de hasta 2 bloques), desde la orilla se llega a todas las runas que faltan. */
    private static boolean reachable(ServerLevel g, GrietaProgress team) {
        int y = TowerLayout.floorBaseY(team.floor) + 1, ox = team.originX();
        java.util.Set<Long> solid = new java.util.HashSet<>(), seen = new java.util.HashSet<>();
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) {
            BlockPos pos = new BlockPos(ox + x, y, z);
            if (!g.getFluidState(pos).isEmpty()) continue;
            boolean shore = x * x + z * z > LavaField.R * LavaField.R;
            if (!shore && g.getBlockState(pos).isAir()) continue;
            long key = BlockPos.asLong(x, 0, z);
            solid.add(key);
            if (shore && x * x + z * z <= 110) {
                seen.add(key);
                queue.add(new int[]{x, z});
            }
        }
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 10) continue;
                long key = BlockPos.asLong(c[0] + dx, 0, c[1] + dz);
                if (solid.contains(key) && seen.add(key)) queue.add(new int[]{c[0] + dx, c[1] + dz});
            }
        }
        for (int i = 0; i < team.runes.size(); i++) {
            BlockPos r = team.runes.get(i);
            if (team.runeProgress[i] < LavaField.RUNE_TICKS && !seen.contains(BlockPos.asLong(r.getX() - ox, 0, r.getZ()))) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ pisos tranquilos

    @GameTest(template = "empty", timeoutTicks = 100, batch = "z4_calm")
    public static void calmFloors(GameTestHelper h) {
        var random = h.getLevel().random;
        boolean event = FloorEvent.enabled, objective = FloorObjective.enabled;
        FloorEvent.enabled = FloorObjective.enabled = true;
        try {
            double special = 0;
            int runs = 200, longest = 0;
            for (int run = 0; run < runs; run++) {
                int calm = 0, streak = 0;
                for (int floor = 1; floor <= 100; floor++) {
                    boolean quiet = calm > 0 || FloorObjective.isCalmFloor(floor);
                    FloorObjective o = FloorObjective.roll(random, floor, quiet);
                    FloorEvent e = o != FloorObjective.KILL_ALL ? FloorEvent.NONE : FloorEvent.roll(random, floor, quiet);
                    boolean odd = o != FloorObjective.KILL_ALL || e != FloorEvent.NONE;
                    if (odd && o != FloorObjective.MINIBOSS && (floor % 5 == 0 || floor == 24 || floor == 49 || floor == 74 || floor == 99)) {
                        h.fail("el piso " + floor + " deberia ser tranquilo");
                    }
                    if (odd && calm > 0 && o != FloorObjective.MINIBOSS) h.fail("despues de un piso especial van 2 tranquilos");
                    if (odd) special++;
                    streak = odd ? streak + 1 : 0;
                    longest = Math.max(longest, streak);
                    if (odd) calm = 2;
                    else if (calm > 0) calm--;
                }
            }
            special /= runs;
            check(h, special > 18 && special < 40, "de 100 pisos, " + Math.round(special) + " tienen evento, objetivo o minijefe (los demas son normales)");
            check(h, longest <= 2, "nunca hay mas de 2 pisos especiales seguidos (" + longest + ")");
            check(h, LavaField.emberValue(50) >= 1 && Objectives.reward(50, 1.5D) > LavaField.emberValue(50) * 4, "las brasas son un extra, no el premio");
        } finally {
            FloorEvent.enabled = event;
            FloorObjective.enabled = objective;
        }
        h.succeed();
    }
}
