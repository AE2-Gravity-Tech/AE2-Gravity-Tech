package com.lumina.twinstar.network;

import com.lumina.bridge.Platform;
import com.lumina.bridge.network.NetworkServices;

/** The twin-star engine as a part of the game. */
public final class Twinstar {
    private static Platform platform;

    private Twinstar() {
    }

    /** Called once by the mod that ships it, while the game starts. */
    public static void start(Platform platform) {
        Twinstar.platform = platform;
        NetworkServices.set(NetworkEngine::new);
    }

    public static Platform platform() {
        return platform;
    }
}
