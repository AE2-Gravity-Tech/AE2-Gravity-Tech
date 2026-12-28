package com.lumina.bridge.legacy.core;

//? if >=1.8 {
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

/** Only so that {@link OpenCpu} sees AE2's classes as they load. */
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.TransformerExclusions("com.lumina.bridge.legacy.core")
public final class BridgeCore implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        return new String[]{"com.lumina.bridge.legacy.core.OpenCpu"};
    }

    @Override
    public @Nullable String getModContainerClass() {
        return null;
    }

    @Override
    public @Nullable String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public @Nullable String getAccessTransformerClass() {
        return null;
    }
}
//?}
