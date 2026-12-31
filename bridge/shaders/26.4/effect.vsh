#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;       // mode, value
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec3 viewPos;
layout(location = 1) out vec3 viewNormal;
layout(location = 2) out vec3 worldPos;      // from the eye, by the world's axes
layout(location = 3) out vec3 worldNormal;
layout(location = 4) out vec4 vertexColor;
layout(location = 5) out vec2 coord;
layout(location = 6) flat out ivec3 data;

void main() {
    vec4 vp = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * vp;
    if (UV1.x == 1000)      // a sky, behind all there is
        gl_Position.z = 0.0;
    viewPos = vp.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    worldPos = Position;
    worldNormal = Normal;
    vertexColor = Color;
    coord = UV0;
    data = ivec3(UV1, UV2.x);
}
