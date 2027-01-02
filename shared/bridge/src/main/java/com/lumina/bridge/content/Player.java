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

    /** The name of the world they are in. */
    default String world() {
        return "";
    }

    /** Where they stand. */
    default com.lumina.bridge.Pos at() {
        return com.lumina.bridge.Pos.of(0, 0, 0);
    }

    /** To what {@link com.lumina.bridge.screen.Beside} and {@link com.lumina.bridge.recipe.Gather} have on their computer. */
    default void beside(com.lumina.bridge.data.Data data) {
    }

    /** A line in the chat. */
    void tell(Text text);

    /** Over the hotbar, for a moment. */
    void hint(Text text);

    boolean isSneaking();

    /** They need nothing for what they build. */
    default boolean isCreative() {
        return false;
    }

    /** Still in that world. */
    default boolean isHere(com.lumina.bridge.port.World world) {
        return false;
    }

    /** Which of the four ways they look. */
    default com.lumina.bridge.Face looks() {
        return com.lumina.bridge.Face.NORTH;
    }

    /** Puts a block there as if they did; false when somebody forbids it, and then nothing has changed. */
    default boolean build(com.lumina.bridge.Pos pos, Structures.Block block) {
        return false;
    }

    /** They may take away what is there. */
    default boolean mayTake(com.lumina.bridge.Pos pos) {
        return false;
    }

    /** For their {@link com.lumina.bridge.effect.Scene}s alone, as {@link Structures#tell}. */
    default void show(com.lumina.bridge.Pos at, com.lumina.bridge.data.Data what) {
    }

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
