layout(location = 0) in vec2 aCorner;   // 0..1
uniform mat4 uViewProj;
uniform float uMap;
out vec2 vW;
void main() { vW = aCorner * uMap; gl_Position = uViewProj * vec4(vW.x, 0.0, vW.y, 1.0); }
