package com.lumina.bridge.modern.mixin;

import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whose it is. */
@Mixin(value = PatternProviderLogic.class, remap = false)
public interface ProviderAccessor {
    @Accessor("host")
    PatternProviderLogicHost lumina$host();
}
