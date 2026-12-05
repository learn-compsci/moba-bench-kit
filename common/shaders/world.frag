// Three-band toon shading with a team tint, a rim light and a hit flash. Outline pass writes flat ink.
in vec3 vColor;
in vec3 vNormal;
in vec3 vWorld;
flat in vec2 vTeamFlash;
uniform vec3 uLightDir;
uniform vec3 uCamPos;
uniform float uOutline;
out vec4 o;
void main() {
    if (uOutline > 0.0) { o = vec4(0.07, 0.06, 0.10, 1.0); return; }
    vec3 n = normalize(vNormal);
    if (!gl_FrontFacing) n = -n;
    float ndl = dot(n, uLightDir);
    float lit = smoothstep(-0.03, 0.03, ndl) * 0.55 + smoothstep(0.55, 0.61, ndl) * 0.25;
    vec3 team = vTeamFlash.x < 0.5 ? vec3(1.0) : (vTeamFlash.x < 1.5 ? vec3(1.25, 0.55, 0.5) : vec3(0.55, 0.8, 1.3));
    vec3 base = vColor * team;
    vec3 c = base * (vec3(0.40, 0.43, 0.58) + lit * vec3(1.0, 0.95, 0.82));
    float rim = pow(1.0 - max(dot(n, normalize(uCamPos - vWorld)), 0.0), 3.0);
    c += rim * 0.18 * team;
    c = mix(c, vec3(1.0), vTeamFlash.y * 0.65);
    o = vec4(c, 1.0);
}
