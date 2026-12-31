package com.lumina.bridge.content;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.IBigStorage;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * How an item that AE2's drives and ME chests take keeps things. One for all items of the kind. What a cell holds is saved on its item, unless it keeps it elsewhere.
 */
public interface Cell {
    enum State {
        EMPTY, SOME,
        /** room, but not for another kind of thing */
        NO_NEW,
        FULL
    }

    /** What the cell workbench and its cards say. */
    interface Rules {
        /** Only what is listed goes in; or, inverted, only the rest. True for everything without a list. */
        boolean lets(Key key);

        /** How many things are listed. */
        int listed();

        boolean isInverted();

        boolean isFuzzy();

        /** The room is shared out evenly. */
        boolean shares();

        /** What does not fit is destroyed. */
        boolean voids();
    }

    /** One item of the kind. */
    interface Held {
        /** What is saved on it; not to be changed. */
        Map<Key, Long> amounts();

        /** 0: none any more. */
        void set(Key key, long amount);

        Rules rules();

        /** Of its sort, as many as a byte holds. */
        int perByte(Key key);

        /** The sort AE2 counts it to: items, fluids. */
        Object sort(Key key);

        /** False for another cell with something in it. */
        boolean mayHold(Key key);

        /** What it remembers besides. Never changed itself: {@link #remember} does that. */
        Data data();

        void remember(Data data);

        /** What it keeps elsewhere has changed. */
        void changed();
    }

    /** Bytes and types that are used, and those there are; for its description. */
    record Space(long used, long bytes, int types, int mostTypes) {
    }

    /** A cell in a drive. */
    interface Open extends Contents {
        State state();

        /** Null for one that has no end. */
        default @Nullable Space space() {
            return null;
        }

        /** Not null: it counts beyond a long. */
        default @Nullable IBigStorage exact() {
            return null;
        }
    }

    /** AE it takes each tick in a drive. */
    double drain();

    /** Null when it cannot be read now, as on a player's computer. */
    @Nullable Open open(Held held);

    /** It goes into the cell workbench, and has a {@link Open#space}. */
    default boolean isListed() {
        return false;
    }

    /** It takes AE2's cards there: the lang key they are described by which cells they are for. Null: it takes none. */
    default @Nullable String cards() {
        return null;
    }

    /** What it comes apart into, by their full names, when an empty one is used on nothing with Shift; none: it does not. */
    default List<String> parts() {
        return List.of();
    }

    /** In a drive it empties into the rest of the network and is gone then. */
    default boolean poursOut() {
        return false;
    }

    /** Which of AE2's item cells it looks like in a drive: "1k" to "256k". */
    default String look() {
        return "256k";
    }

    /** What its description shows although it holds nothing. */
    default List<Key> gives() {
        return List.of();
    }

    /** Lines under its name, before those about its room. On the player's computer. */
    default List<Text> hint() {
        return List.of();
    }
}
