package com.lumina.ae2_gvt.compat;

import com.lumina.twinstar.api.StorageAdapters;
import net.neoforged.fml.ModList;

/**
 * What is specific to other mods: each is registered through twinstar-api when its mod is there, none of it is in
 * the engine. Nothing here compiles against those mods (they are called by name).
 */
public final class ModCompat {
    private ModCompat() {
    }

    public static void register() {
        if (ModList.get().isLoaded("extendedae"))
            ExtendedAeInfinityAdapter.register();
        if (ModList.get().isLoaded("gtceu"))
            GregTechHostLocator.register();
        if (ModList.get().isLoaded("neoecoae")) {
            StorageAdapters.register(new EcoStorageAdapter());
            EcoBatchAdapter.register();
        }
        if (ModList.get().isLoaded("useless_mod"))
            UselessFurnaceBatchAdapter.register();
        if (ModList.get().isLoaded("molecularmanipulator"))
            OmniBatchAdapter.register();
        if (ModList.get().isLoaded("ae2lt")) {
            LightningMatrixBatchAdapter.register();
            LightningFactoryAdapter.register();
        }
    }
}
