package com.lumina.bridge.port;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** A player nobody sees, in one world: what a version needs so that {@link PlayerActions} can work blocks as a player would. */
public interface PlayerHands {
    /**
     * What a click left: in the hand ({@code hand} null: nothing), and everywhere else on the player. The player has nothing afterwards.
     *
     * @param said what the block answered, for the debug log
     */
    record Clicked(@Nullable Key hand, int count, Map<Key, Long> pockets, String said) {
    }

    /**
     * Clicks the middle of the block's {@code face} with {@code count} of {@code held} (null: an empty hand); a GUI that opens is closed again.
     *
     * @param item whether, as for a player, the item in the hand gets its turn when the block does nothing
     */
    Clicked click(Pos pos, Face face, @Nullable Key held, int count, boolean left, boolean sneak, boolean item);

    /** Opens the block's GUI, by a click on {@code face} first and then by whatever else opens it. */
    Opened open(Pos pos, Face face);

    /** @param gui null when nothing opened */
    record Opened(@Nullable Gui gui, String said) {
    }

    /** An open GUI: its slots without those of the player's own inventory. */
    interface Gui {
        int size();

        @Nullable Key key(int slot);

        int count(int slot);

        boolean mayPlace(int slot, Key key, int count);

        boolean mayTake(int slot);

        /** Returns how many went in. */
        int put(int slot, Key key, int count);

        int take(int slot, int count);

        /** Closes it; returns what the player has then, and takes that away. */
        Map<Key, Long> close();
    }
}
