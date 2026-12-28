package com.lumina.ae2_gvt.hub;

/** Three numbers, changed in place; the vectors of newer games are not in the old ones. */
final class Vec {
    float x, y, z;

    Vec() {
    }

    Vec(float x, float y, float z) {
        set(x, y, z);
    }

    Vec(Vec o) {
        set(o);
    }

    Vec set(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    Vec set(Vec o) {
        return set(o.x, o.y, o.z);
    }

    Vec add(float x, float y, float z) {
        return set(this.x + x, this.y + y, this.z + z);
    }

    Vec add(Vec o) {
        return add(o.x, o.y, o.z);
    }

    Vec sub(float x, float y, float z) {
        return add(-x, -y, -z);
    }

    Vec sub(Vec o) {
        return sub(o.x, o.y, o.z);
    }

    Vec mul(float by) {
        return set(x * by, y * by, z * by);
    }

    Vec cross(float ox, float oy, float oz) {
        return set(y * oz - z * oy, z * ox - x * oz, x * oy - y * ox);
    }

    Vec cross(Vec o) {
        return cross(o.x, o.y, o.z);
    }

    Vec lerp(Vec to, float by) {
        return set(x + (to.x - x) * by, y + (to.y - y) * by, z + (to.z - z) * by);
    }

    float lengthSquared() {
        return x * x + y * y + z * z;
    }

    Vec normalize() {
        return normalize(1);
    }

    /** To that length. */
    Vec normalize(float length) {
        return mul(length / (float) Math.sqrt(lengthSquared()));
    }
}
