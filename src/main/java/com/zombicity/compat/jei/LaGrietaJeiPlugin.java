package com.zombicity.compat.jei;

import com.zombicity.ModItems;
import com.zombicity.ZombiCity;
import com.zombicity.item.sword.RiftSwordItem;
import com.zombicity.menu.SwordRoll;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Compatibilidad con JEI (solo se carga si JEI esta instalado):
 * - "Forja de la Grieta": cada espada de I a II y de II a III, con su precio en pedazos (y la esencia de jefe).
 * - "Portal a La Grieta": el ritual (marco de obsidiana sobre netherrack, lava y el diamante rojo).
 * - Paginas de informacion para los objetos que no salen de una receta (corazon, cerebro, pedazos, runas...).
 * Las recetas normales de mesa de crafteo (diamante rojo, tomo antiguo, cronica) JEI ya las muestra solo.
 */
@JeiPlugin
public class LaGrietaJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = new ResourceLocation(ZombiCity.MODID, "jei");
    public static final RecipeType<ForgeRecipe> FORGE = RecipeType.create(ZombiCity.MODID, "forge", ForgeRecipe.class);
    public static final RecipeType<PortalRecipe> PORTAL = RecipeType.create(ZombiCity.MODID, "portal", PortalRecipe.class);

    public record ForgeRecipe(ItemStack input, ItemStack output, int shards, boolean essence) {}

    public record PortalRecipe() {}

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new ForgeCategory(gui), new PortalCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<ForgeRecipe> forge = new ArrayList<>();
        for (SwordRoll.Sword s : SwordRoll.Sword.values()) {
            if (!(s.item.get() instanceof RiftSwordItem item)) continue;
            for (int lvl = 1; lvl < RiftSwordItem.MAX_LEVEL; lvl++) {
                ItemStack in = new ItemStack(item);
                RiftSwordItem.setLevel(in, lvl);
                ItemStack out = new ItemStack(item);
                RiftSwordItem.setLevel(out, lvl + 1);
                forge.add(new ForgeRecipe(in, out, item.upgradeShards(in), item.upgradeNeedsEssence(in)));
            }
        }
        registration.addRecipes(FORGE, forge);
        registration.addRecipes(PORTAL, List.of(new PortalRecipe()));

        info(registration, ModItems.ZOMBIE_HEART, "zombie_heart");
        info(registration, ModItems.ZOMBIE_BRAIN, "zombie_brain");
        info(registration, ModItems.LORE_BOOK, "lore_book");
        info(registration, ModItems.RED_DIAMOND, "red_diamond");
        info(registration, ModItems.GRIETA_SHARD, "grieta_shard");
        info(registration, ModItems.BOSS_ESSENCE, "boss_essence");
        info(registration, ModItems.ANCIENT_TOME, "ancient_tome");
        List<ItemStack> runes = new ArrayList<>();
        for (RegistryObject<Item> r : List.of(ModItems.RUNE_HEAL, ModItems.RUNE_REGEN, ModItems.RUNE_ABSORPTION, ModItems.RUNE_SPEED,
                ModItems.RUNE_FIRE_1, ModItems.RUNE_FIRE_2, ModItems.RUNE_FIRE_3, ModItems.RUNE_ICE_1, ModItems.RUNE_ICE_2, ModItems.RUNE_ICE_3,
                ModItems.RUNE_FATE, ModItems.RUNE_WOLVES, ModItems.RUNE_LIGHTNING, ModItems.RUNE_EARTH, ModItems.RUNE_VORTEX,
                ModItems.RUNE_BARRIER, ModItems.RUNE_METEOR)) {
            runes.add(new ItemStack(r.get()));
        }
        registration.addIngredientInfo(runes, VanillaTypes.ITEM_STACK, Component.translatable("zombicity.jei.info.runes"));
        List<ItemStack> potions = new ArrayList<>();
        for (RegistryObject<Item> r : List.of(ModItems.POTION_HEAL_SMALL, ModItems.POTION_HEAL, ModItems.POTION_HEAL_BIG, ModItems.POTION_STRENGTH,
                ModItems.POTION_FURY, ModItems.POTION_AGILITY, ModItems.POTION_AGILITY_BIG, ModItems.POTION_LUCK, ModItems.POTION_LUCK_BIG,
                ModItems.POTION_MYSTERY, ModItems.POTION_INVULNERABLE)) {
            potions.add(new ItemStack(r.get()));
        }
        registration.addIngredientInfo(potions, VanillaTypes.ITEM_STACK, Component.translatable("zombicity.jei.info.potions"));
        List<ItemStack> swords = new ArrayList<>();
        for (SwordRoll.Sword s : SwordRoll.Sword.values()) swords.add(new ItemStack(s.item.get()));
        swords.add(new ItemStack(ModItems.SHADOW_SWORD.get()));
        registration.addIngredientInfo(swords, VanillaTypes.ITEM_STACK, Component.translatable("zombicity.jei.info.swords"));
    }

    private static void info(IRecipeRegistration registration, RegistryObject<Item> item, String key) {
        registration.addIngredientInfo(new ItemStack(item.get()), VanillaTypes.ITEM_STACK, Component.translatable("zombicity.jei.info." + key));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModItems.EXPLORER_SPAWN_EGG.get()), FORGE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.ANCIENT_TOME.get()), PORTAL);
    }

    // ------------------------------------------------------------------ categorias

    private static final class ForgeCategory implements IRecipeCategory<ForgeRecipe> {
        private final IDrawable background;
        private final IDrawable icon;

        ForgeCategory(IGuiHelper gui) {
            background = gui.createBlankDrawable(150, 44);
            icon = gui.createDrawableItemStack(new ItemStack(Items.ANVIL));
        }

        @Override
        public RecipeType<ForgeRecipe> getRecipeType() {
            return FORGE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("zombicity.jei.forge");
        }

        @SuppressWarnings("removal")
        @Override
        public IDrawable getBackground() {
            return background;
        }

        @Override
        public int getWidth() {
            return 150;
        }

        @Override
        public int getHeight() {
            return 44;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ForgeRecipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 4, 6).addItemStack(recipe.input());
            builder.addSlot(RecipeIngredientRole.INPUT, 28, 6).addItemStack(new ItemStack(ModItems.GRIETA_SHARD.get(), Math.min(64, recipe.shards())));
            if (recipe.essence()) builder.addSlot(RecipeIngredientRole.INPUT, 50, 6).addItemStack(new ItemStack(ModItems.BOSS_ESSENCE.get()));
            builder.addSlot(RecipeIngredientRole.OUTPUT, 126, 6).addItemStack(recipe.output());
        }

        @Override
        public void draw(ForgeRecipe recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            g.drawString(font, "\u2192", 100, 10, 0xFF404040, false);
            g.drawString(font, Component.translatable("zombicity.jei.forge.cost", recipe.shards()), 4, 28, 0xFF8B1A1A, false);
            if (recipe.essence()) g.drawString(font, Component.translatable("zombicity.jei.forge.essence"), 4, 36, 0xFF6A2A8A, false);
        }
    }

    private static final class PortalCategory implements IRecipeCategory<PortalRecipe> {
        private final IDrawable background;
        private final IDrawable icon;

        PortalCategory(IGuiHelper gui) {
            background = gui.createBlankDrawable(160, 78);
            icon = gui.createDrawableItemStack(new ItemStack(ModItems.RED_DIAMOND.get()));
        }

        @Override
        public RecipeType<PortalRecipe> getRecipeType() {
            return PORTAL;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("zombicity.jei.portal");
        }

        @SuppressWarnings("removal")
        @Override
        public IDrawable getBackground() {
            return background;
        }

        @Override
        public int getWidth() {
            return 160;
        }

        @Override
        public int getHeight() {
            return 78;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, PortalRecipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 4, 4).addItemStack(new ItemStack(Items.OBSIDIAN, 12));
            builder.addSlot(RecipeIngredientRole.INPUT, 24, 4).addItemStack(new ItemStack(Items.NETHERRACK, 9));
            builder.addSlot(RecipeIngredientRole.INPUT, 44, 4).addItemStack(new ItemStack(Items.LAVA_BUCKET));
            builder.addSlot(RecipeIngredientRole.INPUT, 64, 4).addItemStack(new ItemStack(ModItems.RED_DIAMOND.get()));
            builder.addSlot(RecipeIngredientRole.CATALYST, 140, 4).addItemStack(new ItemStack(ModItems.ANCIENT_TOME.get()));
        }

        @Override
        public void draw(PortalRecipe recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            int y = 26;
            for (int i = 1; i <= 4; i++) {
                for (var line : font.split(Component.translatable("zombicity.jei.portal." + i).withStyle(ChatFormatting.DARK_GRAY), 156)) {
                    g.drawString(font, line, 2, y, 0xFF404040, false);
                    y += 10;
                }
            }
        }
    }
}
