package com.lumina.bridge.modern.mixin;

import appeng.api.networking.IGrid;
import com.lumina.bridge.modern.Ae2Engine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Neo ECO opens its own crafting status screen instead of AE2's on a network with its computation system, which shows our jobs as an empty table. With a hub
 * AE2's screen stays, which shows both.
 */
@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.gui.computation.ECOCraftingStatusUI", remap = false)
public abstract class EcoStatusScreenMixin {
    @Inject(method = "hasFunctionalHost", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void twinstarCompat$keepAe2Screen(IGrid grid, CallbackInfoReturnable<Boolean> cir) {
        Ae2Engine ours = grid.getService(Ae2Engine.class);
        if (ours != null && ours.engine().hasHub())
            cir.setReturnValue(false);
    }
}
