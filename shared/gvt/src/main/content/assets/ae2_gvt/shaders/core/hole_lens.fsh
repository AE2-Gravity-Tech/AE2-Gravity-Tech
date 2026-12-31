#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// The world behind a hole, bent (HoleScene). coord is the place on the pane, which faces the eye, in the hole's radii.
//  - a black hole is a lens: the pixel at r shows what is at r - K / r, so what is behind the hole is stretched round it, with a ring of light and a thin one
//  - a white one magnifies: near it everything is ZOOM times as large, less and less to the edge; never folded; and a tight white glow
// Only what is well behind the hole is bent. The pane is flat, and a block beside the hole would be torn in two.

const float RADIUS = 0.35;
const float EXTENT = 7.0;       // half the pane
const float K = 3.61;           // the ring of light is at its root
const float ZOOM = 2.5;
const float BEHIND_MIN = 0.5, BEHIND_FULL = 5.0;    // blocks behind the hole where it begins to be bent, and where it is wholly
const float IN_FRONT = 2.5;     // nearer than the hole by this it hides the pane; ground right below the hole does not

float ring(float r, float at, float wide) {
    float d = (r - at) / wide;
    return exp(-d * d);
}

void main() {
    float up = upward();
    float r = length(coord);
    vec2 here = gl_FragCoord.xy;
    float pane = -viewPos.z;
    float behind = farAt(here) - pane;
    if (r < 1.0 || r > EXTENT || behind < -IN_FRONT)
        discard;
    bool white = vertexColor.r > 0.5;
    float fade = 1.0 - smoothstep(EXTENT * 0.3, EXTENT, r);
    float scale = white ? mix(1.0 / ZOOM, 1.0, smoothstep(1.5, EXTENT, r)) : 1.0 - K / (r * r) * fade * fade;
    vec2 there = here + coord * vec2(1.0, up) * RADIUS * pixelsPerBlock() * (scale - 1.0);
    // how far behind it is, both this pixel and the one it is taken from
    float bend = smoothstep(BEHIND_MIN, BEHIND_FULL, min(behind, farAt(there) - pane));
    vec3 c = frameAt(mix(here, there, bend));
    if (white) {
        float near = clamp(1.0 - (r - 1.0) / 0.8, 0.0, 1.0);
        c = mix(c, vec3(1.0), near * near * 0.6);
    } else {
        c = mix(c, vec3(1.0), ring(r, 1.9, 0.12) * 0.55);
        c = mix(c, vec3(1.0), ring(r, 1.05, 0.05) * 0.6);
    }
    fragColor = vec4(c, 1.0);
}
