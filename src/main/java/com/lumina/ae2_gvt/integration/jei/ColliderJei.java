package com.lumina.ae2_gvt.integration.jei;

import java.util.Arrays;
import java.util.List;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.collider.GravitonCollider;
import com.lumina.ae2_gvt.graviton.Gravitons;
import com.lumina.ae2_gvt.recipes.ColliderRecipe;
import com.lumina.ae2_gvt.recipes.Recipes;
import com.lumina.lmb.compat.CountedItemRenderer;
import com.lumina.lmb.compat.RecipeNumbers;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.lumina.twinstar.algorithm.ae2.RecipeHolder;

/** 引力子對撞機 recipes in JEI, laid out as the fusion ones ({@link FusionJei}): inputs, arrow, results, and FE and time under them. */
@JeiPlugin
public class ColliderJei implements IModPlugin {
    public static final RecipeType<RecipeHolder<ColliderRecipe>> TYPE =
            new RecipeType<>(new ResourceLocation(AE2GravityTech.MODID, "graviton_collider"), (Class<RecipeHolder<ColliderRecipe>>) (Class<?>) RecipeHolder.class);

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(AE2GravityTech.MODID, "graviton_collider");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level != null)
            registration.addRecipes(TYPE, RecipeHolder.allOf(level.getRecipeManager().getAllRecipesFor(Recipes.COLLIDER.get())));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(GravitonCollider.CONTROLLER.get(), TYPE);
    }

    private static final class Category implements IRecipeCategory<RecipeHolder<ColliderRecipe>> {
        private static final int SLOT = 18, COLUMNS = 3, ARROW_X = COLUMNS * SLOT + 6, OUT_X = ARROW_X + 30;
        private static final int WIDTH = OUT_X + COLUMNS * SLOT, HEIGHT = SLOT + 14;
        private final IDrawable icon;
        private final IDrawableStatic arrow;

        Category(IGuiHelper gui) {
            this.icon = gui.createDrawableItemLike(GravitonCollider.CONTROLLER.get());
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<RecipeHolder<ColliderRecipe>> getRecipeType() {
            return TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable(GravitonCollider.NAME);
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ColliderRecipe> holder, IFocusGroup focuses) {
            ColliderRecipe r = holder.value();
            for (int i = 0; i < Math.min(COLUMNS, r.ingredients().size()); i++) {
                var in = r.ingredients().get(i);
                slot(builder, RecipeIngredientRole.INPUT, i * SLOT)
                        .addItemStacks(Arrays.stream(in.ingredient().getItems()).map(s -> s.copyWithCount(in.count())).toList());
            }
            for (int i = 0; i < Math.min(COLUMNS, r.results().size()); i++)
                slot(builder, RecipeIngredientRole.OUTPUT, OUT_X + i * SLOT).addItemStacks(List.of(Gravitons.shown(r.results().get(i))));
        }

        private static IRecipeSlotBuilder slot(IRecipeLayoutBuilder builder, RecipeIngredientRole role, int x) {
            return builder.addSlot(role, x + 1, 1).setStandardSlotBackground()
                    .setCustomRenderer(VanillaTypes.ITEM_STACK, CountedItemRenderer.INSTANCE);
        }

        @Override
        public void draw(RecipeHolder<ColliderRecipe> holder, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, ARROW_X, 1);
            ColliderRecipe r = holder.value();
            RecipeNumbers.drawLine(g, Component.translatable("gui.ae2_gvt.collider.jei.info", RecipeNumbers.compact(r.energy()),
                    String.format("%.1f", r.time() / 20.0)), 0, SLOT + 5, WIDTH, 0xFF404040);
        }
    }
}
