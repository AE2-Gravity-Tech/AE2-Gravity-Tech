package com.lumina.ae2_gvt.mixins;

import appeng.api.stacks.AEKey;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lumina.ae2_gvt.storage.SaturatingCount;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Every storage of a network adds what it holds into one counter, and AE2 lets that wrap round: a disk past a long together
 * with an endless cell of the same key then reads as about -9.2E. The count stops at the long limit instead.
 */
@Mixin(targets = "appeng.api.stacks.VariantCounter", remap = false)
public abstract class VariantCounterMixin {
    @WrapOperation(method = "add", at = @At(value = "INVOKE",
            target = "Lappeng/api/stacks/AEKey2LongMap;addTo(Lappeng/api/stacks/AEKey;J)J"))
    private long ae2_gvt$saturate(@Coerce Object2LongMap<AEKey> records, AEKey key, long amount, Operation<Long> original) {
        return original.call(records, key, SaturatingCount.fitting(records.getLong(key), amount));
    }
}
