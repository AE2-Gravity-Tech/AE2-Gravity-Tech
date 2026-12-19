package com.lumina.ae2_gvt.mixins;

import java.util.Arrays;
import java.util.List;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;
import com.lumina.ae2_gvt.recipes.PatternCosts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A processing pattern for a factory recipe with lightning carries the amount the recipe needs ({@link PatternCosts}). */
@Mixin(value = PatternDetailsHelper.class, remap = false)
public abstract class PatternDetailsHelperMixin {
    @ModifyVariable(method = "encodeProcessingPattern", at = @At("HEAD"), argsOnly = true, index = 0)
    private static GenericStack[] ae2_gvt$costs(GenericStack[] inputs, GenericStack[] original, GenericStack[] outputs) {
        if (inputs == null || outputs == null)
            return inputs;
        List<GenericStack> given = Arrays.asList(inputs);
        List<GenericStack> fixed = PatternCosts.fixed(given, Arrays.asList(outputs));
        return fixed == given ? inputs : fixed.toArray(GenericStack[]::new);
    }
}
