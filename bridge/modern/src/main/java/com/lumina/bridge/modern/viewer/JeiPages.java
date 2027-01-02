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
        com.lumina.bridge.recipe.Gather.viewer = () -> opened == null ? null : new Walk(opened);
        List<ItemStack> marks = ViewerSide.marks();
        if (!marks.isEmpty())
            runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, marks);
    }

    /** False before JEI is ready. */
    public static boolean bookmark(java.util.Collection<com.lumina.bridge.key.Key> keys, java.util.Set<com.lumina.bridge.key.Key> added) {
        if (opened == null)
            return false;
        for (com.lumina.bridge.key.Key key : keys)
            opened.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, ViewerSide.stack(key)).ifPresent(each -> {
                if (!opened.getBookmarkManager().contains(each) && opened.getBookmarkManager().add(each))
                    added.add(key);
            });
        return true;
    }

    /** All recipes JEI shows, for who works on the engine. */
    private static final class Walk implements com.lumina.bridge.recipe.Gather.Walk {
        /** Those of the crafting table and the stonecutter come from the server; the others make nothing, or not always the same. */
        private static final java.util.Set<ResourceLocation> WITHOUT = java.util.Set.of(mezz.jei.api.constants.RecipeTypes.CRAFTING.getUid(), mezz.jei.api.constants.RecipeTypes.STONECUTTING.getUid(),
                mezz.jei.api.constants.RecipeTypes.INFORMATION.getUid(), mezz.jei.api.constants.RecipeTypes.FUELING.getUid(), mezz.jei.api.constants.RecipeTypes.COMPOSTING.getUid(),
                mezz.jei.api.constants.RecipeTypes.ANVIL.getUid());
        private final IJeiRuntime of;
        private final java.util.Iterator<IRecipeCategory<?>> categories;
        private IRecipeCategory<?> category;
        private java.util.Iterator<?> recipes = java.util.Collections.emptyIterator();

        Walk(IJeiRuntime of) {
            this.of = of;
            categories = of.getRecipeManager().createRecipeCategoryLookup().get().toList().iterator();
        }

        @Override
        public boolean step(java.util.function.Consumer<com.lumina.bridge.recipe.Gather.Shown> to, Map<String, Integer> skipped) {
            if (recipes.hasNext()) {
                one(category, recipes.next(), to, skipped);
                return true;
            }
            if (!categories.hasNext())
                return false;
            category = categories.next();
            List<?> all = of.getRecipeManager().createRecipeLookup(category.getRecipeType()).get().toList();
            if (!WITHOUT.contains(category.getRecipeType().getUid()))
                recipes = all.iterator();
            else if (!all.isEmpty())
                skipped.merge(category.getRecipeType().getUid().toString(), all.size(), Integer::sum);
            return true;
        }

        @SuppressWarnings("unchecked")
        private <T> void one(IRecipeCategory<T> in, Object recipe, java.util.function.Consumer<com.lumina.bridge.recipe.Gather.Shown> to, Map<String, Integer> skipped) {
            String uid = in.getRecipeType().getUid().toString();
            ResourceLocation id;
            try {
                id = in.getRegistryName((T) recipe);
            } catch (RuntimeException e) {
                id = null;
            }
            var laid = of.getRecipeManager().createRecipeLayoutDrawable(in, (T) recipe, of.getJeiHelpers().getFocusFactory().getEmptyFocusGroup());
            if (laid.isEmpty())
                skipped.merge(uid, 1, Integer::sum);
            else
                to.accept(new com.lumina.bridge.recipe.Gather.Shown(id == null ? null : id.toString(), uid, slots(laid.get().getRecipeSlotsView().getSlotViews(RecipeIngredientRole.INPUT)),
                        slots(laid.get().getRecipeSlotsView().getSlotViews(RecipeIngredientRole.OUTPUT))));
        }

        /** Items and fluids; a slot with anything else is empty. */
        private static List<List<Stack>> slots(List<mezz.jei.api.gui.ingredient.IRecipeSlotView> views) {
            List<List<Stack>> out = new ArrayList<>();
            for (var view : views) {
                if (view.isEmpty())
                    continue;
                List<Stack> options = new ArrayList<>();
                view.getAllIngredients().limit(com.lumina.bridge.recipe.Gather.MOST_OPTIONS).forEach(each -> {
                    ItemStack item = each.getIngredient(VanillaTypes.ITEM_STACK).orElse(ItemStack.EMPTY);
                    //? if >=1.21 {
                    FluidStack fluid = each.getIngredient(NeoForgeTypes.FLUID_STACK).orElse(FluidStack.EMPTY);
                    //?} else {
                    /*FluidStack fluid = each.getIngredient(ForgeTypes.FLUID_STACK).orElse(FluidStack.EMPTY);
                    *///?}
                    if (!item.isEmpty())
                        options.add(new Stack(com.lumina.bridge.key.Keys.of(appeng.api.stacks.AEItemKey.of(item)), item.getCount()));
                    else if (!fluid.isEmpty())
                        options.add(new Stack(com.lumina.bridge.key.Keys.of(AEFluidKey.of(fluid)), fluid.getAmount()));
                });
                out.add(options);
            }
            return out;
        }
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
            List<ItemStack> also = recipe.also().stream().map(each -> ViewerSide.stack(each.key())).toList();
            if (!also.isEmpty())
                builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(also);
            for (RecipePage.Slot each : recipe.slots()) {
                boolean tells = recipe.live() != null && each == recipe.slots().get(0);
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
                if (first.amount() >= 1000 || !each.hint().isEmpty() || tells)
                    slot.addRichTooltipCallback((view, tooltip) -> {
                        if (first.amount() >= 1000)
                            tooltip.add(Component.literal("× " + java.text.NumberFormat.getInstance().format(first.amount() / Math.max(1, first.key().amountPerUnit())) + first.key().unit()));
                        for (Text line : tells ? recipe.live().first() : each.hint())
                            tooltip.add(ViewerSide.component(line));
                    });
            }
        }

        @Override
        public void draw(Shown recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            recipe.draw(ViewerSide.canvas(graphics));
            if (recipe.live() != null)
                recipe.live().draw(ViewerSide.canvas(graphics), mouseX, mouseY, ViewerSide.isDown(), true);
        }

        @Override
        public void createRecipeExtras(mezz.jei.api.gui.widgets.IRecipeExtrasBuilder builder, Shown recipe, IFocusGroup focuses) {
            if (recipe.live() != null)
                builder.addGuiEventListener(new mezz.jei.api.gui.inputs.IJeiGuiEventListener() {
                    @Override
                    public net.minecraft.client.gui.navigation.ScreenRectangle getArea() {
                        return new net.minecraft.client.gui.navigation.ScreenRectangle(0, 0, page.width(), page.height());
                    }

                    //? if >=1.21 {
                    @Override
                    public boolean mouseScrolled(double x, double y, double across, double by) {
                    //?} else {
                    /*@Override
                    public boolean mouseScrolled(double x, double y, double by) {
                    *///?}
                        return recipe.live().scrolled(x, y, by, net.minecraft.client.gui.screens.Screen.hasShiftDown());
                    }
                });
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, Shown recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
            for (Text line : recipe.hint(mouseX, mouseY))
                tooltip.add(ViewerSide.component(line));
            if (recipe.live() != null)
                for (Text line : recipe.live().hint(mouseX, mouseY, true))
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
