#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// The fusion generator's star (FusionEffect), after pictures of the real sun in ultraviolet: a surface of glowing threads, light streaming off it,
// and loops of plasma on the field lines over its active regions. One ray per pixel, in star radii round the star's middle; the colour is the
// temperature's. By data.x: 0 a ring, whose colour is given; 1 the disc; 2 the light round it. Those two are drawn apart, because only the disc
// hides what is behind it: each leaves the other's pixels out.

/** How far out the light reaches; FusionEffect.REACH, as RADIUS in blocks. */
const float REACH = 1.95, RADIUS = 5.06;
const int REGIONS = 6;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

vec3 gradient(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx) * 2.0 - 1.0;
}

// gradient noise, about 0..1: value noise shows its grid as ladders once it is folded into ridges
float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p), u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
#define CORNER(o) dot(gradient(i + o), f - o)
    float v = mix(mix(mix(CORNER(vec3(0.0, 0.0, 0.0)), CORNER(vec3(1.0, 0.0, 0.0)), u.x), mix(CORNER(vec3(0.0, 1.0, 0.0)), CORNER(vec3(1.0, 1.0, 0.0)), u.x), u.y),
                  mix(mix(CORNER(vec3(0.0, 0.0, 1.0)), CORNER(vec3(1.0, 0.0, 1.0)), u.x), mix(CORNER(vec3(0.0, 1.0, 1.0)), CORNER(vec3(1.0, 1.0, 1.0)), u.x), u.y), u.z);
    return clamp(0.5 + 0.75 * v, 0.0, 1.0);
}

const mat3 TURN = mat3(0.0, 0.8, 0.6, -0.8, 0.36, -0.48, -0.6, -0.48, 0.64);

float clouds(vec3 p, int octaves) {
    float a = 0.5, s = 0.0;
    for (int i = 0; i < octaves; i++) {
        s += a * noise(p);
        p = TURN * p * 2.03 + 7.1;
        a *= 0.5;
    }
    return s;
}

float threads(vec3 p, int octaves) {
    float a = 0.55, s = 0.0;
    for (int i = 0; i < octaves; i++) {
        float v = 1.0 - abs(2.0 * noise(p) - 1.0);
        s += a * v * v * v;
        p = TURN * p * 2.1 + 3.7;
        a *= 0.55;
    }
    return s;
}

vec3 spin(vec3 p, float a) {
    float c = cos(a), s = sin(a);
    return vec3(c * p.x + s * p.z, p.y, -s * p.x + c * p.z);
}

// active regions: where the magnetic field comes out of the surface; loops stand there and the surface below is hot
void region(int i, out vec3 a, out vec3 b) {
    float f = float(i);
    float y = (mod(f, 2.0) < 0.5 ? 1.0 : -1.0) * (0.22 + 0.13 * fract(f * 0.618 + 0.3)), ph = f * 2.39996 + 0.5;
    a = normalize(vec3(cos(ph), y * 1.5, sin(ph)));
    b = normalize(cross(a, normalize(vec3(0.25 * sin(f * 4.0), 1.0, 0.3))));
    b = normalize(b * (0.55 + 0.4 * sin(f * 7.0)) + cross(a, b));
}

float surface(vec3 n, float t, bool close) {
    vec3 w = vec3(noise(n * 4.0 + t * 0.05), noise(n * 4.0 + 9.2 - t * 0.04), noise(n * 4.0 + 17.7 + t * 0.045)) - 0.5;
    vec3 w2 = vec3(noise(n * 13.0 + t * 0.12), noise(n * 13.0 + 5.1 - t * 0.11), noise(n * 13.0 + 23.3 + t * 0.1)) - 0.5;
    float hot = 0.0;
    vec3 pull = vec3(0.0);
    for (int i = 0; i < REGIONS; i++) {
        vec3 a, b;
        region(i, a, b);
        vec3 d = n - a;
        float x = dot(d, b), k = length(d - b * x), g = exp(-(x * x * 14.0 + k * k * 45.0));
        hot += g;
        pull += b * x * g * 0.9;
    }
    vec3 q = n + w * 0.30 + w2 * 0.07 - pull;        // the threads are drawn out along the field near a region
    float big = smoothstep(0.30, 0.72, clouds(q * 2.4 + t * 0.02, 4));
    float broad = threads(q * 9.0 + vec3(0.0, t * 0.05, 0.0), 4);
    // far away the finest grain is smaller than a pixel: its mean
    float fine = close ? threads(q * 31.0 - t * 0.09, 3) : 0.5;
    float grain = close ? noise(n * 60.0 + vec3(t * 0.6, 0.0, -t * 0.5)) * 0.6 + noise(n * 125.0 - t * 0.8) * 0.4 : 0.5;
    float dark = smoothstep(0.47, 0.36, clouds(q * 1.9 + 31.0, 3));
    float light = 0.05 + 0.22 * big + (0.35 + 0.85 * big) * broad * broad * 1.5 + 0.42 * fine * fine * (0.4 + big);
    light *= (0.62 + 0.76 * grain) * (1.0 - 0.72 * dark);
    return light + hot * (0.10 + 2.9 * broad * broad + 1.5 * fine * fine);
}

/** Two octaves of clouds instead of three: as bright as those on the whole. */
const float MEAN = 0.875 / 0.75;

/** How bright the streams are at a place. */
float streams(vec3 p, float t, float fine) {
    vec3 n = normalize(p);
    return 0.42 * smoothstep(0.30, 0.68, clouds(n * 3.2 + vec3(0.0, 0.0, t * 0.02), 2) * MEAN) * (0.45 + 1.1 * fine);
}

/**
 * The light along a ray. Its streams are wide: they are looked up at three places round the nearest one to the star and blended
 * between, and their fine grain, which follows the picture and not the depth, once. Only the fall-off is worked out in steps.
 */
float corona(vec3 ro, vec3 rd, float from, float to, float nearest, bool hit, float t) {
    float middle = hit ? 0.5 * (from + to) : clamp(nearest, from, to), reach = 0.62;
    vec3 p = ro + rd * middle;
    float h = length(p) - 1.0;
    float fine = clouds(p / (1.0 + h) * 11.0 + vec3(t * 0.05) - p / (1.0 + h) * h * 1.5, 2) * MEAN;
    float at0 = streams(p, t, fine), before = at0, after = at0;
    if (!hit) {
        before = streams(p - rd * reach, t, fine);
        after = streams(p + rd * reach, t, fine);
    }
    const int STEPS = 14;
    float part = (to - from) / float(STEPS), e = 0.0;
    for (int i = 0; i < STEPS; i++) {
        float s = from + (float(i) + 0.5) * part, up = length(ro + rd * s) - 1.0, off = clamp((s - middle) / reach, -1.0, 1.0);
        float lit = mix(at0, off < 0.0 ? before : after, abs(off));
        e += (exp(-up * 15.0) * 0.62 + exp(-up * 4.6) * lit) * smoothstep(0.95, 0.55, up);
    }
    return e * part;
}

float loops(vec3 p, int i, vec3 a, vec3 b, float t) {
    vec3 d = p - a * 0.965;
    float x = dot(d, b), y = dot(d, a), z = dot(d, cross(a, b));
    if (y < 0.0) return 0.0;
    float f = float(i), cycle = fract(t / 18.0 + f * 0.41), grow = 1.0, fade = 1.0;
    if (i < 2) {        // two of them swell and let go
        grow = 1.0 + 1.6 * smoothstep(0.55, 1.0, cycle);
        fade = smoothstep(0.0, 0.15, cycle) * (1.0 - smoothstep(0.82, 1.0, cycle));
    }
    float s = 0.10 + 0.075 * fract(f * 0.77 + 0.2), q = sqrt(y * y + z * z) / grow, az = atan(z, y);
    float line = atan(2.0 * s * q, x * x + q * q - s * s);        // circles through both feet: one value is one field line, small = tall
    float window = smoothstep(0.70, 0.9, line) * smoothstep(2.3, 1.6, line) * smoothstep(0.62, 0.12, abs(az + 0.22 * sin(f * 3.0)));
    if (window <= 0.0) return 0.0;
    float th = noise(vec3(line * 11.0, az * 5.0 + f * 9.0, f * 5.0)) * 0.5 + noise(vec3(line * 26.0, az * 9.0, f * 3.0 + t * 0.06)) * 0.5;
    th = smoothstep(0.55, 0.76, th);
    float along = log(((x + s) * (x + s) + q * q) / ((x - s) * (x - s) + q * q)), flow = 0.45 + noise(vec3(along * 1.6 - t * 0.9, line * 5.0, f));
    float feet = 1.0 + 1.2 * smoothstep(0.6, 3.0, abs(along));
    return window * fade * (th * 12.0 * flow * feet + 0.12);
}

void main() {
    if (data.x == 0) {
        fragColor = vec4(vertexColor.rgb, 1.0);
        return;
    }
    bool disc = data.x == 1;
    vec3 at = worldPos / RADIUS;
    float pixel = length(vec2(length(dFdx(at)), length(dFdy(at))));
    // which way the eye is from the star's middle; the square goes through that, so how far it is, too
    vec3 toEye = vec3(coord.x, 1.0 - abs(coord.x) - abs(coord.y), coord.y);
    if (toEye.y < 0.0)
        toEye.xz = (1.0 - abs(toEye.zx)) * vec2(toEye.x < 0.0 ? -1.0 : 1.0, toEye.z < 0.0 ? -1.0 : 1.0);
    toEye = normalize(toEye);
    vec3 ro = toEye * max(0.0, -dot(at, toEye)), rd = normalize(at);
    float t = GameTime * 1200.0;

    float b = dot(ro, rd), c = dot(ro, ro), outer = b * b - c + REACH * REACH, inner = b * b - c + 1.0;
    float surfaceAt = c < 1.0 ? 0.0 : -b - sqrt(max(inner, 0.0));
    bool hit = c < 1.0 || (inner > 0.0 && surfaceAt > 0.0);
    if (hit != disc || outer < 0.0) discard;
    float from = max(0.0, -b - sqrt(outer)), to = hit ? surfaceAt : -b + sqrt(outer);
    if (to < from) discard;

    float turned = t * 0.035;
    ro = spin(ro, turned);
    rd = spin(rd, turned);
    vec3 tint = pow(vertexColor.rgb, vec3(2.2));
    tint /= max(tint.r, max(tint.g, tint.b));

    // fewer steps where the star is small on the screen
    bool close = pixel < 0.02;
    int loopSteps = close ? 40 : 20;
    float jitter = hash(vec3(gl_FragCoord.xy, 3.0)), glow = corona(ro, rd, from, to, -b, hit, t);
    for (int i = 0; i < REGIONS; i++) {
        vec3 a, across;
        region(i, a, across);
        // only rays that meet the loops pay for them
        vec3 m = ro - a * 1.12;
        float size = i < 2 ? 0.42 : 0.30, mb = dot(m, rd), meets = mb * mb - dot(m, m) + size * size;
        if (meets <= 0.0) continue;
        float near = max(0.0, -mb - sqrt(meets)), end = min(to, -mb + sqrt(meets));
        if (end <= near) continue;
        float du = (end - near) / float(loopSteps);
        for (int j = 0; j < loopSteps; j++)
            glow += loops(ro + rd * (near + (float(j) + jitter) * du), i, a, across, t) * du;
    }
    vec3 light = 1.0 - exp(-pow(tint + 0.004, vec3(1.25)) * glow * 1.9);
    if (hit) {
        vec3 n = normalize(ro + rd * surfaceAt);
        float facing = max(0.0, -dot(n, rd));
        // the edge is bright, as in ultraviolet pictures
        float s = surface(n, t, close) * (0.80 + 0.3 * facing) + 0.38 * pow(1.0 - facing, 3.5);
        vec3 deep = pow(tint + 0.004, vec3(1.0 + 0.75 * exp(-s * 1.3)));        // cooler plasma is deeper in colour, not just darker
        vec3 base = 1.0 - exp(-deep * s * 3.4);
        light = base + light * (1.0 - base);
    }
    light = pow(light, vec3(1.0 / 2.2));
    // the light is laid over what is behind as far as it is bright, so that it never gets past white
    float over = hit ? 1.0 : max(light.r, max(light.g, light.b));
    if (over < 0.003) discard;
    fragColor = vec4(light / over, over);
}
