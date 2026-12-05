in vec2 vL;
flat in vec4 vCol;
out vec4 o;
void main() { float d = length(vL); float g = (1.0 - smoothstep(0.0, 1.0, d)); o = vec4(vCol.rgb * (g * g * 1.6) * vCol.a, 1.0); }
