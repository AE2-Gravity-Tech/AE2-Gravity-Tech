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
            return of(Role.KEPT);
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
            widgets.addDrawable(0, 0, page.width(), page.height(), (graphics, mouseX, mouseY, delta) -> shown.draw(ViewerSide.canvas(graphics)))
                    .tooltipText((x, y) -> {
                        List<Component> out = new ArrayList<>();
                        shown.hint(x, y).forEach(line -> out.add(ViewerSide.component(line)));
                        return out;
                    });
            for (RecipePage.Slot slot : shown.slots()) {
                SlotWidget widget = widgets.addSlot(any(slot), slot.x(), slot.y()).drawBack(false);
                for (Text line : slot.hint())
                    widget.appendTooltip(ViewerSide.component(line));
                if (slot.role() == Role.OUT)
                    widget.recipeContext(this);
            }
        }
    }
}
//?}
