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
        com.lumina.bridge.recipe.Gather.viewer = Walk::new;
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
        for (String kind : new String[]{"crafting", "crafting2x2"})
            API.registerGuiOverlay(TerminalGui.class, kind);
    }

    // [?] for the recipes of every mod, looked for when a terminal is opened: by then all of them are there
    static void fill() {
        for (java.util.List<codechicken.nei.recipe.ICraftingHandler> all : java.util.Arrays.asList(codechicken.nei.recipe.GuiCraftingRecipe.craftinghandlers, codechicken.nei.recipe.GuiCraftingRecipe.serialCraftingHandlers))
            for (codechicken.nei.recipe.ICraftingHandler each : all)
                if (each.getOverlayIdentifier() != null && !codechicken.nei.recipe.RecipeInfo.hasOverlayHandler(TerminalGui.class, each.getOverlayIdentifier()))
                    API.registerGuiOverlayHandler(TerminalGui.class, new Fill(), each.getOverlayIdentifier());
    }

    // all recipes NEI shows, for who works on the engine; one handler each step, as it only gives all of its recipes at once
    private static final class Walk implements com.lumina.bridge.recipe.Gather.Walk {
        private final java.util.Iterator<codechicken.nei.recipe.ICraftingHandler> handlers;
        private codechicken.nei.recipe.ICraftingHandler open;
        private int at;

        Walk() {
            java.util.List<codechicken.nei.recipe.ICraftingHandler> all = new ArrayList<>(codechicken.nei.recipe.GuiCraftingRecipe.craftinghandlers);
            all.addAll(codechicken.nei.recipe.GuiCraftingRecipe.serialCraftingHandlers);
            handlers = all.iterator();
        }

        private static String name(codechicken.nei.recipe.ICraftingHandler of) {
            return of.getOverlayIdentifier() != null ? of.getOverlayIdentifier() : of.getHandlerId();
        }

        @Override
        public boolean step(java.util.function.Consumer<com.lumina.bridge.recipe.Gather.Shown> to, java.util.Map<String, Integer> skipped) {
            if (open != null && at < open.numRecipes()) {
                int i = at++;
                java.util.List<PositionedStack> out = new ArrayList<>();
                if (open.getResultStack(i) != null)
                    out.add(open.getResultStack(i));
                else
                    out.addAll(open.getResultStacks(i));
                if (!(open instanceof codechicken.nei.recipe.FurnaceRecipeHandler))      // whose others are what it burns
                    out.addAll(open.getOtherStacks(i));
                if (open instanceof Pages ours)
                    to.accept(ours(((Pages.Recipe) ours.arecipes.get(i)).shown, name(open)));
                else
                    to.accept(new com.lumina.bridge.recipe.Gather.Shown(null, name(open), slots(open.getIngredientStacks(i)), slots(out)));
                return true;
            }
            open = null;
            if (!handlers.hasNext())
                return false;
            codechicken.nei.recipe.ICraftingHandler next = handlers.next();
            if (next.getOverlayIdentifier() == null || next.getOverlayIdentifier().startsWith("crafting")
                    || next.getOverlayIdentifier().equals("fuel") || next.getOverlayIdentifier().equals("repair"))
                return true;        // crafting comes from the server, those two make nothing; without a name there is no asking for all of it
            try {
                open = next.getRecipeHandler(next.getOverlayIdentifier());
                at = 0;
            } catch (RuntimeException e) {
                skipped.merge(name(next), 1, Integer::sum);
            }
            return true;
        }

        private static com.lumina.bridge.recipe.Gather.Shown ours(Shown of, String name) {
            java.util.List<java.util.List<com.lumina.bridge.network.NetworkPattern.Stack>> in = new ArrayList<>(), out = new ArrayList<>();
            for (RecipePage.Slot slot : of.slots())
                if (slot.role() != Role.KEPT && !slot.options().isEmpty())
                    (slot.role() == Role.OUT ? out : in).add(new ArrayList<>(slot.options()));
            return new com.lumina.bridge.recipe.Gather.Shown(null, name, in, out);
        }

        private static java.util.List<java.util.List<com.lumina.bridge.network.NetworkPattern.Stack>> slots(java.util.List<PositionedStack> of) {
            java.util.List<java.util.List<com.lumina.bridge.network.NetworkPattern.Stack>> out = new ArrayList<>();
            for (PositionedStack each : of) {
                java.util.List<com.lumina.bridge.network.NetworkPattern.Stack> options = new ArrayList<>();
                for (ItemStack stack : each.items)
                    if (stack != null && stack.getItem() != null && options.size() < com.lumina.bridge.recipe.Gather.MOST_OPTIONS) {
                        ItemStack one = stack.copy();
                        if (one.getItemDamage() == net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE)
                            one.setItemDamage(0);
                        options.add(new com.lumina.bridge.network.NetworkPattern.Stack(com.lumina.bridge.key.Keys.of(one), Math.max(1, one.stackSize)));
                    }
                if (!options.isEmpty())
                    out.add(options);
            }
            return out;
        }
    }

    // lays a recipe out in the terminal; AE2's own looks for slots that its terminal has no more, and lays out nothing
    private static final class Fill implements codechicken.nei.api.IOverlayHandler {
        private static final int GRID = 3, LEFT = 25, TOP = 6, WIDE = 18;

        @Override
        public void overlayRecipe(net.minecraft.client.gui.inventory.GuiContainer gui, codechicken.nei.recipe.IRecipeHandler recipe, int index, boolean shift) {
            if (!(gui.inventorySlots instanceof TerminalContainer open))
                return;
            java.util.Map<com.lumina.bridge.key.Key, Long> in = new java.util.LinkedHashMap<>(), out = new java.util.LinkedHashMap<>();
            if (recipe instanceof Pages ours)
                for (RecipePage.Slot slot : ((Pages.Recipe) ours.arecipes.get(index)).shown.slots()) {
                    if (slot.role() != Role.KEPT && !slot.options().isEmpty())
                        (slot.role() == Role.OUT ? out : in).merge(slot.options().get(0).key(), slot.options().get(0).amount(), Long::sum);
                }
            else {
                boolean table = String.valueOf(recipe.getOverlayIdentifier()).startsWith("crafting");
                for (PositionedStack each : recipe.getIngredientStacks(index))
                    if (!table)
                        add(in, each);
                add(out, recipe.getResultStack(index));
                if (!table && !(recipe instanceof codechicken.nei.recipe.FurnaceRecipeHandler))      // whose others are what it burns
                    recipe.getOtherStacks(index).forEach(each -> add(out, each));
                if (table) {        // as it lies in the grid
                    lay(open.inputsSync, java.util.Collections.emptyMap());
                    for (PositionedStack each : recipe.getIngredientStacks(index))
                        if (each.item != null)
                            put(open.inputsSync, (each.relx - LEFT) / WIDE + (each.rely - TOP) / WIDE * GRID, com.lumina.bridge.key.Keys.of(each.item), 1);
                    lay(open.outputsSync, out);
                    return;
                }
            }
            lay(open.inputsSync, in);
            lay(open.outputsSync, out);
        }

        private static void add(java.util.Map<com.lumina.bridge.key.Key, Long> to, PositionedStack each) {
            if (each != null && each.item != null)
                to.merge(com.lumina.bridge.key.Keys.of(each.item), (long) Math.max(1, each.item.stackSize), Long::sum);
        }

        private static void lay(appeng.container.sync.handlers.AEStackInventorySyncHandler slots, java.util.Map<com.lumina.bridge.key.Key, Long> what) {
            java.util.Iterator<java.util.Map.Entry<com.lumina.bridge.key.Key, Long>> next = what.entrySet().iterator();
            for (int i = 0; i < slots.get().getSizeInventory(); i++) {
                java.util.Map.Entry<com.lumina.bridge.key.Key, Long> each = next.hasNext() ? next.next() : null;
                put(slots, i, each == null ? null : each.getKey(), each == null ? 0 : each.getValue());
            }
        }

        private static void put(appeng.container.sync.handlers.AEStackInventorySyncHandler slots, int at, com.lumina.bridge.key.Key what, long amount) {
            if (at < 0 || at >= slots.get().getSizeInventory())
                return;
            appeng.api.storage.data.IAEStack<?> stack = what == null ? null : Ae2Stacks.item(what, amount);
            slots.applyAndQueueDelta(new appeng.container.sync.deltas.AEStackInventoryDelta(at, stack != null || what == null ? stack : Ae2Stacks.fluid(what, amount)));
        }
    }

    static int bookmark(java.util.Collection<com.lumina.bridge.key.Key> keys) {
        int added = 0;
        for (com.lumina.bridge.key.Key key : keys) {
            ItemStack stack = key.handle(com.lumina.bridge.key.Keys.ItemHandle.class) == null ? null : Stacks.of(key, 1);
            if (stack != null && codechicken.nei.ItemPanels.bookmarkPanel.addItem(stack))
                added++;
        }
        return added;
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
            load(recipe -> recipe.contains(recipe.in, used) || recipe.shown.also().stream().anyMatch(each -> codechicken.nei.NEIServerUtils.areStacksSameTypeCrafting(Stacks.of(each.key(), 1), used)));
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
            Shown shown = ((Recipe) arecipes.get(recipe)).shown;
            shown.draw(ViewerSide.canvas());
            if (shown.live() != null && mouse(recipe) != null)      // the wheel is NEI's own, for its pages
                shown.live().draw(ViewerSide.canvas(), mouse(recipe).x, mouse(recipe).y, org.lwjgl.input.Mouse.isButtonDown(0), false);
            org.lwjgl.opengl.GL11.glPopMatrix();
        }

        // from the recipe's corner
        private java.awt.@org.jetbrains.annotations.Nullable Point mouse(int recipe) {
            if (!(net.minecraft.client.Minecraft.getMinecraft().currentScreen instanceof GuiRecipe<?> gui))
                return null;
            java.awt.Point at = gui.getRecipeMousePosition(recipe);
            return new java.awt.Point(at.x - left(), at.y - TOP);
        }

        @Override
        public void drawForeground(int recipe) {
        }

        @Override
        public List<String> handleTooltip(GuiRecipe<?> gui, List<String> tip, int recipe) {
            Shown shown = ((Recipe) arecipes.get(recipe)).shown;
            java.awt.Point at = shown.live() == null || !tip.isEmpty() ? null : mouse(recipe);
            if (at != null)
                for (com.lumina.bridge.content.Text line : shown.live().hint(at.x, at.y, false))
                    tip.add(LegacyPlayer.component(line).getFormattedText());
            return tip;
        }

        @Override
        public List<String> handleItemTooltip(GuiRecipe<?> gui, ItemStack stack, List<String> tip, int recipe) {
            if (stack != null) {
                Recipe shown = (Recipe) arecipes.get(recipe);
                shown.hints.forEach((at, slot) -> {
                    if (gui.isMouseOver(at, recipe))
                        tip.addAll(ViewerSide.hint(slot));
                    if (gui.isMouseOver(at, recipe) && shown.shown.live() != null && slot == shown.shown.slots().get(0))
                        shown.shown.live().first().forEach(line -> tip.add(LegacyPlayer.component(line).getFormattedText()));
                });
            }
            return tip;
        }
    }
}
*///?}
