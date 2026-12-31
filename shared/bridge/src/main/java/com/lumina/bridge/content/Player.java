package com.lumina.bridge.content;

import com.lumina.bridge.effect.Mark;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Who uses a block. */
public interface Player {
    UUID id();

    /** A line in the chat. */
    void tell(Text text);

    /** Over the hotbar, for a moment. */
    void hint(Text text);

    boolean isSneaking();

    /** What the player holds; null for nothing. */
    default @Nullable Key inHand() {
        return null;
    }

    /** What hangs on the mouse in an open screen; null for nothing. */
    @Nullable Key holding();

    /** How many of it. */
    int holdingCount();

    /** Puts so many on the mouse, which holds nothing. */
    void hold(Key key, int count);

    /** Takes so many off the mouse. */
    void letGo(int count);

    /** Into the player's slots; how many went in. */
    int store(Key key, int count);

    /** Out of the player's slots; how many there were. */
    int fetch(Key key, int count);

    /** What is in the thing on the mouse: a bucket's fluid; null for nothing. */
    NetworkPattern.@Nullable Stack holdingInside();

    /** Points them out in the world for a while, in the place of those before with the same name; none takes them away. */
    void mark(String name, List<Mark> marks, int ticks);

    /** Opens a screen of ours on a machine. */
    void open(ScreenSpec screen, Site machine);

    /** The same for one that fills the window; a screen that is open is closed first. */
    void open(PageSpec page, Site machine);

    /** The same for one that belongs to no machine. */
    default void open(PageSpec page, com.lumina.bridge.screen.Desk desk) {
    }
}
