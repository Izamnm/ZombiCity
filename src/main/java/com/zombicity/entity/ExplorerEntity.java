package com.zombicity.entity;

import com.zombicity.menu.ShopMenu;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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

    public int getTier() {
        return entityData.get(TIER);
    }

    public com.zombicity.menu.SwordRoll.Special getSpecial() {
        return special;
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

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && player instanceof ServerPlayer sp && player.isCreative() && player.isShiftKeyDown()) {
            // Modo creativo + agachado: cambia el tipo de tienda, y al dar la vuelta, el nivel (para probar)
            int next = getShopType().ordinal() + 1;
            int tier = next >= ShopType.values().length ? (getTier() + 1) % com.zombicity.menu.ShopCatalog.TIERS : getTier();
            setup(ShopType.byId(next), true, tier);
            sp.displayClientMessage(Component.translatable("zombicity.explorer.changed", shopName()), true);
            return InteractionResult.SUCCESS;
        }
        if (!level().isClientSide && player instanceof ServerPlayer sp) {
            ShopType type = getShopType();
            NetworkHooks.openScreen(sp,
                    new SimpleMenuProvider((id, inv, p) -> new ShopMenu(id, inv, this), Component.translatable("zombicity.shop.title", shopName())),
                    buf -> {
                        buf.writeVarInt(getId());
                        buf.writeVarInt(type.ordinal());
                        buf.writeBoolean(isShopOpen());
                        buf.writeVarInt(getTier());
                        buf.writeVarInt(special.sword());
                        buf.writeVarInt(special.price());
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

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ShopType", entityData.get(SHOP_TYPE));
        tag.putBoolean("ShopOpen", isShopOpen());
        tag.putInt("ShopTier", getTier());
        tag.putInt("SpecialSword", special.sword());
        tag.putInt("SpecialPrice", special.price());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SHOP_TYPE, tag.getInt("ShopType"));
        entityData.set(OPEN, !tag.contains("ShopOpen") || tag.getBoolean("ShopOpen"));
        entityData.set(TIER, tag.getInt("ShopTier"));
        special = tag.contains("SpecialSword") ? new com.zombicity.menu.SwordRoll.Special(tag.getInt("SpecialSword"), tag.getInt("SpecialPrice"))
                : com.zombicity.menu.SwordRoll.Special.NONE;
        refreshName();
    }
}
