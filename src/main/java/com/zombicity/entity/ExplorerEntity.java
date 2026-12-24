package com.zombicity.entity;

import com.zombicity.menu.ShopMenu;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** Explorador que vende en la tienda del piso. Aparece al despejar un piso multiplo de 5. */
public class ExplorerEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> SHOP_TYPE = SynchedEntityData.defineId(ExplorerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(ExplorerEntity.class, EntityDataSerializers.BOOLEAN);
    /** Nivel de la tienda (0-3): cada 25 pisos trae cosas mejores. */
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(ExplorerEntity.class, EntityDataSerializers.INT);
    /** Espada especial que trae (ver {@link com.zombicity.menu.SwordRoll}); -1 si no trae. Solo la sabe el servidor. */
    private com.zombicity.menu.SwordRoll.Special special = com.zombicity.menu.SwordRoll.Special.NONE;

    public ExplorerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0D).add(Attributes.MOVEMENT_SPEED, 0.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SHOP_TYPE, 0);
        entityData.define(OPEN, true);
        entityData.define(TIER, 0);
    }

    /** Sin riendas: no se lo pueden llevar arrastrando. */
    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10.0F, 1.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Nullable
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType reason,
            @Nullable net.minecraft.world.entity.SpawnGroupData data, @Nullable CompoundTag tag) {
        refreshName();
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    public void setup(ShopType type, boolean open) {
        setup(type, open, getTier());
    }

    public void setup(ShopType type, boolean open, int tier) {
        entityData.set(SHOP_TYPE, type.ordinal());
        entityData.set(OPEN, open);
        entityData.set(TIER, Math.max(0, Math.min(com.zombicity.menu.ShopCatalog.TIERS - 1, tier)));
        refreshName();
    }

    /** Semilla del surtido del Mercader (cada uno trae cosas distintas). */
    private int stockSeed;

    public int getStockSeed() {
        return stockSeed;
    }

    public void setStockSeed(int seed) {
        stockSeed = seed;
    }

    public int getTier() {
        return entityData.get(TIER);
    }

    /** La espada de siempre (la misma para todos). Con {@link #setRollsPerPlayer} cada jugador tiene la suya. */
    public com.zombicity.menu.SwordRoll.Special getSpecial() {
        return special;
    }

    /** La espada que este explorador le ofrece a ese jugador (NONE si no trae o si ya la compro). */
    public com.zombicity.menu.SwordRoll.Special getSpecial(java.util.UUID player) {
        return specials.getOrDefault(player, special);
    }

    /** Ya la compro: para el no hay otra en este explorador (los demas siguen teniendo la suya). */
    public void sellSpecial(java.util.UUID player) {
        specials.put(player, com.zombicity.menu.SwordRoll.Special.NONE);
    }

    private final java.util.Map<java.util.UUID, com.zombicity.menu.SwordRoll.Special> specials = new java.util.HashMap<>();
    private boolean rollsPerPlayer;

    public void setRollsPerPlayer(boolean rolls) {
        rollsPerPlayer = rolls;
    }

    /** Tira los dados para un jugador, con SU suerte. Una sola vez por explorador (abrir la tienda de nuevo no cambia nada). */
    public void rollFor(ServerPlayer player) {
        if (!rollsPerPlayer || specials.containsKey(player.getUUID())) return;
        specials.put(player.getUUID(), com.zombicity.menu.SwordRoll.roll(random, getShopType(), getTier(), level().getDifficulty(), player.getLuck()));
    }

    public void setSpecial(com.zombicity.menu.SwordRoll.Special special) {
        this.special = special == null ? com.zombicity.menu.SwordRoll.Special.NONE : special;
    }

    /** Nombre del tipo con su nivel: "Armas II". */
    public Component shopName() {
        return Component.translatable("zombicity.shop.type_tier", getShopType().displayName(), TIER_NAMES[getTier()]);
    }

    private static final String[] TIER_NAMES = {"I", "II", "III", "IV"};

    public ShopType getShopType() {
        return ShopType.byId(entityData.get(SHOP_TYPE));
    }

    public boolean isShopOpen() {
        return entityData.get(OPEN);
    }

    public void setShopOpen(boolean open) {
        entityData.set(OPEN, open);
    }

    private void refreshName() {
        setCustomName(Component.translatable("zombicity.explorer.name", shopName()));
        setCustomNameVisible(true);
    }

    /**
     * Forja: sube una espada de La Grieta de nivel (I -> II -> III). Se paga con Pedazos de Grieta
     * (y una Esencia de Jefe para el nivel III). Cada nivel: +1.5 de dano, poder mas fuerte y 15% menos de espera.
     */
    public static boolean forge(ServerPlayer player, ItemStack sword) {
        if (!(sword.getItem() instanceof com.zombicity.item.sword.RiftSwordItem item)) return false;
        int lvl = com.zombicity.item.sword.RiftSwordItem.level(sword);
        if (lvl >= com.zombicity.item.sword.RiftSwordItem.MAX_LEVEL) {
            player.displayClientMessage(Component.translatable("zombicity.forge.max").withStyle(net.minecraft.ChatFormatting.GOLD), true);
            return false;
        }
        int cost = item.upgradeShards(sword);
        boolean essence = item.upgradeNeedsEssence(sword);
        var inv = player.getInventory();
        boolean free = player.isCreative();
        if (!free && (com.zombicity.tower.ShardWallet.get(player) < cost
                || (essence && inv.countItem(com.zombicity.ModItems.BOSS_ESSENCE.get()) < 1))) {
            player.displayClientMessage(Component.translatable(essence ? "zombicity.forge.need_essence" : "zombicity.forge.need", cost)
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
            player.playNotifySound(SoundEvents.VILLAGER_NO, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
            return false;
        }
        if (!free) {
            com.zombicity.tower.ShardWallet.spend(player, cost);
            if (essence) inv.clearOrCountMatchingItems(s -> s.is(com.zombicity.ModItems.BOSS_ESSENCE.get()), 1, player.inventoryMenu.getCraftSlots());
        }
        com.zombicity.item.sword.RiftSwordItem.setLevel(sword, lvl + 1);
        sword.setDamageValue(0);
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.8F);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.2F);
        com.zombicity.fx.Particles.send(level, net.minecraft.core.particles.ParticleTypes.ENCHANT, player.getX(), player.getY(1.0D), player.getZ(), 60, 0.5D, 0.6D, 0.5D, 0.5D);
        com.zombicity.fx.Particles.send(level, net.minecraft.core.particles.ParticleTypes.LAVA, player.getX(), player.getY(0.8D), player.getZ(), 8, 0.3D, 0.2D, 0.3D, 0);
        player.displayClientMessage(Component.translatable("zombicity.forge.done", sword.getHoverName()).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), false);
        if (lvl + 1 >= com.zombicity.item.sword.RiftSwordItem.MAX_LEVEL) com.zombicity.ModAdvancements.award(player, "forge_max");
        return true;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && held.getItem() instanceof com.zombicity.item.sword.RiftSwordItem) {
            if (!level().isClientSide && player instanceof ServerPlayer sp) forge(sp, held);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!level().isClientSide && player instanceof ServerPlayer sp && player.isCreative() && player.isShiftKeyDown()) {
            // Modo creativo + agachado: cambia el tipo de tienda, y al dar la vuelta, el nivel (para probar)
            int next = getShopType().ordinal() + 1;
            int tier = next >= ShopType.values().length ? (getTier() + 1) % com.zombicity.menu.ShopCatalog.TIERS : getTier();
            setup(ShopType.byId(next), true, tier);
            stockSeed = random.nextInt();
            sp.displayClientMessage(Component.translatable("zombicity.explorer.changed", shopName()), true);
            return InteractionResult.SUCCESS;
        }
        if (!level().isClientSide && player instanceof ServerPlayer sp) {
            ShopType type = getShopType();
            rollFor(sp); // (el que llego tarde tambien tiene su tirada)
            com.zombicity.menu.SwordRoll.Special special = getSpecial(sp.getUUID());
            NetworkHooks.openScreen(sp,
                    new SimpleMenuProvider((id, inv, p) -> new ShopMenu(id, inv, this), Component.translatable("zombicity.shop.title", shopName())),
                    buf -> {
                        buf.writeVarInt(getId());
                        buf.writeVarInt(type.ordinal());
                        buf.writeBoolean(isShopOpen());
                        buf.writeVarInt(getTier());
                        buf.writeVarInt(special.sword());
                        buf.writeVarInt(special.price());
                        buf.writeInt(stockSeed);
                    });
            playSound(SoundEvents.VILLAGER_TRADE, 1.0F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WANDERING_TRADER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WANDERING_TRADER_HURT;
    }

    /** Cuanto compro cada jugador de cada hueco con limite (las pociones). */
    private final java.util.Map<java.util.UUID, int[]> bought = new java.util.HashMap<>();

    public int bought(java.util.UUID player, int slot) {
        int[] b = bought.get(player);
        return b == null || slot < 0 || slot >= b.length ? 0 : b[slot];
    }

    public void addBought(java.util.UUID player, int slot) {
        int[] b = bought.computeIfAbsent(player, k -> new int[com.zombicity.menu.ShopMenu.SALE_SLOTS]);
        if (slot >= 0 && slot < b.length) b[slot]++;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        bought.forEach((id, counts) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Player", id);
            e.putIntArray("Counts", counts);
            list.add(e);
        });
        tag.put("Bought", list);
        tag.putInt("ShopType", entityData.get(SHOP_TYPE));
        tag.putBoolean("ShopOpen", isShopOpen());
        tag.putInt("ShopTier", getTier());
        tag.putInt("StockSeed", stockSeed);
        tag.putInt("SpecialSword", special.sword());
        tag.putInt("SpecialPrice", special.price());
        tag.putBoolean("RollsPerPlayer", rollsPerPlayer);
        net.minecraft.nbt.ListTag swords = new net.minecraft.nbt.ListTag();
        specials.forEach((id, s) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Player", id);
            e.putInt("Sword", s.sword());
            e.putInt("Price", s.price());
            swords.add(e);
        });
        tag.put("Swords", swords);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        bought.clear();
        for (net.minecraft.nbt.Tag t : tag.getList("Bought", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            int[] counts = java.util.Arrays.copyOf(e.getIntArray("Counts"), com.zombicity.menu.ShopMenu.SALE_SLOTS);
            if (e.hasUUID("Player")) bought.put(e.getUUID("Player"), counts);
        }
        entityData.set(SHOP_TYPE, tag.getInt("ShopType"));
        entityData.set(OPEN, !tag.contains("ShopOpen") || tag.getBoolean("ShopOpen"));
        entityData.set(TIER, tag.getInt("ShopTier"));
        stockSeed = tag.getInt("StockSeed");
        special = tag.contains("SpecialSword") ? new com.zombicity.menu.SwordRoll.Special(tag.getInt("SpecialSword"), tag.getInt("SpecialPrice"))
                : com.zombicity.menu.SwordRoll.Special.NONE;
        rollsPerPlayer = tag.getBoolean("RollsPerPlayer");
        specials.clear();
        for (net.minecraft.nbt.Tag t : tag.getList("Swords", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            if (e.hasUUID("Player")) specials.put(e.getUUID("Player"), new com.zombicity.menu.SwordRoll.Special(e.getInt("Sword"), e.getInt("Price")));
        }
        refreshName();
    }
}
