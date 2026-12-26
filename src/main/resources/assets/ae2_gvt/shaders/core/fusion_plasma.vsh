#version 150

// The fusion tower's star and rings (FusionPlasmaRenderer). Vanilla ENTITY vertex format:
//   Color.a  = 1 the star's disc, about 0.5 the light round it, 0 a ring (Color.rgb is then what is drawn)
//   Color    = the star's colour for its temperature
//   UV0      = star: the place on a square through the star's middle that faces the camera, in star radii
//   UV1, UV2 = star: the camera as seen from the star's middle: direction * 32767, and sqrt(distance / 64 star radii) * 32767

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
flat out vec3 eye;

void main() {
    // Some drivers number the vertex attributes by where the shader first uses them, not by the vertex format, so an attribute
    // this shader leaves out (or reads late) is fed the wrong data. Read all six at the top, in the format's order, and keep them alive.
    vec3 ae_p = Position; vec4 ae_c = Color; vec2 ae_t = UV0; ivec2 ae_o = UV1; ivec2 ae_l = UV2; vec3 ae_n = Normal;

    gl_Position = ProjMat * ModelViewMat * vec4(ae_p, 1.0);
    colour = ae_c;
    at = ae_t;
    float far = float(ae_l.y) / 32767.0;
    eye = normalize(vec3(ae_o, ae_l.x) + vec3(0.0, 0.0, 1.0e-3)) * far * far * 64.0;
    if (ae_n.x > 1000.0)
        gl_Position = vec4(2.0);   // never true: only so the normal is not optimised away
}
