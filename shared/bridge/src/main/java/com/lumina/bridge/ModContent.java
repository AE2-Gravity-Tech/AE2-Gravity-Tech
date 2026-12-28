package com.lumina.bridge;

import com.lumina.bridge.content.Registrar;

import java.util.ServiceLoader;

/**
 * A mod built on the bridge. It is found, not named, by the version that starts it: list the class in
 * {@code META-INF/services/com.lumina.bridge.ModContent}.
 */
public interface ModContent {
    /** Called once, first: only names what there is; nothing of the game may be asked yet. */
    default void register(Registrar registrar) {
    }

    /** Called once, while the game starts, after {@link #register}. */
    void start(Platform platform);

    /** For the versions' entry points. */
    static void registerAll(Registrar registrar) {
        for (ModContent content : all())
            content.register(registrar);
    }

    private static ServiceLoader<ModContent> all() {
        return ServiceLoader.load(ModContent.class, ModContent.class.getClassLoader());
    }

    /** For the versions' entry points: starts all there are and says how many. */
    static int startAll(Platform platform) {
        int started = 0;
        for (ModContent content : all()) {
            content.start(platform);
            started++;
        }
        return started;
    }
}
