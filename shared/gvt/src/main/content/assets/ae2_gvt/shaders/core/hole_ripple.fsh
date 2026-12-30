#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// A wave in space round a hole: a clear shell that only bends what is behind it, in a band just inside its rim, out along its normal. coord.x is how far
// it pushes there, in blocks, below 0 it pulls; coord.y how much brighter it is.

void main() {
    float up = upward();
    vec3 n = normalize(viewNormal);
    float facing = abs(dot(n, normalize(-viewPos)));       // 0 at the rim
    float band = smoothstep(0.06, 0.28, facing) * (1.0 - smoothstep(0.28, 0.7, facing));
    float push = coord.x * band, glow = coord.y * band;
    vec2 here = gl_FragCoord.xy;
    if ((abs(push) < 0.0005 && glow < 0.003) || farAt(here) < -viewPos.z)
        discard;
    vec2 out2 = length(n.xy) > 0.0001 ? normalize(n.xy) : vec2(0.0);
    fragColor = vec4(frameAt(here - out2 * vec2(1.0, up) * push * pixelsPerBlock()) + vec3(glow), 1.0);
}
