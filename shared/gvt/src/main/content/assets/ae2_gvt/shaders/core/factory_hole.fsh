#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// The hole in a large gravity factory (LargeEffect), by data.x: the ball, with stars that stand still on the screen and a rim; the rings of light round it; its amber
// disc; the squares that fall into it. coord is the place on the rings' pane and on the disc, in the hole's radii, and how pale a square is.

const float AMBER_IN = 1.25, AMBER_OUT = 3.03;

float hash13(vec3 p) {
    return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
}

float vnoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash13(i), hash13(i + vec3(1.0, 0.0, 0.0)), u.x), mix(hash13(i + vec3(0.0, 1.0, 0.0)), hash13(i + vec3(1.0, 1.0, 0.0)), u.x), u.y),
               mix(mix(hash13(i + vec3(0.0, 0.0, 1.0)), hash13(i + vec3(1.0, 0.0, 1.0)), u.x), mix(hash13(i + vec3(0.0, 1.0, 1.0)), hash13(i + vec3(1.0, 1.0, 1.0)), u.x), u.y), u.z);
}

float fbm(vec3 p) {
    return (vnoise(p) * 0.5 + vnoise(p * 2.03 + 7.1) * 0.25 + vnoise((p * 2.03 + 7.1) * 2.03 + 7.1) * 0.125) / 0.875;
}

float hash21(vec2 c, float k) {
    return fract(sin(c.x * 12.9898 + c.y * 78.233 + k * 37.719) * 43758.5453);
}

float stars(vec2 px, float t, float cell, vec2 drift, float bright, float size, float l) {
    vec2 uv = px / cell + drift * t * 0.1 + vec2(l * 3.1, l * 1.7);
    vec2 c = floor(uv);
    vec2 star = vec2(hash21(c, l + 1.0), hash21(c, l + 11.0));
    float b = pow(hash21(c, l + 21.0), 3.0);
    vec2 d = (uv - c - star) * cell;
    float twinkle = 0.75 + 0.25 * sin(t * 3.0 + hash21(c, l + 31.0) * 40.0);
    return bright / 255.0 * b * twinkle * exp(-dot(d, d) / size);
}

// three layers of them, in pixels of the screen, drifting slowly over a faint nebula
float starfield(vec2 px, float t) {
    float n = fbm(vec3(px / 90.0, t * 0.05));
    float val = (2.0 + 10.0 * n * n) / 255.0;
    val += stars(px, t, 6.0, vec2(1.2, 0.4), 170.0, 0.7, 0.0) + stars(px, t, 10.0, vec2(0.7, -0.5), 230.0, 1.1, 1.0) + stars(px, t, 17.0, vec2(0.35, 0.2), 255.0, 1.8, 2.0);
    return clamp(val, 0.0, 1.0);
}

float ring(float r, float at, float wide) {
    float d = (r - at) / wide;
    return exp(-d * d);
}

vec3 ramp(float heat) {
    vec3 a = vec3(0.62, 0.22, 0.05), b = vec3(0.93, 0.45, 0.08), c = vec3(1.0, 0.68, 0.16), d = vec3(1.0, 0.87, 0.5), e = vec3(1.0, 0.97, 0.85);
    return heat < 1.0 ? mix(a, b, heat) : heat < 2.0 ? mix(b, c, heat - 1.0) : heat < 3.0 ? mix(c, d, heat - 2.0) : mix(d, e, heat - 3.0);
}

// a slow spiral of three arms, from dull orange at the edge to pale yellow at the hole
vec4 amber(float t) {
    float r = length(coord);
    float fall = clamp((AMBER_OUT - r) / (AMBER_OUT - AMBER_IN), 0.0, 1.0);
    float turn = atan(coord.y, coord.x) * 3.0 - log(max(r, 0.01)) * 7.0 + t * 1.5708;
    float b = pow(fall, 0.9) * (0.45 + 0.4 * (0.5 + 0.5 * sin(turn)) + 0.15 * (0.5 + 0.5 * sin(turn * 2.0 + 1.3)));
    float heat = clamp(pow(b, 0.8) * pow(fall, 0.35) * 4.3, 0.0, 3.999);
    return vec4(ramp(heat), clamp(b * 1.7, 0.0, 0.97) * clamp((r - AMBER_IN) / 0.14, 0.0, 1.0));
}

void main() {
    float t = GameTime * 1200.0;
    int part = data.x;
    if (part == 3) {
        fragColor = vec4(mix(vec3(1.0, 0.72, 0.22), vec3(1.0, 0.93, 0.62), coord.x > 0.5 ? 1.0 : 0.0), vertexColor.a);
    } else if (part == 2) {
        fragColor = amber(t);
    } else if (part == 1) {
        float r = length(coord);
        float a = max(ring(r, 1.9, 0.12) * 0.55, ring(r, 1.05, 0.05) * 0.6);
        if (r < 1.0 || a < 0.004)
            discard;
        fragColor = vec4(1.0, 1.0, 1.0, a);
    } else {
        float facing = abs(dot(normalize(viewNormal), normalize(-viewPos)));
        fragColor = vec4(vec3(clamp(starfield(gl_FragCoord.xy, t) + pow(1.0 - facing, 3.0) * 140.0 / 255.0, 0.0, 1.0)), 1.0);
    }
}
