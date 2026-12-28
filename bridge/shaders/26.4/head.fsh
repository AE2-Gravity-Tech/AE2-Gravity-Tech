#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:oit.glsl>

// What every effect gets, whatever the version: the eye's and the world's axes, its own coordinates, and data = (mode, value, 0).

layout(location = 0) in vec3 viewPos;
layout(location = 1) in vec3 viewNormal;
layout(location = 2) in vec3 worldPos;
layout(location = 3) in vec3 worldNormal;
layout(location = 4) in vec4 vertexColor;
layout(location = 5) in vec2 coord;
layout(location = 6) flat in ivec3 data;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

// the effect paints into this, and tail.fsh hands it on: with improved transparency this version draws light in three stages
vec4 painted;
#define fragColor painted
#define main paint
