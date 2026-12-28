#version 120

// What every effect gets, whatever the version: the eye's and the world's axes, its own coordinates, and data = (mode, value, 0).

uniform float GameTime;

varying vec3 viewPos;
varying vec3 viewNormal;
varying vec3 worldPos;
varying vec3 worldNormal;
varying vec4 vertexColor;
varying vec2 coord;
varying vec2 part;      // no whole numbers between the two shaders here

#define data ivec3(int(part.x + 0.5), int(part.y + 0.5), 0)
#define fragColor gl_FragColor
