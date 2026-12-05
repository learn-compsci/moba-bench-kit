in vec2 vL;
flat in vec4 vCol;
flat in float vKind;
out vec4 o;
void main() {
    float d = length(vL);
    if (vKind < 0.5) { o = vec4(0.0, 0.0, 0.05, (1.0 - smoothstep(0.35, 1.0, d)) * 0.42); return; }
    if (vKind < 1.5) { o = vec4(vCol.rgb, smoothstep(0.88, 0.91, d) * (1.0 - smoothstep(0.97, 1.0, d)) * 0.9); return; }
    if (vKind < 2.5) {
        float band = smoothstep(0.70, 0.92, d) * (1.0 - smoothstep(0.96, 1.0, d));
        o = vec4(vCol.rgb + band * 0.4, (band + 0.12 * (1.0 - smoothstep(0.9, 1.0, d))) * (1.0 - vCol.a)); return;
    }
    float a = atan(vL.y, vL.x), spokes = 0.5 + 0.5 * cos(a * 12.0 + d * 6.0);
    float disc = 1.0 - smoothstep(0.94, 1.0, d);
    float fade = 1.0 - smoothstep(0.6, 1.0, vCol.a);
    o = vec4(mix(vCol.rgb, vec3(1.0), spokes * d * 0.6), disc * (0.28 + 0.3 * spokes * d + 0.3 * smoothstep(0.9, 0.95, d)) * fade);
}
