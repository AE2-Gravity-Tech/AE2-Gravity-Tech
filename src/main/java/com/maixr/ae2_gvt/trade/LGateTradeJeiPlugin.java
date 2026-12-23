package com.maixr.ae2_gvt.trade;

import java.util.Arrays;

import com.maixr.ae2_gvt.hole.StellarHoles;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.lmb.compat.CountedItemRenderer;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** JEI view for the data-only L-Gate trade pool. No KubeJS classes or dependency are referenced. */
@JeiPlugin
public final class LGateTradeJeiPlugin implements IModPlugin {
    public static final RecipeType<RecipeHolder<LGateTradeRecipe>> JEI_TYPE =
            RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "l_gate_trade"));

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "l_gate_trade");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level != null)
            registration.addRecipes(JEI_TYPE, level.getRecipeManager().getAllRecipesFor(LGateTradeRecipes.TYPE.get()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(StellarHoles.L_GATES_ITEM.get(), JEI_TYPE);
    }

    private static final class Category implements IRecipeCategory<RecipeHolder<LGateTradeRecipe>> {
        private static final int SLOT = 18;
        private static final int WIDTH = 110;
        private static final int HEIGHT = 40;
        private final IDrawable icon;
        private final IDrawable arrow;

        private Category(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(new ItemStack(StellarHoles.L_GATES_ITEM.get()));
            arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<RecipeHolder<LGateTradeRecipe>> getRecipeType() {
            return JEI_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("block.ae2_gvt.l_gates");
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
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<LGateTradeRecipe> holder, IFocusGroup focuses) {
            LGateTradeRecipe recipe = holder.value();
            for (int i = 0; i < recipe.ingredients().size(); i++) {
                SizedIngredient sized = recipe.ingredients().get(i);
                int x = 1 + (i % 3) * 20;
                int y = recipe.ingredients().size() > 3 ? 1 + (i / 3) * 20 : 11;
                builder.addSlot(RecipeIngredientRole.INPUT, x, y)
                        .setStandardSlotBackground()
                        .setCustomRenderer(VanillaTypes.ITEM_STACK, CountedItemRenderer.INSTANCE)
                        .addItemStacks(Arrays.stream(sized.ingredient().getItems())
                                .map(stack -> stack.copyWithCount(sized.count())).toList());
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 91, 11)
                    .setStandardSlotBackground()
                    .setCustomRenderer(VanillaTypes.ITEM_STACK, CountedItemRenderer.INSTANCE)
                    .addItemStack(recipe.result());
        }

        @Override
        public void draw(RecipeHolder<LGateTradeRecipe> recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                         double mouseX, double mouseY) {
            arrow.draw(graphics, 66, 11);
        }
    }
}
