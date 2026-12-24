package com.zombicity.entity.boss;

import com.zombicity.ModItems;
import com.zombicity.ModSounds;
import com.zombicity.entity.Caster;
import com.zombicity.entity.RuneCircle;
import com.zombicity.entity.SummonRise;
import com.zombicity.tower.TowerManager;
import com.zombicity.world.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Base de los jefes de la torre:
 * - Barra de jefe propia (el cliente la dibuja con su marco e icono).
 * - Fase 2 al bajar de la mitad de vida: se transforma (invulnerable un momento) y ataca mas seguido.
 * - Ataques con aviso: un circulo en el piso marca donde va a pegar; si te sales a tiempo, no te pega.
 * - Esbirros que salen del piso y se deshacen cuando el jefe muere.
 * - Risa malvada, muerte larga con explosiones de luz.
 */
public abstract class GrietaBoss extends Zombie implements Caster {
    private static final EntityDataAccessor<Boolean> CASTING = SynchedEntityData.defineId(GrietaBoss.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(GrietaBoss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRANSFORM = SynchedEntityData.defineId(GrietaBoss.class, EntityDataSerializers.INT);
    public static final int TRANSFORM_TICKS = 60;
    public static final int DEATH_TICKS = 50;

    private final ServerBossEvent bar;

    public ServerBossEvent bossEvent() {
        return bar;
    }
    protected int cooldown = 60;
    protected int castLeft;
    protected int attack = -1;
    private int laughCooldown;
    private final List<Strike> strikes = new ArrayList<>();
    protected final List<UUID> minions = new ArrayList<>();

    /** Golpe con aviso: un circulo aparece en el piso y al terminar la cuenta pega a quien siga adentro. */
    public record Strike(Vec3 pos, float radius, float damage, int color, Consumer<Player> extra, int[] left) {}

    protected GrietaBoss(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        bar = new ServerBossEvent(type.getDescription(), kind().barColor, BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setDarkenScreen(kind() == BossKind.SHADE);
        xpReward = 200;
        setPersistenceRequired();
    }

    public abstract BossKind kind();

    /** Elige y empieza un ataque. Devuelve cuantos ticks dura el hechizo (0 = instantaneo). */
    protected abstract int startAttack(List<Player> targets);

    /** Cada tick de un hechizo; {@code left} baja hasta 0 (el ultimo tick). */
    protected abstract void castTick(int attack, int left, List<Player> targets);

    /** Lanza ya un ataque concreto (lo usan las pruebas y el recorrido de capturas). */
    public void castNow(int which, int duration) {
        attack = which;
        castLeft = duration;
        entityData.set(CASTING, true);
        cooldown = duration + 200;
    }

    /** Ticks entre ataques en la fase 1. */
    protected int baseCooldown() {
        return 70;
    }

    /** Al entrar a la fase 2 (despues de la transformacion). */
    protected void onPhaseTwo() {}

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CASTING, false);
        entityData.define(PHASE, 1);
        entityData.define(TRANSFORM, 0);
    }

    @Override
    public boolean isCasting() {
        return entityData.get(CASTING) || entityData.get(TRANSFORM) > 0;
    }

    @Override
    public int spellColor() {
        return kind().color;
    }

    public int getPhase() {
        return entityData.get(PHASE);
    }

    public boolean isTransforming() {
        return entityData.get(TRANSFORM) > 0;
    }

    // ------------------------------------------------------------------ reglas de jefe

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    public void setBaby(boolean baby) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isTransforming()) {
            if (!level().isClientSide && source.getEntity() instanceof Player) {
                playSound(SoundEvents.ANVIL_LAND, 0.6F, 1.6F);
            }
            return false;
        }
        // Ni sus esbirros, ni sus propios hechizos, ni otros monstruos le hacen dano
        Entity attacker = source.getEntity();
        if (attacker == this || (attacker instanceof Enemy && !(attacker instanceof Player) && !(attacker instanceof com.zombicity.entity.Ally))) return false;
        if (source.is(DamageTypes.IN_WALL)) {
            backToArena();
            return false;
        }
        if (source.is(DamageTypes.DROWN) || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH)) return false;
        return super.hurt(source, reduceDamage(source, amount));
    }

    /** Para que cada jefe pueda tener escudos o resistencias propias. */
    protected float reduceDamage(DamageSource source, float amount) {
        return amount;
    }

    // ------------------------------------------------------------------ preparacion

    /**
     * Ajusta la vida al equipo: +60% por cada jugador extra, la dificultad y la corrupcion (Nueva partida+).
     */
    /** Grieta Corrupta (nivel 3+): empieza transformandose a su segunda fase. */
    private boolean startEnraged;

    public void setupForTeam(int floor, int teamSize, int corruption) {
        startEnraged = com.zombicity.tower.CorruptionRules.has(corruption, com.zombicity.tower.CorruptionRules.Rule.BOSS_PHASE_TWO);
        getPersistentData().putBoolean(TowerManager.TAG_WAVE, true);
        getPersistentData().putInt(TowerManager.TAG_FLOOR, floor);
        AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
        double mult = (1.0D + com.zombicity.ModConfigs.d(com.zombicity.ModConfigs.BOSS_HP_PER_PLAYER) * Math.max(0, teamSize - 1))
                * TowerManager.difficultyHealth(level().getDifficulty())
                * TowerManager.corruptionHealth(corruption);
        if (hp != null) hp.setBaseValue(hp.getBaseValue() * mult);
        AttributeInstance dmg = getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() * (1.0D + com.zombicity.ModConfigs.d(com.zombicity.ModConfigs.CORRUPTION_DAMAGE) * corruption));
        AttributeInstance reinforce = getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (reinforce != null) reinforce.setBaseValue(0.0D);
        setCanPickUpLoot(false);
        setHealth(getMaxHealth());
    }

    public int floor() {
        int f = getPersistentData().getInt(TowerManager.TAG_FLOOR);
        return f > 0 ? f : kind().floor;
    }

    /** Centro de la torre en la que esta (cada equipo tiene la suya). */
    protected int originX() {
        return TowerLayout.originX(TowerLayout.slotAt(getX()));
    }

    /** Centro de la arena: el piso del jefe, delante del altar de salida. */
    public Vec3 arenaCenter() {
        return new Vec3(originX() + 0.5D, TowerLayout.floorBaseY(floor()) + 1, 4.5D);
    }

    protected void backToArena() {
        Vec3 c = arenaCenter();
        teleportTo(c.x, c.y, c.z);
        if (level() instanceof ServerLevel server) {
            com.zombicity.fx.Particles.send(server, ParticleTypes.REVERSE_PORTAL, c.x, c.y + 1, c.z, 40, 0.5D, 1.0D, 0.5D, 0.1D);
        }
    }

    // ------------------------------------------------------------------ cerebro

    public List<Player> targets() {
        List<Player> list = new ArrayList<>();
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(40.0D, 14.0D, 40.0D))) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()) list.add(p);
        }
        return list;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        tickStrikes(level);
        List<Player> targets = targets();
        updateBar(level);
        if (laughCooldown > 0) laughCooldown--;

        if (tickCount % 20 == 0 && ModWorldGenCheck.inGrieta(level)) {
            Vec3 c = arenaCenter();
            double dx = getX() - originX(), dz = getZ();
            if (dx * dx + dz * dz > (TowerLayout.R - 3) * (TowerLayout.R - 3) || getY() < c.y - 3) backToArena();
        }

        int transform = entityData.get(TRANSFORM);
        if (transform > 0) {
            entityData.set(TRANSFORM, transform - 1);
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (transform % 4 == 0) {
                com.zombicity.fx.Particles.send(level, new DustParticleOptions(colorVec(), 2.0F), getX(), getY(0.5D), getZ(), 20, 1.0D, 1.5D, 1.0D, 0.0D);
                com.zombicity.fx.Particles.send(level, ParticleTypes.LARGE_SMOKE, getX(), getY(0.5D), getZ(), 6, 0.6D, 1.0D, 0.6D, 0.05D);
            }
            if (transform == 1) {
                entityData.set(PHASE, 2);
                onPhaseTwo();
            }
            return;
        }
        if (getPhase() == 1 && (getHealth() < getMaxHealth() * 0.5F || startEnraged)) {
            startEnraged = false;
            entityData.set(TRANSFORM, TRANSFORM_TICKS);
            entityData.set(CASTING, false);
            castLeft = 0;
            laugh(true);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.2F, 0.8F);
            return;
        }

        if (castLeft > 0) {
            castLeft--;
            getNavigation().stop();
            setDeltaMovement(getDeltaMovement().multiply(0.2D, 1.0D, 0.2D));
            if (!targets.isEmpty()) getLookControl().setLookAt(targets.get(0), 30.0F, 30.0F);
            castTick(attack, castLeft, targets);
            if (castLeft == 0) entityData.set(CASTING, false);
        } else if (--cooldown <= 0 && !targets.isEmpty()) {
            int dur = startAttack(targets);
            castLeft = dur;
            if (dur > 0) entityData.set(CASTING, true);
            else castTick(attack, 0, targets);
            cooldown = (int) (baseCooldown() * (getPhase() == 2 ? 0.65F : 1.0F)) + dur;
        }
    }

    private void updateBar(ServerLevel level) {
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
        for (ServerPlayer p : level.players()) {
            boolean near = p.distanceToSqr(this) < 64 * 64 && Math.abs(p.getY() - getY()) < 16;
            boolean has = bar.getPlayers().contains(p);
            if (near && !has) bar.addPlayer(p);
            else if (!near && has) bar.removePlayer(p);
        }
    }

    public Vector3f colorVec() {
        int c = kind().color;
        return new Vector3f(((c >> 16) & 255) / 255.0F, ((c >> 8) & 255) / 255.0F, (c & 255) / 255.0F);
    }

    // ------------------------------------------------------------------ herramientas para los ataques

    /** Marca el piso y pega a los que sigan adentro del circulo despues de {@code delay} ticks. */
    public void strike(Vec3 pos, float radius, int delay, float damage, int color, Consumer<Player> extra) {
        strike(pos, radius, delay, damage, color, extra, true);
    }

    /** {@code telegraph}: false si el aviso ya lo dibuja otro (un anillo o una linea entera). */
    public void strike(Vec3 pos, float radius, int delay, float damage, int color, Consumer<Player> extra, boolean telegraph) {
        if (!(level() instanceof ServerLevel server)) return;
        if (telegraph) RuneCircle.spawn(server, pos.x, pos.y + 0.02D, pos.z, radius, color, delay + 6);
        strikes.add(new Strike(pos, radius, damage, color, extra, new int[]{delay}));
    }

    private void tickStrikes(ServerLevel level) {
        Iterator<Strike> it = strikes.iterator();
        while (it.hasNext()) {
            Strike s = it.next();
            if (--s.left()[0] > 0) continue;
            it.remove();
            onStrike(level, s);
            AABB box = new AABB(s.pos(), s.pos()).inflate(s.radius() + 0.5D, 2.5D, s.radius() + 0.5D);
            for (Player p : level.getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
                double dx = p.getX() - s.pos().x, dz = p.getZ() - s.pos().z;
                if (dx * dx + dz * dz > (s.radius() + 0.3D) * (s.radius() + 0.3D)) continue;
                p.invulnerableTime = 0;
                p.hurt(damageSources().indirectMagic(this, this), s.damage());
                if (s.extra() != null) s.extra().accept(p);
            }
        }
    }

    /** Particulas y sonido cuando pega un golpe con aviso (cada jefe lo cambia). */
    protected void onStrike(ServerLevel level, Strike s) {
        Vec3 p = s.pos();
        com.zombicity.fx.Particles.send(level, new DustParticleOptions(colorVec(), 2.0F), p.x, p.y + 0.5D, p.z, 30, s.radius() * 0.5D, 0.6D, s.radius() * 0.5D, 0.0D);
        com.zombicity.fx.Particles.send(level, ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.2D, p.z, 20, s.radius() * 0.4D, 0.1D, s.radius() * 0.4D, 0.08D);
        level.playSound(null, p.x, p.y, p.z, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.0F, 0.8F);
    }

    public int livingMinions() {
        if (!(level() instanceof ServerLevel server)) return minions.size();
        minions.removeIf(id -> {
            Entity e = server.getEntity(id);
            return e == null || !e.isAlive();
        });
        return minions.size();
    }

    /** Esbirros que salen del piso alrededor del jefe (no sueltan nada y se deshacen con el). */
    public int summon(EntityType<? extends Zombie> type, int count, int max, double radius) {
        if (!(level() instanceof ServerLevel server)) return 0;
        int made = 0;
        int room = max - livingMinions();
        for (int i = 0; i < count && made < room; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = 3.0D + random.nextDouble() * radius;
            double x = getX() + Math.cos(a) * r, z = getZ() + Math.sin(a) * r;
            double lx = x - originX();
            if (lx * lx + z * z > 17 * 17) {
                x = originX() + lx * 0.6D;
                z *= 0.6D;
            }
            int y = TowerLayout.floorBaseY(floor()) + 1;
            BlockPos spot = BlockPos.containing(x, y, z);
            if (!server.getBlockState(spot).isAir() || !server.getBlockState(spot.above()).isAir()) continue;
            Zombie zombie = type.create(server);
            if (zombie == null) continue;
            zombie.moveTo(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
            zombie.finalizeSpawn(server, server.getCurrentDifficultyAt(spot), MobSpawnType.MOB_SUMMONED, null, null);
            if (zombie.isBaby()) zombie.setBaby(false);
            if (zombie.getVehicle() != null) {
                Entity v = zombie.getVehicle();
                zombie.stopRiding();
                v.discard();
            }
            TowerManager.prepare(zombie, floor());
            zombie.getPersistentData().putUUID(SummonRise.TAG_SUMMONER, getUUID());
            SummonRise.start(zombie, spot.getY());
            RuneCircle.spawn(server, spot.getX() + 0.5D, spot.getY() + 0.02D, spot.getZ() + 0.5D, 1.0F, kind().color, SummonRise.RISE_TICKS + 10);
            server.addFreshEntity(zombie);
            if (!targets().isEmpty()) zombie.setTarget(targets().get(random.nextInt(targets().size())));
            minions.add(zombie.getUUID());
            made++;
        }
        if (made > 0) server.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.4F, 0.6F);
        return made;
    }

    public void dispelMinions() {
        if (!(level() instanceof ServerLevel server)) return;
        for (UUID id : minions) {
            Entity e = server.getEntity(id);
            if (e instanceof LivingEntity living && living.isAlive()) {
                com.zombicity.fx.Particles.send(server, ParticleTypes.SOUL, e.getX(), e.getY(0.5D), e.getZ(), 15, 0.3D, 0.6D, 0.3D, 0.03D);
                living.kill();
            }
        }
        minions.clear();
    }

    /** Risa malvada (se oye en todo el piso). */
    public void laugh(boolean force) {
        if (!(level() instanceof ServerLevel server) || (!force && laughCooldown > 0)) return;
        laughCooldown = 120;
        server.playSound(null, getX(), getY(), getZ(), ModSounds.BOSS_LAUGH.get(), SoundSource.HOSTILE, 4.0F, kind().laughPitch);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.5F);
        com.zombicity.fx.Particles.send(server, new DustParticleOptions(colorVec(), 1.5F), getX(), getEyeY(), getZ(), 25, 0.4D, 0.3D, 0.4D, 0.0D);
    }

    // ------------------------------------------------------------------ muerte

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            dispelMinions();
            bar.setProgress(0.0F);
            strikes.clear();
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 2.0F, 0.7F);
        }
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (level() instanceof ServerLevel server) {
            if (deathTime % 5 == 0) {
                double ox = (random.nextDouble() - 0.5D) * getBbWidth() * 2, oz = (random.nextDouble() - 0.5D) * getBbWidth() * 2;
                com.zombicity.fx.Particles.send(server, ParticleTypes.EXPLOSION, getX() + ox, getY(random.nextDouble()), getZ() + oz, 1, 0, 0, 0, 0);
                com.zombicity.fx.Particles.send(server, new DustParticleOptions(colorVec(), 2.5F), getX(), getY(0.5D), getZ(), 30, 1.0D, 1.5D, 1.0D, 0.0D);
                server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.6F, 1.4F);
            }
            if (deathTime >= DEATH_TICKS) {
                com.zombicity.fx.Particles.send(server, ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.5D), getZ(), 1, 0, 0, 0, 0);
                com.zombicity.fx.Particles.send(server, ParticleTypes.END_ROD, getX(), getY(0.5D), getZ(), 80, 0.5D, 1.0D, 0.5D, 0.3D);
                bar.removeAllPlayers();
                remove(RemovalReason.KILLED);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        bar.removeAllPlayers();
    }

    /** Lo que suelta: pedazos (sin parpadear), diamantes rojos y una esencia de jefe para la forja. */
    public List<ItemStack> bossLoot(int corruption) {
        List<ItemStack> loot = new ArrayList<>();
        int shards = kind().shards * (1 + corruption);
        while (shards > 0) {
            int n = Math.min(64, shards);
            loot.add(new ItemStack(ModItems.GRIETA_SHARD.get(), n));
            shards -= n;
        }
        // En la Grieta Corrupta (NG+) los diamantes rojos se multiplican igual que los pedazos
        loot.add(new ItemStack(ModItems.RED_DIAMOND.get(), kind().redDiamonds * (1 + corruption)));
        loot.add(new ItemStack(ModItems.BOSS_ESSENCE.get(), 1));
        return loot;
    }

    // ------------------------------------------------------------------ guardar

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BossPhase", getPhase());
        // (si se guarda a media transformacion, al volver la termina)
        tag.putBoolean("StartEnraged", startEnraged || isTransforming());
        net.minecraft.nbt.ListTag ids = new net.minecraft.nbt.ListTag();
        for (UUID id : minions) ids.add(net.minecraft.nbt.NbtUtils.createUUID(id));
        tag.put("Minions", ids);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BossPhase")) entityData.set(PHASE, Math.max(1, tag.getInt("BossPhase")));
        startEnraged = tag.getBoolean("StartEnraged");
        minions.clear();
        for (net.minecraft.nbt.Tag id : tag.getList("Minions", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) minions.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
        bar.setName(getType().getDescription());
    }

    /** Para no importar ModWorldGen en todos lados. */
    private static final class ModWorldGenCheck {
        static boolean inGrieta(ServerLevel level) {
            return com.zombicity.world.ModWorldGen.isGrieta(level);
        }
    }
}
