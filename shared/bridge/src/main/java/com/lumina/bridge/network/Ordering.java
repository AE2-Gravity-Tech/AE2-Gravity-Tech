package com.lumina.bridge.network;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

/** A player picks something to be made at a terminal of AE2's: on a network with a hub a page of ours comes in the place of AE2's screen for the amount. */
public final class Ordering {
    /** The terminal it was picked at. */
    public interface Origin {
        /** Null once it is not connected any more. */
        @Nullable NetworkService network();

        /** Opens the terminal again. */
        void back(Player player);

        /** Opens AE2's screen for the amount after all. */
        void original(Player player);
    }

    /** Opens the page. */
    public interface Opener {
        void open(Player player, Key what, long amount, Origin from);
    }

    private static @Nullable Opener opener;

    private Ordering() {
    }

    /** Called once by the mod, while the game starts. */
    public static void set(Opener opener) {
        Ordering.opener = opener;
    }

    /** False: AE2's screen it is. */
    public static boolean open(Player player, Key what, long amount, Origin from) {
        NetworkService network = from.network();
        if (opener == null || network == null || !network.hasHub())
            return false;
        opener.open(player, what, amount, from);
        return true;
    }
}
