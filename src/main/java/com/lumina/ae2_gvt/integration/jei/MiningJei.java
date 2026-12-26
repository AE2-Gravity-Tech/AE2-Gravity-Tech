package com.lumina.ae2_gvt.integration.jei;

import java.util.List;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.elevator.MiningRecipes;
import com.lumina.ae2_gvt.elevator.SpaceElevator;
import com.lumina.ae2_gvt.recipes.MiningRecipe;
import com.lumina.lmb.compat.CircuitNumber;
import com.lumina.lmb.compat.CountedItemRenderer;
import com.lumina.lmb.compat.RecipeNumbers;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 太空電梯 mining in JEI, laid out as the collider's ({@link ColliderJei}): a recipe for each mineral and probe that is good for it. */
@JeiPlugin
public class MiningJei implements IModPlugin {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "space_mining");
    public static final RecipeType<MiningRecipes.Entry> TYPE = new RecipeType<>(ID, MiningRecipes.Entry.class);

    @Override
    public ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level != null)
            registration.addRecipes(TYPE, MiningRecipes.list(level.getRecipeManager()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(SpaceElevator.ITEM.get(), TYPE);
    }

    /** Over the probe: the chance of each to break. */
    private record Chance(double chance) implements IDrawable {
        @Override
        public int getWidth() {
            return 16;
        }

        @Override
        public int getHeight() {
            return 16;
        }

        @Override
        public void draw(GuiGraphics g, int x, int y) {
            RecipeNumbers.drawChance(g, chance, x, y);
        }
    }

    private static final class Category implements IRecipeCategory<MiningRecipes.Entry> {
        private static final int SLOT = 18, ARROW_X = 2 * SLOT + 24, OUT_X = ARROW_X + 48, CIRCUIT_X = 2 * SLOT + 2;
        private static final int WIDTH = OUT_X + 2 * SLOT, HEIGHT = SLOT + 14;
        private final IDrawable icon;
        private final IDrawableStatic arrow;

        Category(IGuiHelper gui) {
            this.icon = gui.createDrawableItemLike(SpaceElevator.ITEM.get());
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<MiningRecipes.Entry> getRecipeType() {
            return TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("multiblock.ae2_gvt.space_elevator");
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
        public ResourceLocation getRegistryName(MiningRecipes.Entry entry) {
            return entry.id();
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MiningRecipes.Entry entry, IFocusGroup focuses) {
            double breaks = entry.recipe().breakChance();
            var probe = slot(builder, RecipeIngredientRole.INPUT, 0, entry.recipe().probe(), entry.recipe().probes());
            if (breaks > 0)
                probe.setOverlay(new Chance(breaks), 0, 0).addRichTooltipCallback((view, tooltip) -> tooltip.add(
                        Component.translatable("gui.ae2_gvt.space_elevator.jei.breaks", RecipeNumbers.percent(breaks))));
            slot(builder, RecipeIngredientRole.INPUT, SLOT, entry.find().rock(), entry.recipe().rocks());
            slot(builder, RecipeIngredientRole.OUTPUT, OUT_X, entry.mineral(), entry.recipe().amount());
            if (entry.recipe().rockAmount() > 0)
                slot(builder, RecipeIngredientRole.OUTPUT, OUT_X + SLOT, entry.find().rock(), entry.recipe().rockAmount());
        }

        private static IRecipeSlotBuilder slot(IRecipeLayoutBuilder builder, RecipeIngredientRole role, int x, Item item, int count) {
            return builder.addSlot(role, x + 1, 1).setStandardSlotBackground()
                    .setCustomRenderer(VanillaTypes.ITEM_STACK, CountedItemRenderer.INSTANCE).addItemStacks(List.of(new ItemStack(item, count)));
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, MiningRecipes.Entry entry, IRecipeSlotsView slots, double mouseX, double mouseY) {
            if (entry.circuit() > 0 && overCircuit(mouseX, mouseY))
                tooltip.addAll(CircuitNumber.tooltip(entry.circuit()));
        }

        private static boolean overCircuit(double x, double y) {
            return x >= CIRCUIT_X && x < CIRCUIT_X + 16 && y >= 1 && y < 17;
        }

        @Override
        public void draw(MiningRecipes.Entry entry, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, ARROW_X, 1);
            if (entry.circuit() > 0)
                CircuitNumber.draw(g, CIRCUIT_X, 1, entry.circuit());
            MiningRecipe r = entry.recipe();
            RecipeNumbers.drawLine(g, Component.translatable("gui.ae2_gvt.collider.jei.info", RecipeNumbers.compact(r.energy()),
                    String.format("%.1f", entry.time() / 20.0)), 0, SLOT + 5, WIDTH, 0xFF404040);
        }
    }
}
