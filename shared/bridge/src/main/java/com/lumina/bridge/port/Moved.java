package com.lumina.bridge.port;

import com.lumina.bridge.Place;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

/** Who wants to know what other machines bring into a network and take out of it. Only where the version can see that. */
public final class Moved {
    public enum How {
        IN, BUS, INTERFACE, OTHER
    }

    public interface Listener {
        /** Often: many times a tick. */
        void moved(Place machine, Key what, long amount, How how);
    }

    /** Null for nobody. */
    public static volatile @Nullable Listener told;

    private Moved() {
    }
}
