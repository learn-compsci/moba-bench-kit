// Ground: one colour texel per map cell (lane, river, grass, jungle), cell edges, water shimmer, flow-field overlay.
in vec2 vW;
uniform sampler2D uTerrain;
uniform sampler2D uFlowTex;
uniform float uMap;
uniform float uTime;
uniform float uFlow;
out vec4 o;
void main() {
    vec3 c = texture(uTerrain, vW / uMap).rgb;
    vec2 cell = floor(vW), q = fract(vW) - 0.5;
    float px = max(fwidth(vW.x), fwidth(vW.y));
    float edge = smoothstep(0.5 - px * 1.5, 0.5, max(abs(q.x), abs(q.y))) * clamp(0.06 / px, 0.0, 1.0);
    c *= 1.0 - 0.10 * edge;
    float water = smoothstep(0.62, 0.70, c.b) * step(c.r, 0.35);
    c += water * 0.08 * sin(vW.x * 1.7 + vW.y * 2.3 + uTime * 2.0) * sin(vW.x * 0.9 - vW.y * 1.1 - uTime * 1.3);
    if (uFlow > 0.5) {
        vec2 d = normalize(texture(uFlowTex, (cell + 0.5) / uMap).rg * 2.0 - 1.0);
        vec2 l = vec2(dot(q, d), dot(q, vec2(-d.y, d.x)));
        float shaft = step(abs(l.y), 0.045) * step(-0.32, l.x) * step(l.x, 0.12);
        float head = step(0.12, l.x) * step(l.x, 0.38) * step(abs(l.y), (0.38 - l.x) * 0.75);
        c = mix(c, vec3(1.0, 0.97, 0.55), max(shaft, head) * 0.85 * clamp(0.25 / px, 0.0, 1.0));
    }
    o = vec4(c, 1.0);
}
