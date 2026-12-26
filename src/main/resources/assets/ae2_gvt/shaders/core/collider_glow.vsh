#version 150

// A round sprite of the graviton collider (GravitonColliderRenderer). Vanilla ENTITY vertex format:
//   Color = its colour and strength, UV0 = the place in it (-1..1), UV1.x = its kind (ColliderBeams)

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 colour;
out vec2 at;
flat out int kind;

void main() {
    // Some drivers number the vertex attributes by where the shader first uses them, not by the vertex format, so an attribute
    // this shader leaves out (or reads late) is fed the wrong data. Read all six at the top, in the format's order, and keep them alive.
    vec3 ae_p = Position; vec4 ae_c = Color; vec2 ae_t = UV0; ivec2 ae_o = UV1; ivec2 ae_l = UV2; vec3 ae_n = Normal;

    gl_Position = ProjMat * ModelViewMat * vec4(ae_p, 1.0);
    colour = ae_c;
    at = ae_t;
    kind = ae_o.x;
    if (ae_n.x > 1000.0 || ae_l.x > 100000)
        gl_Position = vec4(2.0);   // never true: only so that they are not optimised away
}
