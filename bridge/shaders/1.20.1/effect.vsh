#version 150

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 IViewRotMat;       // the places come turned to the eye already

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
    viewPos = vp.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    worldPos = IViewRotMat * Position;
    worldNormal = IViewRotMat * Normal;
    vertexColor = Color;
    coord = UV0;
    data = ivec3(UV1, UV2.x);
}
