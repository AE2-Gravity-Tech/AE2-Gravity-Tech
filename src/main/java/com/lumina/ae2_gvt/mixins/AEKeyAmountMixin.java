package com.lumina.ae2_gvt.mixins;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import com.lumina.ae2_gvt.client.BigAmounts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client only: a key AE2 lists as the long maximum is written with its real amount when the server told us it. */
@Mixin(value = AEKey.class, remap = false)
public abstract class AEKeyAmountMixin {
    @Inject(method = "formatAmount", at = @At("HEAD"), cancellable = true)
    private void ae2_gvt$exactAmount(long amount, AmountFormat format, CallbackInfoReturnable<String> cir) {
        if (amount != Long.MAX_VALUE)
            return;
        String exact = BigAmounts.format((AEKey) (Object) this, format);
        if (exact != null)
            cir.setReturnValue(exact);
    }
}
