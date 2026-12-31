package com.lumina.bridge.content;

import java.util.Random;

/**
 * Something the game leaves in the landscape here and there. How often and where: data/…/worldgen/structure and structure_set, by the same name; games
 * before those have it in the overworld only.
 */
public record NaturalSpec(String id, Maker maker) {
    /** How far from its middle it may reach to each side where the game makes the land a chunk at a time and no more is there yet. */
    public static final int REACH = 15;

    public interface Maker {
        /**
         * One of them. The same numbers give the same one.
         *
         * @param surface the highest solid block there, below water too
         * @param lowest  the lowest height of the world
         */
        Found at(int x, int z, int surface, int lowest, Random random);
    }

    public interface Found {
        Box box();

        /** What of it is in this piece. */
        void make(Ground ground);
    }

    /** All it may touch, these too. */
    public record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    }
}
