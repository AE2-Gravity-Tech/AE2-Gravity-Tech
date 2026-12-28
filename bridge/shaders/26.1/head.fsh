#version 330

#moj_import <minecraft:globals.glsl>

// What every effect gets, whatever the version: the eye's and the world's axes, its own coordinates, and data = (mode, value, 0).

in vec3 viewPos;
in vec3 viewNormal;
in vec3 worldPos;
in vec3 worldNormal;
in vec4 vertexColor;
in vec2 coord;
flat in ivec3 data;

out vec4 fragColor;
