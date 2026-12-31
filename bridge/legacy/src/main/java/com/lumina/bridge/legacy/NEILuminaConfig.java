package com.lumina.bridge.legacy;

//? if <1.8 {
/*import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.recipe.RecipePage;
import com.lumina.bridge.recipe.RecipePage.Role;
import com.lumina.bridge.recipe.RecipePage.Shown;

import codechicken.nei.PositionedStack;
import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.item.ItemStack;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

// Our pages in NEI, and its [?] for our pattern terminals. NEI finds it by its name.
public final class NEILuminaConfig implements IConfigureNEI {
    @Override
    public void loadConfig() {
        for (RecipePage page : com.lumina.bridge.recipe.RecipeShelf.PAGES) {
            Pages handler = new Pages(page);
            API.registerRecipeHandler(handler);
            API.registerUsageHandler(handler);
            for (String station : page.stations())
                if (!Stacks.isEmpty(ViewerSide.item(station)))
                    API.addRecipeCatalyst(ViewerSide.item(station), handler.getOverlayIdentifier());
        }
        codechicken.nei.guihook.GuiContainerManager.addObjectHandler(new codechicken.nei.guihook.IContainerObjectHandler() {
            @Override
            public void guiTick(net.minecraft.client.gui.inventory.GuiContainer gui) {
            }

            @Override
            public void refresh(net.minecraft.client.gui.inventory.GuiContainer gui) {
            }

            @Override
            public void load(net.minecraft.client.gui.inventory.GuiContainer gui) {
            }

            @Override
            public ItemStack getStackUnderMouse(net.minecraft.client.gui.inventory.GuiContainer gui, int x, int y) {
                return ViewerSide.under(gui, x, y);
            }

            @Override
            public boolean objectUnderMouse(net.minecraft.client.gui.inventory.GuiContainer gui, int x, int y) {
                return false;
            }

            @Override
            public boolean shouldShowTooltip(net.minecraft.client.gui.inventory.GuiContainer gui) {
                return true;
            }
        });
        ViewerSide.marks().forEach(API::hideItem);
        for (String kind : new String[]{"crafting", "crafting2x2"}) {
            API.registerGuiOverlay(TerminalGui.class, kind);
            API.registerGuiOverlayHandler(TerminalGui.class, new appeng.integration.modules.NEIHelpers.NEICraftingHandler(6, 75), kind);
        }
        for (String kind : new String[]{"smelting"})
            API.registerGuiOverlayHandler(TerminalGui.class, new appeng.integration.modules.NEIHelpers.NEICraftingHandler(6, 75), kind);
        for (RecipePage page : com.lumina.bridge.recipe.RecipeShelf.PAGES)
            API.registerGuiOverlayHandler(TerminalGui.class, new appeng.integration.modules.NEIHelpers.NEICraftingHandler(6, 75), ModId.ID + "." + page.id());
    }

    // Opens a page, by its id
    public static void show(String page) {
        codechicken.nei.recipe.GuiCraftingRecipe.openRecipeGui(ModId.ID + "." + page);
    }

    @Override
    public String getName() {
        return ModId.NAME;
    }

    @Override
    public String getVersion() {
        return "1";
    }

    public static final class Pages extends TemplateRecipeHandler {
        private static final int TOP = 4;
        private final RecipePage page;

        Pages(RecipePage page) {
            this.page = page;
        }

        @Override
        public TemplateRecipeHandler newInstance() {
            Pages made = new Pages(page);
            made.loadTransferRects();
            return made;
        }

        private int left() {
            return Math.max(0, (166 - page.width()) / 2);
        }

        private final class Recipe extends CachedRecipe {
            private final Shown shown;
            private final java.util.Map<PositionedStack, RecipePage.Slot> hints = new java.util.IdentityHashMap<>();
            private final List<PositionedStack> in = new ArrayList<>(), out = new ArrayList<>();

            Recipe(Shown shown) {
                this.shown = shown;
                for (RecipePage.Slot slot : shown.slots())
                    if (!ViewerSide.stacks(slot).isEmpty()) {
                        PositionedStack at = new PositionedStack(ViewerSide.stacks(slot), left() + slot.x() + 1, TOP + slot.y() + 1);
                        (slot.role() == Role.OUT ? out : in).add(at);
                        hints.put(at, slot);
                    }
            }

            @Override
            public PositionedStack getResult() {
                return null;
            }

            @Override
            public List<PositionedStack> getIngredients() {
                return getCycledIngredients(cycleticks / 20, in);
            }

            @Override
            public List<PositionedStack> getOtherStacks() {
                return out;
            }
        }

        private void load(java.util.function.Predicate<Recipe> wanted) {
            for (Shown each : page.recipes().get()) {
                Recipe recipe = new Recipe(each);
                if (wanted.test(recipe))
                    arecipes.add(recipe);
            }
        }

        @Override
        public void loadCraftingRecipes(String kind, Object... results) {
            if (kind.equals(getOverlayIdentifier()))
                load(recipe -> true);
            else
                super.loadCraftingRecipes(kind, results);
        }

        @Override
        public void loadCraftingRecipes(ItemStack result) {
            load(recipe -> recipe.contains(recipe.out, result));
        }

        @Override
        public void loadUsageRecipes(ItemStack used) {
            load(recipe -> recipe.contains(recipe.in, used));
        }

        @Override
        public void loadTransferRects() {
            if (page == null)       // still being made
                return;
            transferRects.add(new RecipeTransferRect(new Rectangle(left() + page.width() / 2 - 12, TOP, 24, 16), getOverlayIdentifier()));
        }

        @Override
        public String getRecipeName() {
            return LegacyPlayer.component(page.title()).getUnformattedText();
        }

        @Override
        public String getGuiTexture() {
            return "nei:textures/gui/recipebg.png";
        }

        @Override
        public String getHandlerId() {       // NEI takes one of each
            return getClass().getName() + "." + page.id();
        }

        @Override
        public String getOverlayIdentifier() {
            return ModId.ID + "." + page.id();
        }

        @Override
        public int recipiesPerPage() {
            return Math.max(1, 130 / (page.height() + 2 * TOP));
        }

        @Override
        public void drawBackground(int recipe) {
            org.lwjgl.opengl.GL11.glColor4f(1, 1, 1, 1);
            org.lwjgl.opengl.GL11.glPushMatrix();
            org.lwjgl.opengl.GL11.glTranslatef(left(), TOP, 0);
            ((Recipe) arecipes.get(recipe)).shown.draw(ViewerSide.canvas());
            org.lwjgl.opengl.GL11.glPopMatrix();
        }

        @Override
        public void drawForeground(int recipe) {
        }

        @Override
        public List<String> handleItemTooltip(GuiRecipe<?> gui, ItemStack stack, List<String> tip, int recipe) {
            if (stack != null) {
                Recipe shown = (Recipe) arecipes.get(recipe);
                shown.hints.forEach((at, slot) -> {
                    if (gui.isMouseOver(at, recipe))
                        tip.addAll(ViewerSide.hint(slot));
                });
            }
            return tip;
        }
    }
}
*///?}
