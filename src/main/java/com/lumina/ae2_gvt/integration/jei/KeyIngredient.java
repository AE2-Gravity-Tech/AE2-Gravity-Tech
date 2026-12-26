package com.lumina.ae2_gvt.integration.jei;

import java.lang.reflect.Proxy;
import java.util.List;

import com.lumina.ae2_gvt.AE2GravityTech;

import appeng.api.client.AEKeyRendering;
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

    private static boolean converterRegistered;

    /**
     * Tells AE2 JEI Integration how our ingredient and an AE2 stack turn into each other, so AE2's own pattern terminal
     * takes it too. By reflection: that mod is optional.
     */
    static synchronized void registerConverter() {
        if (converterRegistered) {
            return;
        }
        converterRegistered = true;
        try {
            String api = "tamaized.ae2jeiintegration.api.integrations.jei.";
            Class<?> converter = Class.forName(api + "IngredientConverter");
            Object ours = Proxy.newProxyInstance(converter.getClassLoader(), new Class<?>[] {converter},
                    (self, method, args) -> switch (method.getName()) {
                        case "getIngredientType" -> TYPE;
                        case "getStackFromIngredient" -> args[0];
                        // items and fluids are AE2's own, lightning is its mod's, chemicals have a converter of theirs
                        case "getIngredientFromStack" -> args[0] instanceof GenericStack stack && isOurs(stack)
                                && !hasOther(api, self, stack) ? stack : null;
                        case "equals" -> self == args[0];
                        case "hashCode" -> System.identityHashCode(self);
                        default -> "ae2_gvt key converter";
                    });
            Class.forName(api + "IngredientConverters").getMethod("register", converter).invoke(null, ours);
        } catch (ClassNotFoundException e) {
            // AE2 JEI Integration is not installed
        } catch (ReflectiveOperationException | LinkageError e) {
            AE2GravityTech.LOGGER.warn("Could not register the key converter with AE2 JEI Integration", e);
        }
    }

    /** Another mod's converter knows the key: JEI has recipes for that form, not for ours. */
    private static boolean hasOther(String api, Object self, GenericStack stack) throws ReflectiveOperationException {
        var fromStack = Class.forName(api + "IngredientConverter").getMethod("getIngredientFromStack", GenericStack.class);
        for (Object converter : (List<?>) Class.forName(api + "IngredientConverters").getMethod("getConverters").invoke(null))
            if (converter != self && fromStack.invoke(converter, stack) != null)
                return true;
        return false;
    }

    private static boolean isOurs(GenericStack stack) {
        return !(stack.what() instanceof AEItemKey) && !(stack.what() instanceof AEFluidKey)
                && ForeignKeyTypes.of(stack.what()) == null;
    }

    private KeyIngredient() {
    }
}
