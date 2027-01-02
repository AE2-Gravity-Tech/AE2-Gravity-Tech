package com.lumina.bridge.legacy;

//? if >=1.8 {
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.recipe.RecipePage;
import com.lumina.bridge.recipe.RecipePage.Role;
import com.lumina.bridge.recipe.RecipePage.Shown;

import mezz.jei.api.IGuiHelper;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import mezz.jei.api.recipe.IRecipeWrapper;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;

/** Our pages in JEI, and its [+] for our pattern terminals. Made by JEI, where that is. */
@JEIPlugin
public final class JeiPages implements IModPlugin {
    private static IJeiRuntime runtime;
    private static final List<Runnable> LATER = new ArrayList<>();
    private static final List<Recipe> ADDED = new ArrayList<>();

    private static String uid(RecipePage page) {
        return ModId.ID + "." + page.id();
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry) {
        for (RecipePage page : com.lumina.bridge.recipe.RecipeShelf.PAGES)
            registry.addRecipeCategories(new Category(page, registry.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void register(IModRegistry registry) {
        com.lumina.bridge.recipe.RecipeShelf.late = JeiPages::add;
        for (RecipePage page : com.lumina.bridge.recipe.RecipeShelf.PAGES) {
            registry.addRecipes(wrapped(page), uid(page));
            for (String station : page.stations())
                if (!Stacks.isEmpty(ViewerSide.item(station)))
                    registry.addRecipeCatalyst(ViewerSide.item(station), uid(page));
        }
        registry.addGlobalGuiHandlers(new mezz.jei.api.gui.IGlobalGuiHandler() {       // JEI's keys work on what our screens draw by themselves, too
            @Override
            public Object getIngredientUnderMouse(int x, int y) {
                return ViewerSide.under(Minecraft.getMinecraft().currentScreen, x, y);
            }
        });
        ViewerSide.marks().forEach(registry.getJeiHelpers().getIngredientBlacklist()::addIngredientToBlacklist);
        try {       // AE2's own, which knows its own terminal only
            Constructor<?> made = Class.forName("appeng.integration.modules.jei.RecipeTransferHandler").getDeclaredConstructor(Class.class);
            made.setAccessible(true);
            registry.getRecipeTransferRegistry().addUniversalRecipeTransferHandler((IRecipeTransferHandler<?>) made.newInstance(TerminalContainer.class));
        } catch (ReflectiveOperationException e) {
            org.apache.logging.log4j.LogManager.getLogger(ModId.ID).warn("JEI cannot write into our pattern terminals", e);
        }
    }

    private static List<Recipe> wrapped(RecipePage page) {
        List<Recipe> out = new ArrayList<>();
        page.recipes().get().forEach(each -> out.add(new Recipe(each)));
        return out;
    }

    /** It has no way for other mods: its list is asked itself. */
    static int bookmark(java.util.Collection<com.lumina.bridge.key.Key> keys) {
        if (runtime == null)
            return -1;
        try {
            java.lang.reflect.Field of = runtime.getBookmarkOverlay().getClass().getDeclaredField("bookmarkList");
            of.setAccessible(true);
            Object list = of.get(runtime.getBookmarkOverlay());
            java.lang.reflect.Method add = list.getClass().getMethod("add", Object.class);
            int added = 0;
            for (com.lumina.bridge.key.Key key : keys)
                if (key.handle(com.lumina.bridge.key.Keys.ItemHandle.class) != null && Boolean.TRUE.equals(add.invoke(list, Stacks.of(key, 1))))
                    added++;
            return added;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** All recipes JEI shows, for who works on the engine. */
    private static final class Walk implements com.lumina.bridge.recipe.Gather.Walk {
        /** Those of the crafting table come from the server; the others make nothing, or not always the same. */
        private static final java.util.Set<String> WITHOUT = java.util.Set.of("minecraft.crafting", "jei.information", "minecraft.fuel", "minecraft.anvil");
        private final mezz.jei.api.IRecipeRegistry of;
        @SuppressWarnings("rawtypes")
        private final java.util.Iterator<IRecipeCategory> categories;
        private String category = "";
        private java.util.Iterator<?> recipes = java.util.Collections.emptyIterator();

        Walk(mezz.jei.api.IRecipeRegistry of) {
            this.of = of;
            categories = of.getRecipeCategories().iterator();
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean step(java.util.function.Consumer<com.lumina.bridge.recipe.Gather.Shown> to, java.util.Map<String, Integer> skipped) {
            if (recipes.hasNext()) {
                IIngredients has = new mezz.jei.ingredients.Ingredients();
                ((IRecipeWrapper) recipes.next()).getIngredients(has);
                to.accept(new com.lumina.bridge.recipe.Gather.Shown(null, category, slots(has.getInputs(VanillaTypes.ITEM), has.getInputs(VanillaTypes.FLUID)),
                        slots(has.getOutputs(VanillaTypes.ITEM), has.getOutputs(VanillaTypes.FLUID))));
                return true;
            }
            if (!categories.hasNext())
                return false;
            IRecipeCategory<IRecipeWrapper> next = categories.next();
            category = next.getUid();
            List<IRecipeWrapper> all = of.getRecipeWrappers(next);
            if (!WITHOUT.contains(category))
                recipes = all.iterator();
            else if (!all.isEmpty())
                skipped.merge(category, all.size(), Integer::sum);
            return true;
        }

        private static List<List<com.lumina.bridge.network.NetworkPattern.Stack>> slots(List<List<ItemStack>> items, List<List<net.minecraftforge.fluids.FluidStack>> fluids) {
            List<List<com.lumina.bridge.network.NetworkPattern.Stack>> out = new ArrayList<>();
            for (List<ItemStack> slot : items) {
                List<com.lumina.bridge.network.NetworkPattern.Stack> options = new ArrayList<>();
                for (ItemStack each : slot)
                    if (!Stacks.isEmpty(each) && options.size() < com.lumina.bridge.recipe.Gather.MOST_OPTIONS)
                        options.add(new com.lumina.bridge.network.NetworkPattern.Stack(com.lumina.bridge.key.Keys.of(each), each.getCount()));
                if (!options.isEmpty())
                    out.add(options);
            }
            for (List<net.minecraftforge.fluids.FluidStack> slot : fluids) {
                List<com.lumina.bridge.network.NetworkPattern.Stack> options = new ArrayList<>();
                for (net.minecraftforge.fluids.FluidStack each : slot)
                    if (each != null && options.size() < com.lumina.bridge.recipe.Gather.MOST_OPTIONS)
                        options.add(new com.lumina.bridge.network.NetworkPattern.Stack(com.lumina.bridge.key.Keys.of(each), each.amount));
                if (!options.isEmpty())
                    out.add(options);
            }
            return out;
        }
    }

    /** Opens a page, by its id. */
    public static void show(String page) {
        runtime.getRecipesGui().showCategories(java.util.Collections.singletonList(ModId.ID + "." + page));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime now) {
        runtime = now;
        com.lumina.bridge.recipe.Gather.viewer = () -> runtime == null ? null : new Walk(runtime.getRecipeRegistry());
        LATER.forEach(Runnable::run);
        LATER.clear();
    }

    /** JEI reads recipes once: those only a server knows come when it has told them. */
    static void add(RecipePage page) {
        Runnable add = () -> {
            // of a world before
            ADDED.forEach(each -> runtime.getRecipeRegistry().removeRecipe(each, uid(page)));
            ADDED.clear();
            ADDED.addAll(wrapped(page));
            ADDED.forEach(each -> runtime.getRecipeRegistry().addRecipe(each, uid(page)));
        };
        if (runtime == null)
            LATER.add(add);
        else
            add.run();
    }

    static final class Recipe implements IRecipeWrapper {
        final Shown shown;

        Recipe(Shown shown) {
            this.shown = shown;
        }

        @Override
        public void getIngredients(IIngredients ingredients) {
            List<List<ItemStack>> in = new ArrayList<>(), out = new ArrayList<>();
            for (RecipePage.Slot slot : shown.slots())
                (slot.role() == Role.OUT ? out : in).add(ViewerSide.stacks(slot));
            shown.also().forEach(each -> in.add(java.util.Collections.singletonList(Stacks.of(each.key(), 1))));
            ingredients.setInputLists(VanillaTypes.ITEM, in);
            ingredients.setOutputLists(VanillaTypes.ITEM, out);
        }

        @Override
        public void drawInfo(Minecraft minecraft, int width, int height, int mouseX, int mouseY) {
            shown.draw(ViewerSide.canvas());
            if (shown.live() != null)       // JEI keeps the wheel for its pages
                shown.live().draw(ViewerSide.canvas(), mouseX, mouseY, org.lwjgl.input.Mouse.isButtonDown(0), false);
        }

        @Override
        public List<String> getTooltipStrings(int x, int y) {
            List<String> out = new ArrayList<>();
            for (Text line : shown.hint(x, y))
                out.add(LegacyPlayer.component(line).getFormattedText());
            if (shown.live() != null)
                for (Text line : shown.live().hint(x, y, false))
                    out.add(LegacyPlayer.component(line).getFormattedText());
            return out;
        }
    }

    private static final class Category implements IRecipeCategory<Recipe> {
        private final RecipePage page;
        private final IDrawable background, icon;

        Category(RecipePage page, IGuiHelper gui) {
            this.page = page;
            background = gui.createBlankDrawable(page.width(), page.height());
            icon = gui.createDrawableIngredient(ViewerSide.item(page.icon()));
        }

        @Override
        public String getUid() {
            return uid(page);
        }

        @Override
        public String getTitle() {
            return LegacyPlayer.component(page.title()).getUnformattedText();
        }

        @Override
        public String getModName() {
            return ModId.NAME;
        }

        @Override
        public IDrawable getBackground() {
            return background;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayout layout, Recipe recipe, IIngredients ingredients) {
            IGuiItemStackGroup items = layout.getItemStacks();
            List<RecipePage.Slot> slots = recipe.shown.slots();
            for (int i = 0; i < slots.size(); i++) {
                items.init(i, slots.get(i).role() != Role.OUT, slots.get(i).x(), slots.get(i).y());
                items.set(i, ViewerSide.stacks(slots.get(i)));
            }
            items.addTooltipCallback((slot, input, stack, tooltip) -> {
                tooltip.addAll(ViewerSide.hint(slots.get(slot)));
                if (slot == 0 && recipe.shown.live() != null)
                    recipe.shown.live().first().forEach(line -> tooltip.add(LegacyPlayer.component(line).getFormattedText()));
            });
        }
    }
}
//?}
