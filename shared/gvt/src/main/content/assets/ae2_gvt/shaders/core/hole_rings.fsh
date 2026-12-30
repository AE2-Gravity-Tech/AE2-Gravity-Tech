#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// Only the rings of light round a hole, where nothing is bent: far off, or at the lowest detail. coord is the place on the pane, in the hole's radii.

float ring(float r, float at, float wide) {
    float d = (r - at) / wide;
    return exp(-d * d);
}

void main() {
    float r = length(coord);
    float near = clamp(1.0 - (r - 1.0) / 0.8, 0.0, 1.0);
    float a = vertexColor.r > 0.5 ? near * near * 0.6 : max(ring(r, 1.9, 0.12) * 0.55, ring(r, 1.05, 0.05) * 0.6);
    if (r < 1.0 || a < 0.004)
        discard;
    fragColor = vec4(1.0, 1.0, 1.0, a);
}
