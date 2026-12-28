#version 120

uniform vec3 Eye;       // the matrix brings the world to the eye, which is not quite at its zero

varying vec3 viewPos;
varying vec3 viewNormal;
varying vec3 worldPos;      // from the eye, by the world's axes
varying vec3 worldNormal;
varying vec4 vertexColor;
varying vec2 coord;
varying vec2 part;

void main() {
    vec4 vp = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ProjectionMatrix * vp;
    viewPos = vp.xyz;
    viewNormal = mat3(gl_ModelViewMatrix) * gl_Normal;
    worldPos = gl_Vertex.xyz - Eye;
    worldNormal = gl_Normal;
    vertexColor = gl_Color;
    coord = gl_MultiTexCoord0.xy;
    part = gl_MultiTexCoord0.zw;        // mode, value
}
