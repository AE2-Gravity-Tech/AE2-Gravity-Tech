package com.lumina.bridge.modern.viewer;

//? if <26.1 {
import appeng.api.stacks.AEFluidKey;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.modern.TerminalMenu;
import com.lumina.bridge.modern.client.ViewerSide;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.recipe.RecipePage;
import com.lumina.bridge.recipe.RecipeShelf;
import com.lumina.bridge.recipe.RecipePage.Role;
import com.lumina.bridge.recipe.RecipePage.Shown;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Our pages in EMI, and its [+] for our pattern terminals. Made by EMI, where that is. */
@EmiEntrypoint
public final class EmiPages implements EmiPlugin {
    private static final java.util.Map<String, EmiRecipeCategory> CATEGORIES = new java.util.HashMap<>();

    /** Opens a page, by its id. */
    public static void show(String page) {
        dev.emi.emi.api.EmiApi.displayRecipeCategory(CATEGORIES.get(page));
    }

    @Override
    public void register(EmiRegistry registry) {
        for (RecipePage page : RecipeShelf.PAGES) {
            EmiRecipeCategory category = new EmiRecipeCategory(ViewerSide.id(page.id()), EmiStack.of(ViewerSide.item(page.icon()))) {
                @Override
                public Component getName() {
                    return ViewerSide.component(page.title());
                }
            };
            registry.addCategory(category);
            CATEGORIES.put(page.id(), category);
            for (String station : page.stations())
                if (!ViewerSide.item(station).isEmpty())
                    registry.addWorkstation(category, EmiStack.of(ViewerSide.item(station)));
            for (Shown each : page.recipes().get())
                registry.addRecipe(new Page(category, page, each));
        }
        // EMI's keys work on what our screens draw by themselves, too
        registry.addGenericStackProvider((screen, x, y) -> {
            var hit = ViewerSide.isOurs(screen) ? com.lumina.bridge.screen.Hovers.at(x, y) : null;
            return hit == null ? dev.emi.emi.api.stack.EmiStackInteraction.EMPTY : new dev.emi.emi.api.stack.EmiStackInteraction(Page.stack(new Stack(hit.key(), Math.max(1, hit.key().amountPerUnit()))));
        });
        registry.addGenericScreenBoundsProvider(screen -> ViewerSide.isPage(screen) ? new dev.emi.emi.api.widget.Bounds(0, 0, screen.width, screen.height) : dev.emi.emi.api.widget.Bounds.EMPTY);
        for (ItemStack mark : ViewerSide.marks())
            registry.removeEmiStacks(EmiStack.of(mark));
        registry.addRecipeHandler(ViewerSide.terminal(), new appeng.integration.modules.emi.EmiEncodePatternHandler<>(TerminalMenu.class));
    }

    /** False before EMI is ready. */
    public static boolean bookmark(java.util.Collection<com.lumina.bridge.key.Key> keys, java.util.Set<com.lumina.bridge.key.Key> added) {
        if (!dev.emi.emi.runtime.EmiReloadManager.isLoaded())
            return false;
        for (com.lumina.bridge.key.Key key : keys) {
            EmiStack stack = Page.stack(new Stack(key, Math.max(1, key.amountPerUnit())));
            if (dev.emi.emi.runtime.EmiFavorites.favorites.stream().noneMatch(f -> EmiIngredient.areEqual(f.getStack(), stack))) {
                dev.emi.emi.runtime.EmiFavorites.addFavorite(stack);
                added.add(key);
            }
        }
        return true;
    }

    private record Page(EmiRecipeCategory category, RecipePage page, Shown shown) implements EmiRecipe {
        private static EmiStack stack(Stack of) {
            AEFluidKey fluid = of.key().handle(AEFluidKey.class);
            return fluid != null ? EmiStack.of(fluid.getFluid(), of.amount()) : EmiStack.of(ViewerSide.stack(of.key()), of.amount());
        }

        private static EmiIngredient any(RecipePage.Slot slot) {
            List<EmiStack> out = new ArrayList<>();
            slot.options().forEach(each -> out.add(stack(each)));
            return EmiIngredient.of(out, slot.options().get(0).amount());
        }

        private List<EmiIngredient> of(Role role) {
            List<EmiIngredient> out = new ArrayList<>();
            for (RecipePage.Slot slot : shown.slots())
                if (slot.role() == role)
                    out.add(any(slot));
            return out;
        }

        @Override
        public EmiRecipeCategory getCategory() {
            return category;
        }

        @Override
        public @Nullable ResourceLocation getId() {
            return ViewerSide.id("/" + page.id() + "/" + shown.id().replace(':', '/'));
        }

        @Override
        public List<EmiIngredient> getInputs() {
            return of(Role.IN);
        }

        @Override
        public List<EmiIngredient> getCatalysts() {
            List<EmiIngredient> out = of(Role.KEPT);
            shown.also().forEach(each -> out.add(stack(each)));
            return out;
        }

        @Override
        public List<EmiStack> getOutputs() {
            List<EmiStack> out = new ArrayList<>();
            for (RecipePage.Slot slot : shown.slots())
                if (slot.role() == Role.OUT)
                    out.add(stack(slot.options().get(0)));
            return out;
        }

        @Override
        public int getDisplayWidth() {
            return page.width();
        }

        @Override
        public int getDisplayHeight() {
            return page.height();
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addDrawable(0, 0, page.width(), page.height(), (graphics, mouseX, mouseY, delta) -> {
                        shown.draw(ViewerSide.canvas(graphics));
                        if (shown.live() != null)       // EMI keeps the wheel for its pages
                            shown.live().draw(ViewerSide.canvas(graphics), mouseX, mouseY, ViewerSide.isDown(), false);
                    })
                    .tooltipText((x, y) -> {
                        List<Component> out = new ArrayList<>();
                        shown.hint(x, y).forEach(line -> out.add(ViewerSide.component(line)));
                        if (shown.live() != null)
                            shown.live().hint(x, y, false).forEach(line -> out.add(ViewerSide.component(line)));
                        return out;
                    });
            for (RecipePage.Slot slot : shown.slots()) {
                SlotWidget widget = widgets.add(new Counted(any(slot), slot)).drawBack(false);
                for (Text line : shown.live() != null && slot == shown.slots().get(0) ? shown.live().first() : slot.hint())
                    widget.appendTooltip(ViewerSide.component(line));
                if (slot.role() == Role.OUT)
                    widget.recipeContext(this);
            }
        }
    }

    /** With the amount as AE2 writes it: EMI's own is wider than the slot from four figures on. */
    private static final class Counted extends SlotWidget {
        private final Stack first;

        Counted(EmiIngredient stack, RecipePage.Slot slot) {
            super(stack, slot.x(), slot.y());
            first = slot.options().get(0);
            if (isLong())
                appendTooltip(Component.literal("× " + java.text.NumberFormat.getInstance().format(first.amount())));
        }

        private boolean isLong() {
            return first.key().handle(AEFluidKey.class) == null && first.amount() >= 100;
        }

        @Override
        public void drawStack(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            if (!isLong()) {
                super.drawStack(graphics, mouseX, mouseY, delta);
                return;
            }
            int x = getBounds().x() + 1, y = getBounds().y() + 1;
            getStack().render(graphics, x, y, delta, ~EmiIngredient.RENDER_AMOUNT);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            ViewerSide.canvas(graphics).amount(Shapes.brief(first.key(), first.amount()), x, y);
            graphics.pose().popPose();
        }
    }
}
//?}
