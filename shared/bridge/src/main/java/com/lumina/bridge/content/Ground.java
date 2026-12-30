package com.lumina.bridge.content;

/** A piece of a world while it is made: from {@link #minX} to {@link #maxX} and so on, those two too, and as high as the world. Any thread. */
public interface Ground {
    int minX();

    int maxX();

    int minZ();

    int maxZ();

    /** @param block as in {@link Structures.Block#id} */
    void put(int x, int y, int z, String block);

    /** Leaves nothing there, but for bedrock. */
    void dig(int x, int y, int z);
}
