package com.lumina.ae2_gvt.mixins;

import java.util.List;

import appeng.api.stacks.GenericStack;
import appeng.integration.modules.itemlists.EncodingHelper;
import com.lumina.ae2_gvt.client.ViewerKeys;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every recipe viewer's [+] fills a processing pattern through here (AE2's own terminal and ours): {@link ViewerKeys}. */
@Mixin(value = EncodingHelper.class, remap = false)
public abstract class EncodingHelperMixin {
    @ModifyVariable(method = "encodeProcessingRecipe", at = @At("HEAD"), argsOnly = true, index = 1)
    private static List<List<GenericStack>> ae2_gvt$inputs(List<List<GenericStack>> inputs) {
        return inputs.stream().map(ViewerKeys::real).toList();
    }

    @ModifyVariable(method = "encodeProcessingRecipe", at = @At("HEAD"), argsOnly = true, index = 2)
    private static List<GenericStack> ae2_gvt$outputs(List<GenericStack> outputs) {
        return ViewerKeys.real(outputs);
    }
}
