// Ground decals: blob shadows, selection and range rings, shockwave, frost nova.
layout(location = 0) in vec2 aCorner;   // -1..1
layout(location = 5) in vec4 iA;        // x, z, radius, kind      (blob mode: a creep instance, x z . .)
layout(location = 6) in vec4 iB;        // r, g, b, phase          (blob mode: . scale . .)
uniform mat4 uViewProj;
uniform int uBlob;
out vec2 vL;
flat out vec4 vCol;
flat out float vKind;
void main() {
    float r = uBlob == 1 ? 0.42 * iB.y : iA.z;
    vL = aCorner; vKind = uBlob == 1 ? 0.0 : iA.w; vCol = iB;
    gl_Position = uViewProj * vec4(iA.x + aCorner.x * r, 0.03 + 0.01 * vKind, iA.y + aCorner.y * r, 1.0);
}
