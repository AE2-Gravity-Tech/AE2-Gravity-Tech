package com.lumina.ae2_gvt.mixins;

import java.util.List;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.AEProcessingPattern;
import com.lumina.ae2_gvt.recipes.PatternCosts;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A processing pattern for a factory recipe with lightning or data streams carries the amount the recipe needs ({@link PatternCosts}). */
@Mixin(value = PatternDetailsHelper.class, remap = false)
public abstract class PatternDetailsHelperMixin {
    @Inject(method = "encodeProcessingPattern", at = @At("HEAD"), cancellable = true)
    private static void ae2_gvt$costs(List<GenericStack> inputs, List<GenericStack> outputs, CallbackInfoReturnable<ItemStack> cir) {
        List<GenericStack> fixed = PatternCosts.fixed(inputs, outputs);
        if (fixed != inputs) {
            ItemStack stack = AEItems.PROCESSING_PATTERN.stack();
            AEProcessingPattern.encode(stack, fixed, outputs);
            cir.setReturnValue(stack);
        }
    }
}
