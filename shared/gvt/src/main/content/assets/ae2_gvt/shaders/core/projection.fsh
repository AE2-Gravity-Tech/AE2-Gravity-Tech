#version 150

// Blocks that are to be put somewhere: their pictures as they are, a little brighter on top.

out vec4 fragColor;

void main() {
    vec4 colour = pictureAt(coord);
    if (colour.a < 0.1)
        discard;
    float light = 0.78 + 0.22 * worldNormal.y + 0.06 * abs(worldNormal.x);
    fragColor = vec4(colour.rgb * light, 1.0);
}
