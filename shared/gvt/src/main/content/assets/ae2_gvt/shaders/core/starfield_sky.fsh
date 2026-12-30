#version 150

// Below the first line of its own, the same for every version; what is above comes from bridge/shaders.

out vec4 fragColor;

// The sky of the shattered starfield from its picture (starfield_bake): only the glow of the cracks moves.

void main() {
    vec4 sky = pictureAt(coord);
    float t = GameTime * 1200.0;
    fragColor = vec4(sky.rgb + vec3(0.45, 0.4, 0.8) * sky.a * (0.6 + 0.2 * sin(t + dot(normalize(worldPos), vec3(5.0, 7.0, 3.0)))), 1.0);
}
