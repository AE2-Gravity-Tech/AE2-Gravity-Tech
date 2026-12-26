package com.lumina.ae2_gvt.integration.jei;

import java.util.List;

import com.lumina.ae2_gvt.AE2GravityTech;

import appeng.api.client.AEKeyRendering;
import appeng.api.integrations.jei.IngredientConverter;
import appeng.api.integrations.jei.IngredientConverters;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * Any AE2 key that is neither an item nor a fluid (a data stream, a mod's own energy ...) as a JEI ingredient, so a recipe
 * can show it in a slot. Drawn by AE2's own renderer for the key, so no mod has to give JEI a type of its own. Registered
 * with no ingredients: it only ever appears inside recipes, never in the ingredient list. The ingredient carries its
 * amount, so filling a pattern from the recipe writes the right one.
 */
final class KeyIngredient {
    static final IIngredientType<GenericStack> TYPE = new IIngredientType<>() {
        @Override
        public Class<? extends GenericStack> getIngredientClass() {
            return GenericStack.class;
        }

        @Override
        public String getUid() {
            return AE2GravityTech.MODID + ":key";
        }
    };

    static final IIngredientHelper<GenericStack> HELPER = new IIngredientHelper<>() {
        @Override
        public IIngredientType<GenericStack> getIngredientType() {
            return TYPE;
        }

        @Override
        public String getDisplayName(GenericStack stack) {
            return stack.what().getDisplayName().getString();
        }

        @Override
        public String getUniqueId(GenericStack stack, UidContext context) {
            return stack.what().getType().getId() + "/" + stack.what().getId();
        }

        @Override
        public Object getUid(GenericStack stack, UidContext context) {
            return stack.what();
        }

        @Override
        public ResourceLocation getResourceLocation(GenericStack stack) {
            return stack.what().getId();
        }

        @Override
        public long getAmount(GenericStack stack) {
            return stack.amount();
        }

        @Override
        public GenericStack copyWithAmount(GenericStack stack, long amount) {
            return new GenericStack(stack.what(), amount);
        }

        @Override
        public GenericStack copyIngredient(GenericStack stack) {
            return stack;
        }

        @Override
        public String getErrorInfo(GenericStack stack) {
            return String.valueOf(stack);
        }
    };

    static final IIngredientRenderer<GenericStack> RENDERER = new IIngredientRenderer<>() {
        @Override
        public void render(GuiGraphics graphics, GenericStack stack) {
            AEKeyRendering.drawInGui(Minecraft.getInstance(), graphics, 0, 0, stack.what());
        }

        @Override
        public List<Component> getTooltip(GenericStack stack, TooltipFlag flag) {
            return AEKeyRendering.getTooltip(stack.what());
        }
    };

    /** Tells AE2 how our ingredient and an AE2 stack turn into each other, so its terminals and pattern terminal take it too. */
    static void registerConverter() {
        IngredientConverters.register(new IngredientConverter<GenericStack>() {
            @Override
            public IIngredientType<GenericStack> getIngredientType() {
                return TYPE;
            }

            @Override
            public GenericStack getStackFromIngredient(GenericStack stack) {
                return stack;
            }

            // items and fluids are AE2's own, lightning is its mod's, chemicals have a converter of theirs
            @Override
            public @Nullable GenericStack getIngredientFromStack(GenericStack stack) {
                return isOurs(stack) && IngredientConverters.getConverters().stream()
                        .noneMatch(other -> other != this && other.getIngredientFromStack(stack) != null) ? stack : null;
            }
        });
    }

    private static boolean isOurs(GenericStack stack) {
        return !(stack.what() instanceof AEItemKey) && !(stack.what() instanceof AEFluidKey)
                && ForeignKeyTypes.of(stack.what()) == null;
    }

    private KeyIngredient() {
    }
}
