// Instanced characters (bone-table animation) and instanced static meshes. GLSL 3.30 core: runs on macOS's GL 4.1.
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec3 aColor;
layout(location = 3) in vec3 aSmooth;   // smoothed normal, for the outline hull
layout(location = 4) in float aJoint;
layout(location = 5) in vec4 iA;        // creep: x, z, yaw, row      static: x, z, yaw, y
layout(location = 6) in vec4 iB;        // creep: team, scale, flash, nextRow   static: team, scale, flash, pitch
uniform mat4 uViewProj;
uniform sampler2D uBones;               // RGBA32F, width = joints * 3, height = frames
uniform int uSkinned;
uniform float uOutline;                 // 0 = colour pass; > 0 = hull width as a fraction of distance
uniform vec3 uCamPos;
out vec3 vColor;
out vec3 vNormal;
out vec3 vWorld;
flat out vec2 vTeamFlash;

void main() {
    vec3 p = aPos, n = aNormal, s = aSmooth;
    float y = 0.0;
    if (uSkinned == 1) {
        int j = int(aJoint) * 3, r0 = int(iA.w), r1 = int(iB.w);
        float f = fract(iA.w);                                    // blend two baked frames: 6 texel fetches
        vec4 m0 = mix(texelFetch(uBones, ivec2(j, r0), 0), texelFetch(uBones, ivec2(j, r1), 0), f);
        vec4 m1 = mix(texelFetch(uBones, ivec2(j + 1, r0), 0), texelFetch(uBones, ivec2(j + 1, r1), 0), f);
        vec4 m2 = mix(texelFetch(uBones, ivec2(j + 2, r0), 0), texelFetch(uBones, ivec2(j + 2, r1), 0), f);
        vec4 q = vec4(aPos, 1.0);
        p = vec3(dot(m0, q), dot(m1, q), dot(m2, q));
        n = vec3(dot(m0.xyz, aNormal), dot(m1.xyz, aNormal), dot(m2.xyz, aNormal));
        s = vec3(dot(m0.xyz, aSmooth), dot(m1.xyz, aSmooth), dot(m2.xyz, aSmooth));
    } else {
        y = iA.w;
        float cp = cos(iB.w), sp = sin(iB.w);
        mat3 P = mat3(1.0, 0.0, 0.0, 0.0, cp, sp, 0.0, -sp, cp);
        p = P * p; n = P * n; s = P * s;
    }
    float cy = cos(iA.z), sy = sin(iA.z);
    mat3 R = mat3(cy, 0.0, -sy, 0.0, 1.0, 0.0, sy, 0.0, cy);
    vec3 w = R * (p * iB.y) + vec3(iA.x, y, iA.y);
    if (uOutline > 0.0) w += R * s * (uOutline * distance(uCamPos, w));
    vColor = aColor; vNormal = R * n; vWorld = w; vTeamFlash = iB.xz;
    gl_Position = uViewProj * vec4(w, 1.0);
}
