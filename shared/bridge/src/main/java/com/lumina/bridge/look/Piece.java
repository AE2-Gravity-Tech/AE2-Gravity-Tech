package com.lumina.bridge.look;

import com.lumina.bridge.Face;

/**
 * A flat piece of a block's look, four corners in the order the game wants them: from the picture's upper left down, then right.
 *
 * @param xyz three for each corner, in blocks from the block's lowest corner
 * @param uv  two for each corner, in parts of the whole picture
 */
public record Piece(Face face, float[] xyz, float[] uv) {
}
