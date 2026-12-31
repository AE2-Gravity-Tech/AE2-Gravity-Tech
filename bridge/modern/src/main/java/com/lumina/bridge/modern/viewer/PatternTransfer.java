package com.lumina.bridge.modern.viewer;

//? if <26.1 {
import com.lumina.bridge.modern.TerminalMenu;
import com.lumina.bridge.modern.client.ViewerSide;
import mezz.jei.api.registration.IRecipeTransferRegistration;
//? if >=1.21 {
import appeng.api.stacks.GenericStack;
import appeng.integration.modules.itemlists.EncodingHelper;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
//?} else {
/*import appeng.integration.modules.jei.transfer.EncodePatternTransferHandler;
*///?}

/** JEI's [+] writes a recipe into our pattern terminals as into AE2's. */
final class PatternTransfer {
    private PatternTransfer() {
    }

    //? if <1.21 {
    /*static void register(IRecipeTransferRegistration registration) {
        registration.addUniversalRecipeTransferHandler(new EncodePatternTransferHandler<>(ViewerSide.terminal(), TerminalMenu.class, registration.getTransferHelper()));
    }
    *///?} else {
    // AE2 for this version leaves JEI to another mod, which may not be there
    static void register(IRecipeTransferRegistration registration) {
        registration.addUniversalRecipeTransferHandler(new Handler(registration.getTransferHelper()));
    }

    private record Handler(IRecipeTransferHandlerHelper helper) implements IUniversalRecipeTransferHandler<TerminalMenu> {
        @Override
        public Class<? extends TerminalMenu> getContainerClass() {
            return TerminalMenu.class;
        }

        @Override
        public Optional<MenuType<TerminalMenu>> getMenuType() {
            return Optional.empty();
        }

        @Override
        public @Nullable IRecipeTransferError transferRecipe(TerminalMenu menu, Object recipe, IRecipeSlotsView slots, Player player, boolean most, boolean now) {
            boolean crafting = recipe instanceof RecipeHolder<?> holder && EncodingHelper.isSupportedCraftingRecipe(holder.value());
            // all that would serve of each, so that AE2 takes what the network has
            List<List<GenericStack>> in = new ArrayList<>();
            for (IRecipeSlotView slot : slots.getSlotViews(RecipeIngredientRole.INPUT)) {
                List<GenericStack> options = slot.getAllIngredients().map(Handler::stack).filter(Objects::nonNull).toList();
                if (crafting || !options.isEmpty())
                    in.add(options);
            }
            List<GenericStack> out = new ArrayList<>();
            for (IRecipeSlotView slot : slots.getSlotViews(RecipeIngredientRole.OUTPUT))
                slot.getDisplayedIngredient().or(() -> slot.getAllIngredients().findFirst()).map(Handler::stack).ifPresent(out::add);
            if (in.isEmpty() || out.isEmpty())
                return helper.createUserErrorWithTooltip(Component.translatable("ae2_gvt.jei.pattern_needs_input_and_output"));
            if (now) {
                if (crafting)
                    EncodingHelper.encodeCraftingRecipe(menu, (RecipeHolder<?>) recipe, in, stack -> true);
                else
                    EncodingHelper.encodeProcessingRecipe(menu, in, out);
            }
            return null;
        }

        private static @Nullable GenericStack stack(ITypedIngredient<?> of) {
            Optional<ItemStack> item = of.getItemStack();
            if (item.isPresent())
                return ViewerSide.meant(item.get());
            return of.getIngredient(NeoForgeTypes.FLUID_STACK).map(GenericStack::fromFluidStack).orElse(null);
        }
    }
    //?}
}
//?}
