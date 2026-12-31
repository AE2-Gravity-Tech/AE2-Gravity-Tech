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

    /** Opens a page, by its id. */
    public static void show(String page) {
        runtime.getRecipesGui().showCategories(java.util.Collections.singletonList(ModId.ID + "." + page));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime now) {
        runtime = now;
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
            ingredients.setInputLists(VanillaTypes.ITEM, in);
            ingredients.setOutputLists(VanillaTypes.ITEM, out);
        }

        @Override
        public void drawInfo(Minecraft minecraft, int width, int height, int mouseX, int mouseY) {
            shown.draw(ViewerSide.canvas());
        }

        @Override
        public List<String> getTooltipStrings(int x, int y) {
            List<String> out = new ArrayList<>();
            for (Text line : shown.hint(x, y))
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
            items.addTooltipCallback((slot, input, stack, tooltip) -> tooltip.addAll(ViewerSide.hint(slots.get(slot))));
        }
    }
}
//?}
