
// for a sky: its picture, by parts of its width and height

uniform sampler2D Sampler0;

vec4 pictureAt(vec2 at) {
    return texture(Sampler0, at);
}
