#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// The picture behind a graviton collector's core (CollectorScene): it swirls towards the middle and is larger there, with rings that run inward; most in the middle,
// nothing at the pane's edge. coord is the place on the pane, from -1 to 1 each way.

const float TAU = 6.2831853;

void main() {
    float up = upward();
    // to pixels, so that the swirl is round whatever the pane's shape
    vec2 pixels = vec2(1.0 / length(vec2(dFdx(coord.x), dFdy(coord.x))), 1.0 / length(vec2(dFdx(coord.y), dFdy(coord.y))));
    float r = length(coord);
    vec2 here = gl_FragCoord.xy;
    if (r > 1.0 || farAt(here) < -viewPos.z)        // the pillars before it stay as they are
        discard;
    float t = GameTime * 1200.0 / 2.2;
    float fall = pow(1.0 - r, 1.5), wave = sin(TAU * (2.5 * r + t));
    float zoom = fall * (0.32 + 0.28 * wave), twist = fall * 1.1 * (0.6 + 0.4 * wave);
    vec2 p = coord * pixels, q = p * (1.0 + zoom);
    float c = cos(twist), s = sin(twist);
    q = vec2(q.x * c - q.y * s, q.x * s + q.y * c);
    fragColor = vec4(frameAt(here + (q - p) * vec2(1.0, up)), 1.0);
}
