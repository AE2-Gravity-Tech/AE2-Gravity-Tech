package com.lumina.bridge.modern.compat;

/** What is specific to other mods: each is registered when its mod is there. Nothing here needs those mods to compile, they are called by name. */
public final class ModCompat {
    private ModCompat() {
    }

    private static boolean isThere(String mod) {
        //? if >=1.21 {
        return net.neoforged.fml.ModList.get().isLoaded(mod);
        //?} else {
        /*return net.minecraftforge.fml.ModList.get().isLoaded(mod);
        *///?}
    }

    public static void register() {
        //? if <26.1 {
        // ExtendedAE has another name in 1.20.1
        if (isThere("extendedae") || isThere("expatternprovider"))
            ExtendedAeInfinityAdapter.register();
        if (isThere("useless_mod"))
            UselessFurnaceBatchAdapter.register();
        if (isThere("molecularmanipulator"))
            OmniBatchAdapter.register();
        if (isThere("ae2lt")) {
            LightningMatrixBatchAdapter.register();
            LightningFactoryAdapter.register();
        }
        //?}
        //? if >=1.21 && <26.1 {
        if (isThere("neoecoae")) {
            AeStorage.register(new EcoStorageAdapter());
            EcoBatchAdapter.register();
        }
        //?}
        //? if <1.21 {
        /*if (isThere("gtlcore")) {
            GtlStorageAdapter.register();
            GtlPushBatcher.register();
        }
        if (isThere("neoecoae")) {
            AeStorage.register(new EcoStorageAdapterOld());
            EcoBatchAdapterOld.register();
        }
        *///?}
    }
}
