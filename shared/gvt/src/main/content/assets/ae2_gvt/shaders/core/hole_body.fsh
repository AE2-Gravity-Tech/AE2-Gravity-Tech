#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// A hole and its disc (HoleScene). vertexColor.r is 1 for a white one, .g for the disc; coord is the place on the disc, in the hole's radii.
//  - the ball: stars that stand still on the screen, dark ones on white for a white hole, and a rim, so that it still looks round
//  - the disc: of a black one violet-white, glowing as it spirals in; of a white one dark, thrown out, the other way round

const float DISC_IN = 1.25, DISC_OUT = 2.7;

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

void main() {
    float t = GameTime * 1200.0;
    bool white = vertexColor.r > 0.5;
    if (vertexColor.g < 0.5) {
        float stars = starfield(gl_FragCoord.xy, t);
        float facing = abs(dot(normalize(viewNormal), normalize(-viewPos)));
        float rim = pow(1.0 - facing, 3.0);
        float g = white ? clamp(1.0 - stars - rim * 110.0 / 255.0, 0.0, 1.0) : clamp(stars + rim * 140.0 / 255.0, 0.0, 1.0);
        fragColor = vec4(vec3(g), 1.0);
        return;
    }
    float r = length(coord);
    float swirl = 0.5 + 0.5 * sin(atan(coord.y, coord.x) * 3.0 - r * 2.2 + (white ? -1.0 : 1.0) * t * 2.0);
    float fall = clamp((DISC_OUT - r) / (DISC_OUT - DISC_IN), 0.0, 1.0);
    float inner = smoothstep(DISC_IN, DISC_IN + 0.15, r);
    if (white) {
        fragColor = vec4(0.12, 0.12, 0.16, clamp(swirl * fall * 0.9, 0.0, 1.0) * inner);
    } else {
        float b = pow(fall, 1.5) * (0.55 + 0.45 * swirl);
        fragColor = vec4(vec3(1.0, 0.78 * pow(b, 0.3), 1.0) * (0.55 + 0.45 * b), clamp(b * 1.4, 0.0, 1.0) * inner);
    }
}
