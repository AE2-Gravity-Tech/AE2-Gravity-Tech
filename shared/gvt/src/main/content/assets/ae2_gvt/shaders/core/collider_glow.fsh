#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// A round sprite of the graviton collider (ColliderEffect): coord is the place in it, from -1 to 1, data.x its kind (Beams). Its light is laid over what is behind as far
// as it is bright, and a ball's body covers that wholly.

void main() {
    float r = length(coord);
    if (r >= 1.0) discard;
    float edge = (1.0 - r) * (1.0 - r);
    vec3 light = vertexColor.rgb * edge;
    float body = 0.0;
    if (data.x == 1) {              // dark: a black body in a bright rim
        body = 1.0 - smoothstep(0.50, 0.58, r);
        float rim = (r - 0.58) / 0.09;
        light = vertexColor.rgb * (exp(-rim * rim) * 1.1 + edge * 0.5 * (1.0 - body));
    } else if (data.x == 2) {       // bright: a white body
        body = 1.0 - smoothstep(0.38, 0.62, r);
        light = vertexColor.rgb * edge * 0.7 + body;
    } else if (data.x == 3) {       // a wave running out
        float band = (r - 0.82) / 0.07;
        light = vertexColor.rgb * exp(-band * band);
    }
    light = min(light, vec3(1.0));
    float over = max(body, max(light.r, max(light.g, light.b)));
    if (over * vertexColor.a < 0.003) discard;
    fragColor = vec4(light / over, over * vertexColor.a);
}
