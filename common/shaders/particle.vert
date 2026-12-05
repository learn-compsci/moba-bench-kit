layout(location = 0) in vec2 aCorner;   // -1..1
layout(location = 5) in vec4 iA;        // x, y, z, size
layout(location = 6) in vec4 iB;        // r, g, b, a
uniform mat4 uViewProj;
uniform vec3 uRight;
uniform vec3 uUp;
out vec2 vL;
flat out vec4 vCol;
void main() { vL = aCorner; vCol = iB; gl_Position = uViewProj * vec4(iA.xyz + (uRight * aCorner.x + uUp * aCorner.y) * iA.w, 1.0); }
