package com.lumina.bridge.network;

import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/** Where the engine says how it is made for a network; the bridge asks here for each network there is. */
public final class NetworkServices {
    private static volatile @Nullable Function<Network, NetworkService> factory;

    private NetworkServices() {
    }

    /** Once, while the game starts. */
    public static void set(Function<Network, NetworkService> factory) {
        NetworkServices.factory = factory;
    }

    public static NetworkService create(Network network) {
        Function<Network, NetworkService> f = factory;
        if (f == null)
            throw new IllegalStateException("a network before the engine has started");
        return f.apply(network);
    }
}
