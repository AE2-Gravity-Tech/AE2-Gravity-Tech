package com.lumina.bridge.look;

import com.lumina.bridge.Face;

/** Which eighths of its place a block fills, a bit for each: slabs and stairs do not fill them all. */
public final class Eighths {
    public static final int ALL = 0xFF, LOWER = 0x33, UPPER = 0xCC;

    private Eighths() {
    }

    private static int at(double x, double y, double z) {
        return 1 << ((x > .5 ? 1 : 0) | (y > .5 ? 2 : 0) | (z > .5 ? 4 : 0));
    }

    static boolean has(int eighths, double x, double y, double z) {
        return (eighths & at(x, y, z)) != 0;
    }

    /**
     * @param front where they lead up to
     * @param upper upside down
     * @param shape the game's name for how they turn: straight, inner_left, inner_right, outer_left, outer_right
     */
    public static int stairs(Face front, boolean upper, String shape) {
        Face left = switch (front) {
            case NORTH -> Face.WEST;
            case WEST -> Face.SOUTH;
            case SOUTH -> Face.EAST;
            default -> Face.NORTH;
        };
        if (shape.endsWith("right"))
            left = left.opposite();
        int out = upper ? UPPER : LOWER;
        for (int i = 0; i < 4; i++) {
            double x = i % 2 * .5 - .25, z = i / 2 * .5 - .25;
            boolean ahead = x * front.dx + z * front.dz > 0, beside = x * left.dx + z * left.dz > 0;
            if (shape.startsWith("inner") ? ahead || beside : shape.startsWith("outer") ? ahead && beside : ahead)
                out |= at(.5 + x, upper ? .25 : .75, .5 + z);
        }
        return out;
    }
}
