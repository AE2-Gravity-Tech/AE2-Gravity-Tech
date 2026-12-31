#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;       // mode, value
in ivec2 UV2;
in vec3 Normal;

out vec3 viewPos;
out vec3 viewNormal;
out vec3 worldPos;      // from the eye, by the world's axes
out vec3 worldNormal;
out vec4 vertexColor;
out vec2 coord;
flat out ivec3 data;

void main() {
    vec4 vp = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * vp;
    if (UV1.x == 1000)      // a sky, behind all there is
        gl_Position.z = gl_Position.w;
    viewPos = vp.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    worldPos = Position;
    worldNormal = Normal;
    vertexColor = Color;
    coord = UV0;
    data = ivec3(UV1, UV2.x);
}
