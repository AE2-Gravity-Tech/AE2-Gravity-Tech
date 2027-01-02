package com.lumina.bridge.content;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What an open terminal of ours does besides what AE2's does. On the server. */
public interface Terminal {
    /** What the view is told; sent when it is not the same as last time. Asked every tick. */
    void show(Data out);

    /** The view asks for something. Everything in here comes from a player's computer: check it. */
    void act(Player player, String what, int value);

    /**
     * The player wants the pattern written.
     *
     * @param in place by place, null for an empty one
     */
    Writing write(Player player, List<NetworkPattern.@Nullable Stack> in, List<NetworkPattern.Stack> out);

    /** It is written and lies in its slot; true when it went elsewhere, and the slot is empty now. */
    boolean written(Player player, Key pattern);

    /**
     * AE2 wrote nothing, and says nothing either: tell the player why.
     *
     * @param empty there is nothing to write; else a blank pattern is missing
     */
    void unwritten(Player player, boolean empty);

    /** The player put a written pattern into the slot. */
    void put(Key pattern);

    /**
     * @param refused it is not written; the player has been told why
     * @param instead this one is written, not what AE2 would make of it
     */
    record Writing(boolean refused, @Nullable Key instead) {
        public static final Writing REFUSED = new Writing(true, null), PLAIN = new Writing(false, null);
    }
}
