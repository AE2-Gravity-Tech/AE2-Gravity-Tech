package com.lumina.bridge.content;

import com.lumina.bridge.Pos;
import com.lumina.bridge.effect.Mark;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/** What a block in a player's hand does beyond the game's own. One for all blocks. */
public interface HeldBlock {
    /** How far ahead of the eyes one goes that is put down with no block aimed at; within reach, so a block in between is aimed at instead. */
    double AHEAD = 4;

    /** It can be put down in mid-air. By its id; on both sides. */
    boolean goesInAir(String id);

    /** What is pointed out while it is in the hand; asked every tick, on the player's computer. */
    List<Mark> marks(Sight sight);

    /** What a player's computer knows. */
    interface Sight {
        /** The block in the hand. */
        String held();

        /** Where a click would put it now. */
        Pos goesTo();

        /** The block looked at; null for none. */
        @Nullable Pos aimed();

        /** Where the player stands. */
        Pos player();

        /** Null where nothing is known. */
        Structures.@Nullable Block at(Pos pos);

        /** Nothing is there, or only what a block put there takes the place of. */
        boolean isFree(Pos pos);

        /** Where all our machines are that it knows of. */
        Collection<Pos> machines();
    }

    final class Line {
        /** Null while the mod has none. */
        public static @Nullable HeldBlock all;

        private Line() {
        }

        public static boolean goesInAir(@Nullable String id) {
            return all != null && id != null && all.goesInAir(id);
        }

        public static void tick(@Nullable Sight sight) {
            Mark.now(all == null || sight == null ? List.of() : all.marks(sight));
        }
    }
}
