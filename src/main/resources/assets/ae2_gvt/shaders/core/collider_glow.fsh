#version 150

// Light is added to the picture and a ball's body covers it: colour = light, alpha = how much is covered.

in vec4 colour;
in vec2 at;
flat in int kind;

out vec4 fragColor;

void main() {
    float r = length(at);
    if (r >= 1.0) discard;
    float edge = (1.0 - r) * (1.0 - r);
    vec3 light;
    float body = 0.0;
    if (kind == 1) {            // dark: a black body in a bright rim
        body = 1.0 - smoothstep(0.50, 0.58, r);
        float rim = (r - 0.58) / 0.09;
        light = colour.rgb * (exp(-rim * rim) * 1.1 + edge * 0.5 * (1.0 - body));
    } else if (kind == 2) {     // bright: a white body
        body = 1.0 - smoothstep(0.38, 0.62, r);
        light = colour.rgb * edge * 0.7 + body;
    } else if (kind == 3) {     // a wave running out
        float band = (r - 0.82) / 0.07;
        light = colour.rgb * exp(-band * band);
    } else {
        light = colour.rgb * edge;
    }
    fragColor = vec4(light, body) * colour.a;
}
