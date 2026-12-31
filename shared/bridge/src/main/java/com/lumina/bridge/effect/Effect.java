package com.lumina.bridge.effect;

/** What is drawn round a machine's block while its structure is formed; on a player's computer. Written as if the block's front looked south. */
public interface Effect {
    /** The order they are drawn in. */
    enum Layer {
        /** Hides what is behind. */
        SOLID,
        /** Laid over what is behind by its alpha, hidden by what is in front, and hides nothing itself. */
        OVER,
        /** Added onto what is behind, hidden by what is in front, and hides nothing itself. */
        LIGHT
    }

    /**
     * @param seconds time in the world
     * @param working its machine is at work
     * @param shown   what the machine said last: {@link com.lumina.bridge.content.Site#shows}
     * @param x       the eye, in blocks from the block's middle; y and z too
     */
    record Frame(float seconds, boolean working, int shown, float x, float y, float z) {
    }

    /** Off by the player's choice. */
    default boolean isOn() {
        return true;
    }

    /** All of one layer. */
    void draw(Layer layer, Frame frame, Brush brush);
}
