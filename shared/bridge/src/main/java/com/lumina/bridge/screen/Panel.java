package com.lumina.bridge.screen;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;

/** An open screen on the server. */
public interface Panel {
    /**
     * What lies in a block of slots now: may be another part of a longer list each time, and be shorter than the block. A stack that is
     * exchanged for another is taken out first and the other put in at the same place.
     */
    ItemSlots slots(String name);

    /** What the view is told; sent when it is not the same as last time. Asked every tick. */
    void show(Data out);

    /** The view asks for something. Everything in here comes from a player's computer: check it. */
    default void act(Player player, String what, int value) {
    }

    /** Shift-click in the player's slots: how many of it went in. */
    default int quickMove(Key key, int count) {
        return 0;
    }
}
