package com.zombicity.test;

import com.zombicity.ModBlocks;
import com.zombicity.ModEntities;
import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.block.GrietaSealBlock;
import com.zombicity.entity.ExplorerEntity;
import com.zombicity.entity.HammerZombie;
import com.zombicity.entity.ShopType;
import com.zombicity.menu.ShopMenu;
import com.zombicity.tower.GrietaProgress;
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

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
        ZombiCity.LOGGER.info("[TEST OK] {}", what);
    }

    private static List<Zombie> zombiesOf(ServerLevel level, ServerPlayer p, int floor) {
        int y = TowerLayout.floorBaseY(floor);
        return level.getEntitiesOfClass(Zombie.class, new AABB(-22, y, -22, 22, y + 8, 22),
                z -> z.isAlive() && TowerManager.isOwnedBy(z, p.getUUID()));
    }

    private static void moveTo(ServerPlayer p, ServerLevel level, Vec3 v) {
        p.teleportTo(level, v.x, v.y, v.z, 0.0F, 0.0F);
    }

    /** Si la losa (y) del piso tiene sellos en su hueco de escalera, devuelve uno. */
    private static BlockPos sealAbove(ServerLevel level, int stairFloor) {
        int y = TowerLayout.floorBaseY(stairFloor + 1);
        for (int x = -16; x <= 16; x++)
            for (int z = -16; z <= 16; z++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos).is(ModBlocks.GRIETA_SEAL.get())) return pos;
            }
        return null;
    }

    /** Como makeMockServerPlayerInLevel, pero con un canal de red simulado (Forge lo necesita al cambiar de dimension). */
    private static ServerPlayer mockPlayer(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "test-grieta"));
        net.minecraft.network.Connection conn = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(conn);
        level.getServer().getPlayerList().placeNewPlayer(conn, player);
        return player;
    }

    @GameTest(template = "empty", timeoutTicks = 2000)
    public static void towerFlow(GameTestHelper h) {
        ServerPlayer p = mockPlayer(h);
        p.setGameMode(GameType.SURVIVAL);
        GrietaTravel.enter(p);
        p.hasChangedDimension(); // el cliente real confirma la llegada; el falso no
        ServerLevel g = p.serverLevel();
        check(h, ModWorldGen.isGrieta(g), "el jugador entra a La Grieta");
        GrietaProgress.Run run = GrietaProgress.get(p.server).run(p.getUUID());
        check(h, run.floor == 0 && run.cleared, "la subida empieza en la isla");
        for (int cx = -2; cx <= 1; cx++)
            for (int cz = -2; cz <= 1; cz++) g.setChunkForced(cx, cz, true);
        waitForTower(h, p, g, run, 0);
    }

    /** Espera a que los chunks de la torre esten activos (en el juego real los activa el jugador). */
    private static void waitForTower(GameTestHelper h, ServerPlayer p, ServerLevel g, GrietaProgress.Run run, int waited) {
        boolean ready = true;
        for (int cx = -2; cx <= 1 && ready; cx++)
            for (int cz = -2; cz <= 1 && ready; cz++)
                ready = g.isPositionEntityTicking(new BlockPos(cx * 16 + 8, 65, cz * 16 + 8));
        if (ready) {
            ZombiCity.LOGGER.info("[TEST OK] torre lista tras {} ticks", waited);
            climb(h, p, g, run);
        } else if (waited > 1500) {
            h.fail("la torre nunca termino de cargar");
        } else {
            h.runAfterDelay(10, () -> waitForTower(h, p, g, run, waited + 10));
        }
    }

    private static void climb(GameTestHelper h, ServerPlayer p, ServerLevel g, GrietaProgress.Run run) {

        // Piso 1
        moveTo(p, g, TowerLayout.arrival(1));
        TowerManager.tick(p);
        check(h, run.floor == 1 && !run.cleared, "al llegar al piso 1 empieza el piso [pos=" + p.position() + " piso=" + TowerLayout.floorAt(p.getY())
                + " run.floor=" + run.floor + " cleared=" + run.cleared + " oleada=" + run.waveSize + "/" + run.wave.size()
                + " entityTicking=" + g.isPositionEntityTicking(new BlockPos(0, 65, 0)) + " zombisCerca=" + g.getEntitiesOfClass(Zombie.class, new AABB(-30, 60, -30, 30, 80, 30)).size() + " creativo=" + p.isCreative() + " vivo=" + p.isAlive() + " nivel=" + p.level().dimension().location() + "]");
        List<Zombie> z1 = zombiesOf(g, p, 1);
        check(h, z1.size() == 4 && run.waveSize == 4, "aparecen 4 zombis en el piso 1 (hay " + z1.size() + ")");
        check(h, zombiesOf(g, p, 2).isEmpty(), "en el piso 2 no hay zombis todavia");
        BlockPos seal1 = sealAbove(g, 1);
        check(h, seal1 != null, "la escalera del piso 1 tiene sello");
        check(h, !GrietaSealBlock.canPass(p, seal1), "el sello no deja pasar con zombis vivos");

        // Saltarse pisos no vale
        moveTo(p, g, TowerLayout.arrival(3));
        TowerManager.tick(p);
        check(h, TowerLayout.floorAt(p.getY()) == 1, "si te cuelas al piso 3 te regresa al 1");

        // Matar zombis: sueltan pedazos de grieta
        z1.forEach(z -> z.hurt(g.damageSources().playerAttack(p), 1000.0F));
        List<ItemEntity> drops = g.getEntitiesOfClass(ItemEntity.class, new AABB(-22, 60, -22, 22, 80, 22));
        check(h, !drops.isEmpty() && drops.stream().allMatch(i -> i.getItem().is(ModItems.GRIETA_SHARD.get())),
                "los zombis solo sueltan Pedazos de Grieta (" + drops.size() + " montones)");
        TowerManager.tick(p);
        check(h, run.cleared && run.maxCleared == 1, "piso 1 despejado");
        check(h, GrietaSealBlock.canPass(p, seal1), "el sello del piso 1 ya deja pasar");

        // Piso 2: el sello de abajo se cierra
        moveTo(p, g, TowerLayout.arrival(2));
        TowerManager.tick(p);
        check(h, run.floor == 2, "sube al piso 2");
        check(h, !GrietaSealBlock.canPass(p, seal1), "no puede volver a bajar");
        moveTo(p, g, TowerLayout.arrival(1));
        TowerManager.tick(p);
        check(h, TowerLayout.floorAt(p.getY()) == 2, "si baja al piso 1 lo regresa al 2");

        // Piso 5: tienda
        zombiesOf(g, p, 2).forEach(Entity::discard);
        run.floor = 4;
        run.cleared = true;
        run.maxCleared = 4;
        moveTo(p, g, TowerLayout.arrival(5));
        TowerManager.tick(p);
        check(h, run.floor == 5 && run.waveSize == 8, "piso 5 nuevo: 8 zombis (" + run.waveSize + ")");
        zombiesOf(g, p, 5).forEach(Entity::discard);
        TowerManager.tick(p);
        Vec3 shop = TowerLayout.shopkeeper(5);
        List<ExplorerEntity> ex = g.getEntitiesOfClass(ExplorerEntity.class, new AABB(shop, shop).inflate(2));
        check(h, ex.size() == 1, "aparece el explorador al despejar el piso 5");
        ExplorerEntity explorer = ex.get(0);
        check(h, explorer.getShopType() == ShopType.WEAPONS && explorer.isShopOpen(), "primera vez: tienda de armas abierta");

        // Tienda cerrada: pagar 10 diamantes
        explorer.setShopOpen(false);
        ShopMenu menu = new ShopMenu(1, p.getInventory(), explorer);
        p.getInventory().add(new ItemStack(Items.DIAMOND, 9));
        check(h, !menu.clickMenuButton(p, ShopMenu.BUTTON_PAY_DIAMONDS), "con 9 diamantes no alcanza");
        p.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        check(h, menu.clickMenuButton(p, ShopMenu.BUTTON_PAY_DIAMONDS) && menu.isOpen() && explorer.isShopOpen(),
                "con 10 diamantes se abre la tienda");
        check(h, p.getInventory().countItem(Items.DIAMOND) == 2, "cobra exactamente 10 diamantes");
        explorer.setShopOpen(false);
        ShopMenu menu2 = new ShopMenu(2, p.getInventory(), explorer);
        p.getInventory().add(new ItemStack(ModItems.RED_DIAMOND.get()));
        check(h, menu2.clickMenuButton(p, ShopMenu.BUTTON_PAY_RED_DIAMOND) && p.getInventory().countItem(ModItems.RED_DIAMOND.get()) == 0,
                "o con 1 diamante rojo");

        // Morir: se reinicia la subida pero se guarda lo desbloqueado
        boolean hurt = p.hurt(g.damageSources().fellOutOfWorld(), 1000.0F);
        check(h, run.floor == 0 && run.maxCleared == 5, "al morir se reinicia la subida y se queda el piso maximo 5 [hurt=" + hurt
                + " vida=" + p.getHealth() + " muerto=" + p.isDeadOrDying() + " floor=" + run.floor + " max=" + run.maxCleared + " nivel=" + p.level().dimension().location() + "]");
        check(h, !explorer.isAlive(), "el explorador se va al terminar la subida");

        // Volver a entrar: pisos ya superados con 1-3 zombis
        ServerPlayer p2 = mockPlayer(h);
        p2.setGameMode(GameType.SURVIVAL);
        GrietaTravel.enter(p2);
        p2.hasChangedDimension();
        GrietaProgress.Run run2 = GrietaProgress.get(p2.server).run(p2.getUUID());
        run2.maxCleared = 5;
        moveTo(p2, g, TowerLayout.arrival(1));
        TowerManager.tick(p2);
        check(h, run2.floor == 1 && run2.waveSize >= 1 && run2.waveSize <= 3, "piso ya superado: " + run2.waveSize + " zombis (1 a 3)");
        zombiesOf(g, p2, 1).forEach(Entity::discard);

        // Martillo: dano de espada de diamante
        HammerZombie hz = ModEntities.HAMMER_ZOMBIE.get().create(g);
        hz.moveTo(0.5, 65, 25.5);
        hz.finalizeSpawn(g, g.getCurrentDifficultyAt(hz.blockPosition()), MobSpawnType.EVENT, null, null);
        g.addFreshEntity(hz);
        check(h, hz.getMainHandItem().is(ModItems.ZOMBIE_HAMMER.get()), "el zombi con martillo lleva su martillo");
        hz.tick(); // el dano del arma se aplica al actualizar el equipo
        double dmg = hz.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        check(h, Math.abs(dmg - 7.0D) < 0.01D, "dano del zombi con martillo = 7 (" + dmg + ")");
        hz.discard();

        // Nieve: se derrite en 5 segundos
        BlockPos snowPos = new BlockPos(0, 65, 26);
        g.setBlockAndUpdate(snowPos, ModBlocks.GRIETA_SNOW.get().defaultBlockState());
        check(h, g.getBlockState(snowPos).is(ModBlocks.GRIETA_SNOW.get()), "se coloca la nieve");
        h.runAfterDelay(105, () -> {
            check(h, g.getBlockState(snowPos).isAir(), "la nieve se derritio a los 5 segundos");
            h.succeed();
        });
    }
}
