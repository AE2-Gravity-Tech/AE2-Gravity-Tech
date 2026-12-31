package com.lumina.bridge.modern.mixin;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import com.lumina.bridge.modern.ExactAmounts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What is more than AE2 counts to is written as what it is, where the server has told that. */
@Mixin(value = AEKey.class, remap = false)
public abstract class AEKeyMixin {
    @Inject(method = "formatAmount", at = @At("HEAD"), cancellable = true)
    private void lumina$exact(long amount, AmountFormat format, CallbackInfoReturnable<String> written) {
        String exact = ExactAmounts.written((AEKey) (Object) this, amount, format);
        if (exact != null)
            written.setReturnValue(exact);
    }
}
