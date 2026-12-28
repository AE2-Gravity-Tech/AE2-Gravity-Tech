package com.lumina.bridge.effect;

/** Four corners make a face, seen from both sides. */
public interface Brush {
    /**
     * @param x     in blocks from the block's middle; y and z too
     * @param u     the effect's own; {@code v} too
     * @param mode  a number for the shader, which part of the effect it is; {@code value} too. 0 to 32767, the same at all four corners
     * @param nx    its normal, of length 1
     */
    void corner(float x, float y, float z, int rgb, int alpha, float u, float v, int mode, int value, float nx, float ny, float nz);
}
