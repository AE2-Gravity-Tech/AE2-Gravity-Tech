package com.lumina.bridge.effect;

import java.util.function.Consumer;

/** Where a {@link Scene} draws. At once, in the order it is called. */
public interface Canvas {
    /**
     * @param x       the middle of all that is drawn, in blocks from the eye by the world's axes; y and z too
     * @param half    how far it reaches from there; only that part of the picture can be bent
     * @param corners places as x, y, z; the shaders get world and eye axes both
     */
    void draw(Pass pass, float x, float y, float z, float half, Consumer<Brush> corners);
}
