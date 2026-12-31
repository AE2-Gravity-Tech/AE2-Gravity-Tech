
// for those that bend: the picture as it is up to now, and how far everything in it is. Places are pixels, from the same corner as gl_FragCoord.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec2 Size;

vec2 frameSize() {
    return Size;
}

vec3 frameAt(vec2 px) {
    return texture2D(Sampler0, clamp(px / frameSize(), vec2(0.0), vec2(1.0))).rgb;
}

// in blocks, straight ahead
float farAt(vec2 px) {
    float d = texture2D(Sampler1, clamp(px / frameSize(), vec2(0.0), vec2(1.0))).r * 2.0 - 1.0 + gl_ProjectionMatrix[2][2];
    return abs(d) < 1.0e-7 ? 1.0e7 : gl_ProjectionMatrix[3][2] / d;
}

// at this place
float pixelsPerBlock() {
    return gl_ProjectionMatrix[1][1] * 0.5 * frameSize().y / max(-viewPos.z, 0.5);
}

// 1 where pixels are counted from below, or -1. Not after a discard.
float upward() {
    return dFdy(viewPos.y / viewPos.z) > 0.0 ? -1.0 : 1.0;
}
