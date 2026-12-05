package trial.scene;

import java.nio.FloatBuffer;
import java.util.SplittableRandom;
import trial.scene.Assets.Clip;

/**
 * A stand-in simulation for renderer measurements: two armies meeting on the lane, ranged creeps firing arcing
 * projectiles, impact particles, rings. Pure Java, no engine types. It writes one snapshot per frame straight into
 * float buffers in the renderers' instance layout: that write is "the per-frame handoff" of docs/02.
 *
 * Instance layouts (8 floats each):
 *   creep      x, z, yaw, row | team, scale, flash, nextRow      (row/nextRow index the bone table; fract(row) blends)
 *   static     x, z, yaw, y   | team, scale, flash, pitch        (projectiles, props)
 *   ring       x, z, radius, kind | r, g, b, phase               (kind 0 blob shadow, 1 ring, 2 shockwave, 3 frost)
 *   particle   x, y, z, size  | r, g, b, a
 */
public final class Scene {
    public static final int F = 8;
    public static final float MAP = 256f;
    public final int creeps, projectiles, particles, types;
    public final int[] typeStart, typeCount;
    public float cx = MAP / 2, cz = MAP / 2;      // where the armies meet
    public float time;

    private final float[] col, rowOff, jitterX, jitterZ, phase; private final byte[] team; private final int[] order;
    private final float[] pFrom, pSpan, pSide, pT0, pDur; private final float[] qSeed;
    private final Clip idle, walk, attack, shoot, die;
    private final float spacing, depth; private final int cols;
    private static final float D = 0.70710678f;   // lane direction (D, D); across the lane (D, -D)

    public Scene(Assets a, int creeps, int projectiles, int particles, float spacing, long seed) {
        this.creeps = creeps; this.projectiles = projectiles; this.particles = particles; this.spacing = spacing; types = a.types;
        idle = a.clip("idle"); walk = a.clip("walk"); attack = a.clip("attack-melee-right"); shoot = a.clip("holding-right-shoot"); die = a.clip("die");
        SplittableRandom r = new SplittableRandom(seed);
        int perArmy = (creeps + 1) / 2; cols = Math.max(1, (int) Math.ceil(Math.sqrt(perArmy * 2.2))); int rows = (perArmy + cols - 1) / cols; depth = rows * spacing;
        col = new float[creeps]; rowOff = new float[creeps]; jitterX = new float[creeps]; jitterZ = new float[creeps]; phase = new float[creeps]; team = new byte[creeps];
        byte[] type = new byte[creeps]; typeStart = new int[types]; typeCount = new int[types];
        for (int i = 0; i < creeps; i++) {
            int k = i / 2; team[i] = (byte) (1 + (i & 1));
            col[i] = (k % cols - (cols - 1) / 2f) * spacing; rowOff[i] = (k / cols) * spacing;
            jitterX[i] = (float) (r.nextDouble() - 0.5) * spacing * 0.5f; jitterZ[i] = (float) (r.nextDouble() - 0.5) * spacing * 0.5f; phase[i] = (float) r.nextDouble() * 10;
            type[i] = (byte) (team[i] == 1 ? (k % 7 == 0 ? 1 : k % 3 == 0 ? 4 : 0) : (k % 7 == 0 ? 3 : k % 3 == 0 ? 5 : 2)); // knights/raiders/soldiers v zombies/robots/aliens
            typeCount[type[i] % types]++;
        }
        order = new int[creeps]; int[] next = new int[types];
        for (int t = 1; t < types; t++) typeStart[t] = typeStart[t - 1] + typeCount[t - 1];
        System.arraycopy(typeStart, 0, next, 0, types);
        for (int i = 0; i < creeps; i++) order[next[type[i] % types]++] = i;
        pFrom = new float[projectiles]; pSpan = new float[projectiles]; pSide = new float[projectiles]; pT0 = new float[projectiles]; pDur = new float[projectiles];
        for (int i = 0; i < projectiles; i++) {
            pFrom[i] = 2 + (float) r.nextDouble() * Math.max(4, depth * 0.6f); pSpan[i] = pFrom[i] + 1 + (float) r.nextDouble() * 3;
            pSide[i] = (float) (r.nextDouble() - 0.5) * cols * spacing; pT0[i] = (float) r.nextDouble() * 3; pDur[i] = 0.6f + (float) r.nextDouble() * 0.8f;
        }
        qSeed = new float[particles * 3];
        for (int i = 0; i < qSeed.length; i++) qSeed[i] = (float) r.nextDouble();
    }

    public float armyWidth() { return cols * spacing; }
    public float armyDepth() { return depth; }

    public void update(float dt) { time += dt; }

    private static float row(Clip c, float t) { float f = t * c.fps(); return c.loop() ? c.start() + f % c.frames() : c.start() + Math.min(f, c.frames() - 1); }
    private static float next(Clip c, float row) { int f = (int) row - c.start() + 1; return c.start() + (c.loop() ? f % c.frames() : Math.min(f, c.frames() - 1)); }

    /** Creeps, grouped by character type (typeStart/typeCount give each type's range). */
    public void writeCreeps(FloatBuffer out) {
        final float t = time, gap = 0.9f, march = 1.2f;
        for (int n = 0; n < creeps; n++) {
            int i = order[n]; boolean red = team[i] == 1; float sgn = red ? -1 : 1;
            float along = (rowOff[i] - t * march) % depth; if (along < 0) along += depth;
            Clip c; float ct = t + phase[i]; float flash = 0;
            if (along < spacing * 2.5f) { c = attack; flash = (ct * 2.4f) % 1f < 0.12f ? 1 : 0; }
            else if ((i % 11) == 3 && along < spacing * 12) c = shoot;
            else if ((i % 41) == 7) { c = die; ct = ct % 1.5f; }
            else if ((i % 13) == 5) c = idle;
            else c = walk;
            float a = (gap + along) * sgn, ac = col[i];
            float x = cx + a * D + ac * D + jitterX[i], z = cz + a * D - ac * D + jitterZ[i];
            float r0 = row(c, ct);
            out.put(x).put(z).put(red ? 0.7853982f : -2.3561945f).put(r0).put(team[i]).put(i == 0 ? 2.0f : 1f).put(flash).put(next(c, r0));
        }
    }

    /** Arrows in flight: x, z, yaw, y | team, scale, flash, pitch. */
    public void writeProjectiles(FloatBuffer out) {
        for (int i = 0; i < projectiles; i++) {
            boolean red = (i & 1) == 0; float sgn = red ? -1 : 1;
            float u = ((time + pT0[i]) % pDur[i]) / pDur[i];
            float a = sgn * (pFrom[i] - u * (pFrom[i] + pSpan[i])), h = 0.6f + 4 * u * (1 - u) * (1.2f + pSpan[i] * 0.15f);
            float slope = 4 * (1 - 2 * u) * (1.2f + pSpan[i] * 0.15f) / (pFrom[i] + pSpan[i]);
            out.put(cx + a * D + pSide[i] * D).put(cz + a * D - pSide[i] * D).put(red ? 0.7853982f : -2.3561945f).put(h).put(0).put(1.1f).put(0).put((float) -Math.atan(slope));
        }
    }

    public void writeParticles(FloatBuffer out) {
        float w = armyWidth();
        for (int i = 0; i < particles; i++) {
            float life = (time * (0.6f + qSeed[i * 3]) + qSeed[i * 3 + 1] * 7) % 1f, side = (qSeed[i * 3 + 2] - 0.5f) * w, a = (qSeed[i * 3 + 1] - 0.5f) * 5;
            boolean frost = (i & 3) == 0;
            out.put(cx + a * D + side * D).put(0.3f + life * 1.8f).put(cz + a * D - side * D).put(0.10f + 0.25f * (1 - life));
            if (frost) out.put(0.5f).put(0.8f).put(1f); else out.put(1f).put(0.75f).put(0.3f);
            out.put(1 - life);
        }
    }

    /** Blob shadows for every creep are written by the renderer from the creep buffer; these are the gameplay rings. */
    public int writeRings(FloatBuffer out) {
        int n = 0; float w = armyWidth() * 0.35f;
        float hx = cx - (0.9f + ((0 - time * 1.2f) % depth + depth) % depth) * D + col[0] * D + jitterX[0], hz = cz - (0.9f + ((0 - time * 1.2f) % depth + depth) % depth) * D - col[0] * D + jitterZ[0];
        out.put(hx).put(hz).put(0.9f).put(1).put(0.3f).put(1f).put(0.4f).put(0); n++;                           // selection ring on the hero
        float ph = (time * 0.5f) % 1f;
        out.put(cx + w * D).put(cz - w * D).put(1 + ph * 7).put(2).put(1f).put(0.6f).put(0.2f).put(ph); n++;       // shockwave
        float ph2 = (time * 0.25f + 0.4f) % 1f;
        out.put(cx - w * D).put(cz + w * D).put(6f).put(3).put(0.55f).put(0.85f).put(1f).put(ph2); n++;            // frost nova
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) {                                            // tower range rings
            float a = s * (depth + 6 + k * 14);
            out.put(cx + a * D + 7 * D).put(cz + a * D - 7 * D).put(7f).put(1).put(s < 0 ? 1f : 0.3f).put(0.35f).put(s < 0 ? 0.3f : 1f).put(0); n++;
        }
        return n;
    }
    public static final int MAX_RINGS = 16;

    // ---- terrain: one colour per map cell, and a made-up flow field for the debug overlay ----
    public static int terrain(int x, int z) {
        int h = (x * 73856093) ^ (z * 19349663); h ^= h >>> 13; float n = ((h & 255) / 255f - 0.5f) * 0.06f;
        float r, g, b;
        if (Math.abs(x + z - 255) < 5) { r = 0.22f; g = 0.50f; b = 0.72f; }                 // river
        else if (Math.abs(x - z) < 7) { r = 0.72f; g = 0.62f; b = 0.42f; }                  // lane
        else if (Math.abs(x - z) > 26) { r = 0.20f; g = 0.42f; b = 0.20f; }                 // jungle floor
        else { r = 0.36f; g = 0.58f; b = 0.27f; }                                           // grass
        return 0xFF000000 | ((int) ((b + n) * 255) << 16) | ((int) ((g + n) * 255) << 8) | (int) ((r + n) * 255);
    }
    /** Direction each cell would send a creep, packed as two bytes (x, z) in 0..255. */
    public static int flow(int x, int z) {
        float dx = 1, dz = 1, off = (x - z) * 0.08f; dx -= off; dz += off;
        float l = (float) Math.sqrt(dx * dx + dz * dz);
        return ((int) ((dz / l * 0.5f + 0.5f) * 255) << 8) | (int) ((dx / l * 0.5f + 0.5f) * 255);
    }
}
