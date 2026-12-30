package com.lumina.bridge.look;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JoinedTest {
    private static final Joined LOOK = new Joined("x", 1);

    /** The tile of each quarter, upper left, upper right, lower left, lower right; one number for a whole face. */
    private static int[] tiles(Face face, Pos... blocks) {
        Set<Pos> there = Set.of(blocks);
        List<Piece> pieces = LOOK.pieces(face, 0, 0, 0, (x, y, z) -> there.contains(Pos.of(x, y, z)), Eighths.ALL, false);
        return pieces.stream().mapToInt(p -> (int) Math.floor((p.uv()[1] + p.uv()[3]) / 2 * Joined.TILES)).toArray();
    }

    @Test
    void aloneAllEdgesAreOpen() {
        assertArrayEquals(new int[]{9, 3, 12, 6}, tiles(Face.NORTH, Pos.of(0, 0, 0)));
    }

    @Test
    void joinsWhatIsBesideIt() {
        // seen from the north, east is on the left
        assertArrayEquals(new int[]{1, 3, 4, 6}, tiles(Face.NORTH, Pos.of(0, 0, 0), Pos.of(1, 0, 0)));
        assertArrayEquals(new int[]{9, 1, 12, 4}, tiles(Face.SOUTH, Pos.of(0, 0, 0), Pos.of(1, 0, 0)));
    }

    @Test
    void aMissingCornerIsAnInnerOne() {
        assertArrayEquals(new int[]{9, 1, 8, 16}, tiles(Face.SOUTH, Pos.of(0, 0, 0), Pos.of(1, 0, 0), Pos.of(0, -1, 0)));
    }

    @Test
    void insideASurfaceOnePieceIsEnough() {
        Pos[] all = new Pos[9];
        for (int i = 0; i < 9; i++)
            all[i] = Pos.of(i % 3 - 1, 0, i / 3 - 1);
        assertArrayEquals(new int[]{0}, tiles(Face.UP, all));
    }

    @Test
    void aBlockOnTopEndsTheSurface() {
        assertArrayEquals(new int[]{9, 3, 12, 6}, tiles(Face.SOUTH, Pos.of(0, 0, 0), Pos.of(1, 0, 0), Pos.of(1, 0, 1)));
    }

    /** Its corners go round so that it is seen from outside, whichever face it is. */
    @Test
    void everyPieceLooksOutward() {
        for (Face face : Face.values())
            for (Piece piece : LOOK.pieces(face, 0, 0, 0, (x, y, z) -> x == 0 && y == 0 && z == 0, Eighths.ALL, false)) {
                float[] p = piece.xyz();
                float ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2], bx = p[6] - p[3], by = p[7] - p[4], bz = p[8] - p[5];
                float out = (ay * bz - az * by) * face.dx + (az * bx - ax * bz) * face.dy + (ax * by - ay * bx) * face.dz;
                assertTrue(out > 0, face + " " + out);
                for (int i = 0; i < 4; i++)
                    assertEquals(face.dx + face.dy + face.dz > 0 ? 1f : 0f, p[i * 3 + (face.dx != 0 ? 0 : face.dy != 0 ? 1 : 2)], 1e-6);
            }
    }

    /** A lower slab has all of its floor, half of each wall, and its top half a block in. */
    @Test
    void aSlabHasOnlyWhatItFills() {
        Joined.Same none = (x, y, z) -> false;
        org.junit.jupiter.api.Assertions.assertEquals(4, LOOK.pieces(Face.DOWN, 0, 0, 0, none, Eighths.LOWER, false).size());
        org.junit.jupiter.api.Assertions.assertEquals(0, LOOK.pieces(Face.UP, 0, 0, 0, none, Eighths.LOWER, false).size());
        org.junit.jupiter.api.Assertions.assertEquals(2, LOOK.pieces(Face.NORTH, 0, 0, 0, none, Eighths.LOWER, false).size());
        List<Piece> top = LOOK.pieces(Face.UP, 0, 0, 0, none, Eighths.LOWER, true);
        org.junit.jupiter.api.Assertions.assertEquals(4, top.size());
        for (Piece piece : top)
            org.junit.jupiter.api.Assertions.assertEquals(.5f, piece.xyz()[1]);
    }

    @Test
    void stairsTurn() {
        org.junit.jupiter.api.Assertions.assertEquals(6, Integer.bitCount(Eighths.stairs(Face.NORTH, false, "straight")));
        org.junit.jupiter.api.Assertions.assertEquals(5, Integer.bitCount(Eighths.stairs(Face.EAST, true, "outer_left")));
        org.junit.jupiter.api.Assertions.assertEquals(7, Integer.bitCount(Eighths.stairs(Face.WEST, false, "inner_right")));
    }
}
