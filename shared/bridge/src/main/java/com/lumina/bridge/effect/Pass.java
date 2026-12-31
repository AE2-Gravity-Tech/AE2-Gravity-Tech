package com.lumina.bridge.effect;

import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * One way to draw into a finished picture: shaders/core/(shader).fsh of our files, whose line in effects.txt says "bent" or "sky" for those two.
 *
 * @param picture what a {@link Way#SKY} reads, drawn once before the first use; null for the others
 */
public record Pass(String shader, Way way, @Nullable Picture picture) {
    public enum Way {
        /** Hides what is behind, as a block does. */
        SOLID,
        /** The same with the pictures of blocks: its shader has "sky" in effects.txt, too, and its u and v are places in the sheet they are all on. */
        BLOCKS,
        /** Laid over what is behind by its alpha; hides nothing itself. */
        OVER,
        /** Reads the picture as it is up to now, and how far everything in it is; hides all, or nothing where the shader discards. What is in front is its own care. */
        BENT,
        /** Behind everything; reads its picture. The same corners in every frame. */
        SKY
    }

    public Pass(String shader, Way way) {
        this(shader, way, null);
    }

    /** @param corners places from -1 to 1, x to the right and y up; no z */
    public record Picture(String shader, int width, int height, Consumer<Brush> corners) {
    }
}
