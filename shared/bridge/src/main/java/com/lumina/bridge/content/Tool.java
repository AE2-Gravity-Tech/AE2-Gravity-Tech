package com.lumina.bridge.content;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What an item does in a player's hand. One for all items of the kind: what one of them remembers is its data. On the server. */
public interface Tool {
    /** The stack in the hand. */
    interface Held {
        /** What it remembers; empty at first. Never changed itself: {@link #remember} does that. */
        Data data();

        void remember(Data data);

        /** The network it was laid into, as AE2's wireless terminals are; null when it is linked to none, or that cannot be reached. */
        default com.lumina.bridge.network.@Nullable NetworkService service() {
            return null;
        }

        /** It is linked, whether that network can be reached or not. */
        default boolean isLinked() {
            return false;
        }

        /** One of the stack is used up; a creative player keeps it. */
        void useUp();
    }

    /**
     * Where a click went.
     *
     * @param cable it is one of AE2's cables, with what sits on it
     * @param part  the side of the cable whose part was hit; null for the cable itself, and for any other block
     * @param ctrl  the player held that key
     */
    record Click(Pos pos, Face face, boolean cable, @Nullable Face part, boolean ctrl) {
    }

    /** Right click on a block, before the block's own; false leaves the click to the block. */
    boolean usedOn(Player player, Held held, World world, Click click);

    /** It is in the hand; asked twice a second. */
    default void held(Player player, Held held, World world) {
    }

    /** The same for one that has to know where. */
    default void held(Player player, Held held, World world, Pos at) {
        held(player, held, world);
    }

    /** Right click on nothing. */
    default void usedInAir(Player player, Held held) {
    }

    /** It can be linked to a network, as AE2's wireless terminals are. */
    default boolean isLinked() {
        return false;
    }

    /** Its picture points somewhere: see {@link #pointsAt}. */
    default boolean isNeedle() {
        return false;
    }

    /** Where to, in that world; null for nowhere. On the player's computer. */
    default @Nullable Pos pointsAt(Data data, String world) {
        return null;
    }

    /** The lines under its name. On the player's computer. */
    default List<Text> hint(Data data) {
        return List.of();
    }
}
