package com.lumina.bridge.modern.viewer;

//? if <26.1 {
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.modern.client.ViewerSide;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.recipe.RecipePage;
import com.lumina.bridge.recipe.RecipeShelf;
import com.lumina.bridge.recipe.RecipePage.Role;
import com.lumina.bridge.recipe.RecipePage.Shown;
import com.lumina.bridge.screen.Hovers;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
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
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
//? if >=1.21 {
import mezz.jei.api.neoforge.NeoForgeTypes;
import net.neoforged.neoforge.fluids.FluidStack;
//?} else {
/*import mezz.jei.api.forge.ForgeTypes;
import net.minecraftforge.fluids.FluidStack;
*///?}

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Our pages in JEI, and its [+] for our pattern terminals. Made by JEI, where that is. */
@JeiPlugin
public final class JeiPages implements IModPlugin {
    private final Map<RecipePage, RecipeType<Shown>> types = new HashMap<>();

    @Override
    public ResourceLocation getPluginUid() {
        return ViewerSide.id("pages");
    }

    private RecipeType<Shown> type(RecipePage page) {
        return types.computeIfAbsent(page, p -> RecipeType.create(ModId.ID, p.id(), Shown.class));
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        for (RecipePage page : RecipeShelf.PAGES)
            registration.addRecipeCategories(new Category(page, type(page), registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (RecipePage page : RecipeShelf.PAGES)
            registration.addRecipes(type(page), page.recipes().get());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (RecipePage page : RecipeShelf.PAGES)
            for (String station : page.stations())
                if (!item(station).isEmpty())
                    registration.addRecipeCatalyst(item(station), type(page));
    }

    /** JEI's keys work on what our screens draw by themselves, too. */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGlobalGuiHandler(new mezz.jei.api.gui.handlers.IGlobalGuiHandler() {
            @Override
            public java.util.Collection<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas() {
                var screen = net.minecraft.client.Minecraft.getInstance().screen;
                return ViewerSide.isPage(screen) ? List.of(new net.minecraft.client.renderer.Rect2i(0, 0, screen.width, screen.height)) : List.of();
            }

            @Override
            public java.util.Optional<? extends mezz.jei.api.runtime.IClickableIngredient<?>> getClickableIngredientUnderMouse(mezz.jei.api.gui.builder.IClickableIngredientFactory factory, double x, double y) {
                Hovers.Hit hit = ViewerSide.isOurs(net.minecraft.client.Minecraft.getInstance().screen) ? Hovers.at(x, y) : null;
                if (hit == null)
                    return java.util.Optional.empty();
                AEFluidKey fluid = hit.key().handle(AEFluidKey.class);
                if (fluid != null)
                    //? if >=1.21 {
                    return factory.createBuilder(NeoForgeTypes.FLUID_STACK, fluid.toStack(1000)).buildWithArea(hit.left(), hit.top(), hit.width(), hit.height());
                    //?} else {
                    /*return factory.createBuilder(ForgeTypes.FLUID_STACK, fluid.toStack(1000)).buildWithArea(hit.left(), hit.top(), hit.width(), hit.height());
                    *///?}
                return factory.createBuilder(VanillaTypes.ITEM_STACK, ViewerSide.stack(hit.key())).buildWithArea(hit.left(), hit.top(), hit.width(), hit.height());
            }
        });
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        PatternTransfer.register(registration);
    }

    private static IJeiRuntime opened;

    /** Opens a page, by its id. */
    public static void show(String page) {
        opened.getRecipesGui().showTypes(List.of(RecipeType.create(ModId.ID, page, Shown.class)));
    }

    /** What only stands for something is nothing to look up. */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        opened = runtime;
        List<ItemStack> marks = ViewerSide.marks();
        if (!marks.isEmpty())
            runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, marks);
    }

    private static ItemStack item(String id) {
        return ViewerSide.item(id);
    }

    private record Category(RecipePage page, RecipeType<Shown> type, IDrawable icon) implements IRecipeCategory<Shown> {
        Category(RecipePage page, RecipeType<Shown> type, IGuiHelper gui) {
            this(page, type, gui.createDrawableItemStack(item(page.icon())));
        }

        @Override
        public RecipeType<Shown> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return ViewerSide.component(page.title());
        }

        @Override
        public int getWidth() {
            return page.width();
        }

        @Override
        public int getHeight() {
            return page.height();
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public @Nullable ResourceLocation getRegistryName(Shown recipe) {
            return ViewerSide.id(recipe.id().replace(':', '/'));
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Shown recipe, IFocusGroup focuses) {
            for (RecipePage.Slot each : recipe.slots()) {
                IRecipeSlotBuilder slot = builder.addSlot(each.role() == Role.OUT ? RecipeIngredientRole.OUTPUT : each.role() == Role.KEPT ? RecipeIngredientRole.CATALYST : RecipeIngredientRole.INPUT, each.x() + 1, each.y() + 1);
                List<ItemStack> items = new ArrayList<>();
                List<FluidStack> fluids = new ArrayList<>();
                for (Stack option : each.options()) {
                    AEFluidKey fluid = option.key().handle(AEFluidKey.class);
                    if (fluid != null)
                        fluids.add(fluid.toStack((int) Math.min(Integer.MAX_VALUE, option.amount())));
                    else
                        items.add(ViewerSide.stack(option.key()));
                }
                if (!items.isEmpty())
                    slot.addItemStacks(items);
                if (!fluids.isEmpty())
                    //? if >=1.21 {
                    slot.setFluidRenderer(1, false, 16, 16).addIngredients(NeoForgeTypes.FLUID_STACK, fluids);
                    //?} else {
                    /*slot.setFluidRenderer(1, false, 16, 16).addIngredients(ForgeTypes.FLUID_STACK, fluids);
                    *///?}
                Stack first = each.options().get(0);
                if (first.amount() > 1)
                    slot.setOverlay(new Amount(Shapes.brief(first.key(), first.amount())), 0, 0);
                if (first.amount() >= 1000 || !each.hint().isEmpty())
                    slot.addRichTooltipCallback((view, tooltip) -> {
                        if (first.amount() >= 1000)
                            tooltip.add(Component.literal("× " + java.text.NumberFormat.getInstance().format(first.amount() / Math.max(1, first.key().amountPerUnit())) + first.key().unit()));
                        for (Text line : each.hint())
                            tooltip.add(ViewerSide.component(line));
                    });
            }
        }

        @Override
        public void draw(Shown recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            recipe.draw(ViewerSide.canvas(graphics));
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, Shown recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
            for (Text line : recipe.hint(mouseX, mouseY))
                tooltip.add(ViewerSide.component(line));
        }
    }

    private record Amount(String text) implements IDrawable {
        @Override
        public int getWidth() {
            return 16;
        }

        @Override
        public int getHeight() {
            return 16;
        }

        @Override
        public void draw(GuiGraphics graphics, int x, int y) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            ViewerSide.canvas(graphics).amount(text, x, y);
            graphics.pose().popPose();
        }
    }
}
//?}
