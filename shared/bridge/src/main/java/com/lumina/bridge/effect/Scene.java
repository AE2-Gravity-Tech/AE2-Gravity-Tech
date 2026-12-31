package com.lumina.bridge.effect;

import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;

import java.util.Collection;
import java.util.function.Function;

/** What is drawn into the finished picture of a world in each frame, on a player's computer, and may bend it. */
public interface Scene {
    void draw(View view, Canvas to);

    /** {@link com.lumina.bridge.content.Structures#tell} on the server said so. */
    default void told(Pos at, Data what, double time) {
    }

    /**
     * @param world its name
     * @param time  in ticks, with a part of one
     * @param x     the eye; y and z too
     * @param right one block to the right on the screen, by the world's axes; {@code up} as that
     * @param picture where a block's picture is on the sheet of them all: u, v of one corner, and of the other; null when it has none
     * @param seen  the places of all our machines of that kind which the player's computer knows of, by their full name
     */
    record View(String world, double time, double x, double y, double z, float[] right, float[] up, Function<com.lumina.bridge.content.Structures.Block, float[]> picture, Function<String, Collection<Pos>> seen) {
    }
}
