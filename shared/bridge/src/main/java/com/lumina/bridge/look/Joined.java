package com.lumina.bridge.look;

import com.lumina.bridge.Face;

import java.util.ArrayList;
import java.util.List;

/**
 * A look joined to all of the same around it, 8 ways. Each quarter of a face looks at its two sides and the corner between them, and is taken from one
 * of 17 tiles, one below the other in the picture: 0 to 15 by which edges are open (up 1, right 2, down 4, left 8), 16 where only the corner is.
 *
 * @param picture  in textures/block
 * @param variants columns of the picture; a block has one by its place
 * @param always   in every place, not only in a formed structure
 * @param others   full names of the blocks it is joined to besides its own kind
 */
public record Joined(String picture, int variants, boolean always, List<String> others) {
    public Joined(String picture, int variants) {
        this(picture, variants, false, List.of());
    }

    public static final int TILES = 17;
    private static final int UP = 1, RIGHT = 2, DOWN = 4, LEFT = 8, CORNER = 16;
    /** How far a picture on top of a look stands off it. */
    private static final float OFF = 0.03f / 16;

    /** A block with this look is there, whether its face shows or not. */
    public interface Same {
        boolean at(int x, int y, int z);
    }

    /**
     * The face of the block at a place.
     *
     * @param eighths which parts of its place it fills: {@link Eighths}
     * @param inside  what looks that way from half a block in; only of one that does not fill its place
     */
    public List<Piece> pieces(Face face, int x, int y, int z, Same same, int eighths, boolean inside) {
        Face up = up(face), right = right(face);
        int[] tiles = new int[4];
        for (int q = 0; q < 4; q++) {
            Face side = q % 2 == 0 ? right.opposite() : right, over = q < 2 ? up : up.opposite();
            int sx = x + side.dx, sy = y + side.dy, sz = z + side.dz;
            boolean goesSide = goesOn(same, face, sx, sy, sz), goesOver = goesOn(same, face, x + over.dx, y + over.dy, z + over.dz);
            tiles[q] = !goesSide || !goesOver ? (goesSide ? 0 : q % 2 == 0 ? LEFT : RIGHT) | (goesOver ? 0 : q < 2 ? UP : DOWN)
                    : goesOn(same, face, sx + over.dx, sy + over.dy, sz + over.dz) ? 0 : CORNER;
        }
        int column = variant(x, y, z);
        if (eighths != Eighths.ALL)
            return some(face, tiles, column, eighths, inside);
        // most faces of a big surface are of one tile: one piece instead of four
        if (tiles[0] == tiles[1] && tiles[0] == tiles[2] && tiles[0] == tiles[3])
            return List.of(piece(face, tiles[0], column, 0, 0, 1, 1));
        List<Piece> out = new ArrayList<>(4);
        for (int q = 0; q < 4; q++)
            out.add(piece(face, tiles[q], column, q % 2 * .5f, q / 2 * .5f, .5f, 1));
        return out;
    }

    /** The quarters of a face that a block has which does not fill its place: on the outside, or those half a block in. */
    private List<Piece> some(Face face, int[] tiles, int column, int eighths, boolean inside) {
        List<Piece> out = new ArrayList<>(4);
        Face up = up(face), right = right(face);
        for (int q = 0; q < 4; q++) {
            float a = q % 2 * .5f - .25f, b = .25f - q / 2 * .5f;
            boolean[] filled = new boolean[2];
            for (int deep = 0; deep < 2; deep++) {
                float d = .25f - deep * .5f;
                filled[deep] = Eighths.has(eighths, .5f + face.dx * d + right.dx * a + up.dx * b, .5f + face.dy * d + right.dy * a + up.dy * b,
                        .5f + face.dz * d + right.dz * a + up.dz * b);
            }
            if (inside ? !filled[0] && filled[1] : filled[0])
                out.add(piece(face, tiles[q], column, q % 2 * .5f, q / 2 * .5f, .5f, inside ? 0 : 1));
        }
        return out;
    }

    /** A picture on a whole face, a little outside it. */
    public static Piece over(Face face) {
        Piece flat = new Joined("", 1).piece(face, 0, 0, 0, 0, 1, 1);
        float[] xyz = flat.xyz();
        for (int i = 0; i < 12; i++)
            xyz[i] += (xyz[i] - .5f) * 2 * OFF;
        return new Piece(face, xyz, new float[]{0, 0, 0, 1, 1, 1, 1, 0});
    }

    /** The surface goes on there: the same block, and nothing of it on top. */
    private static boolean goesOn(Same same, Face face, int x, int y, int z) {
        return same.at(x, y, z) && !same.at(x + face.dx, y + face.dy, z + face.dz);
    }

    /** Always the same at a place, and seldom that of the block beside it. */
    private int variant(int x, int y, int z) {
        long h = x * 3129871L ^ z * 116129781L ^ y;
        h = h * h * 42317861L + h * 11L;
        return (int) Math.floorMod(h >> 16, (long) variants);
    }

    private static Face up(Face face) {
        return face.dy != 0 ? Face.SOUTH : Face.UP;
    }

    private static Face right(Face face) {
        return switch (face) {
            case DOWN, SOUTH -> Face.EAST;
            case UP, NORTH -> Face.WEST;
            case WEST -> Face.SOUTH;
            case EAST -> Face.NORTH;
        };
    }

    private Piece piece(Face face, int tile, int column, float u, float v, float size, int out) {
        float[] xyz = new float[12], uv = new float[8];
        Face up = up(face), right = right(face);
        for (int i = 0; i < 4; i++) {
            float cu = i < 2 ? u : u + size, cv = i == 0 || i == 3 ? v : v + size;
            float a = cu - .5f, b = .5f - cv;
            xyz[i * 3] = .5f + face.dx * .5f * out + right.dx * a + up.dx * b;
            xyz[i * 3 + 1] = .5f + face.dy * .5f * out + right.dy * a + up.dy * b;
            xyz[i * 3 + 2] = .5f + face.dz * .5f * out + right.dz * a + up.dz * b;
            uv[i * 2] = (column + cu) / variants;
            uv[i * 2 + 1] = (tile + cv) / TILES;
        }
        return new Piece(face, xyz, uv);
    }
}
