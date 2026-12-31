package com.lumina.bridge.content;

import com.lumina.bridge.port.World;

/**
 * A block that is AE2's ME controller in all but its look, which goes by those of its own kind beside it. Its blockstates file has the states of AE2's.
 *
 * @param used a click on it
 */
public record ControllerSpec(String id, String tab, Used used) {
    public interface Used {
        void by(Player player, World world, com.lumina.bridge.Pos pos);
    }

    public interface Beside {
        /** Another of the kind stands there. */
        boolean is(int x, int y, int z);
    }

    /** By AE2's rule, and in its words: a row through it makes it a column, two or more the inside of a block. */
    public static String look(int x, int y, int z, Beside beside) {
        boolean alongX = beside.is(x - 1, y, z) && beside.is(x + 1, y, z), alongY = beside.is(x, y - 1, z) && beside.is(x, y + 1, z), alongZ = beside.is(x, y, z - 1) && beside.is(x, y, z + 1);
        int rows = (alongX ? 1 : 0) + (alongY ? 1 : 0) + (alongZ ? 1 : 0);
        return rows == 0 ? "block" : rows > 1 ? (Math.abs(x) + Math.abs(y) + Math.abs(z)) % 2 == 0 ? "inside_a" : "inside_b" : alongX ? "column_x" : alongY ? "column_y" : "column_z";
    }
}
