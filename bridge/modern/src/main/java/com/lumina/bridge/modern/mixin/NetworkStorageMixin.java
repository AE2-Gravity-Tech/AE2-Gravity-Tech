package com.lumina.bridge.modern.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.storage.NetworkStorage;
import com.lumina.bridge.modern.Moves;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every machine's way into and out of a network. */
@Mixin(value = NetworkStorage.class, remap = false)
public abstract class NetworkStorageMixin {
    @Inject(method = "insert", at = @At("RETURN"))
    private void lumina$in(AEKey what, long amount, Actionable mode, IActionSource source, CallbackInfoReturnable<Long> moved) {
        if (mode == Actionable.MODULATE && moved.getReturnValueJ() > 0)
            Moves.moved(what, moved.getReturnValueJ(), source, true);
    }

    @Inject(method = "extract", at = @At("RETURN"))
    private void lumina$out(AEKey what, long amount, Actionable mode, IActionSource source, CallbackInfoReturnable<Long> moved) {
        if (mode == Actionable.MODULATE && moved.getReturnValueJ() > 0)
            Moves.moved(what, moved.getReturnValueJ(), source, false);
    }
}
