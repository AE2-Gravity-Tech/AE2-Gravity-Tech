package com.lumina.bridge.content;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;

import java.util.List;

/** What an item does in a player's hand. One for all items of the kind: what one of them remembers is its data. On the server. */
public interface Tool {
    /** The stack in the hand. */
    interface Held {
        /** What it remembers; empty at first. Never changed itself: {@link #remember} does that. */
        Data data();

        void remember(Data data);
    }

    /** Right click on a block, before the block's own; false leaves the click to the block. */
    boolean usedOn(Player player, Held held, World world, Pos pos, Face face);

    /** Right click on nothing. */
    default void usedInAir(Player player, Held held) {
    }

    /** The lines under its name. On the player's computer. */
    default List<Text> hint(Data data) {
        return List.of();
    }
}
