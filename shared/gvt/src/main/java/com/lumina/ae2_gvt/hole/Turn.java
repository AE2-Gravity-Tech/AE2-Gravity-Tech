package com.lumina.ae2_gvt.hole;

/** Turns places round an axis through nothing. */
public final class Turn {
    private final double x, y, z, cos, sin;

    /** @param x y and z too: the axis, one long */
    public Turn(double x, double y, double z, double angle) {
        this.x = x;
        this.y = y;
        this.z = z;
        cos = Math.cos(angle);
        sin = Math.sin(angle);
    }

    public float[] of(float[] p) {
        double along = (x * p[0] + y * p[1] + z * p[2]) * (1 - cos);
        return new float[]{(float) (p[0] * cos + (y * p[2] - z * p[1]) * sin + x * along), (float) (p[1] * cos + (z * p[0] - x * p[2]) * sin + y * along),
                (float) (p[2] * cos + (x * p[1] - y * p[0]) * sin + z * along)};
    }
}
