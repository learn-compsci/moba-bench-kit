package trial.gdx;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.BufferUtils;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import trial.scene.Assets;
import trial.scene.Props;
import trial.scene.Scene;

/**
 * Candidate A: the same scene through libGDX 1.14.2 (Mesh instancing, ShaderProgram, Texture, SpriteBatch text) with
 * LWJGL overridden to 3.4.3. Same GLSL files as the LWJGL prototype. Args: bench|run [WxH] [minimum|low|medium|high] [quick]
 * "minimum" is low plus the fallbacks for a weak GPU: 75% render scale, half the scenery, 500 particles, nearer LOD switches.
 * System properties (the bench kit sets them): trial.rowSeconds caps the wall time of each bench row, so a slow machine
 * finishes; trial.shots is the screenshot directory, or "none".
 */
public final class GdxMain extends ApplicationAdapter {
    static final int L = Assets.LODS, F = Scene.F;
    final String mode, quality; final int W, H, nomW, nomH; final boolean quick, minimum; final Path root; final int particleCap;
    Assets assets; Mesh[] charMesh, propMesh; Mesh blobQuad, ringQuad, partQuad, terrainQuad;
    ShaderProgram world, terrain, ring, particle; Texture texTerrain, texFlow; int texBones, fbo, fboResolve, query;
    SpriteBatch batch; BitmapFont font; final Matrix4 viewProj = new Matrix4(), ortho = new Matrix4();
    float[] snapCreeps, snapProj, snapProps, outCreeps, outProj, outProps, parts, rings; int[] propKindOf, kindTmp; byte[] tmpB = new byte[0];
    int[] creepStart, creepCount, propStart, propCount, projStart = new int[L], projCount = new int[L]; int propTotal, ringCount;
    FloatBuffer snapCreepsBuf, snapProjBuf, partBuf, ringBuf;
    final float[] eye = new float[3]; int visibleCreeps; long tris; float lod0, lod1; int outlineLods, samples; String hud = "";
    final long capNs = (long) (Double.parseDouble(System.getProperty("trial.rowSeconds", "0")) * 1e9); long rowStart;
    Scene scene; float dist = 24; int benchStep = -1, frame; long[][] t; int[] counts = {1000, 2500, 5000, 10000}; String[] views = {"DOTA zoom (24)", "pulled back (45)", "all in view"};

    GdxMain(String[] a) {
        mode = a.length > 0 ? a[0] : "run"; String[] p = (a.length > 1 ? a[1] : "1920x1080").split("x"); nomW = Integer.parseInt(p[0]); nomH = Integer.parseInt(p[1]);
        quality = a.length > 2 ? a[2] : "medium"; quick = a.length > 3; root = Path.of(System.getProperty("trial.root", "."));
        minimum = quality.equals("minimum"); W = minimum ? Math.round(nomW * 0.75f) : nomW; H = minimum ? Math.round(nomH * 0.75f) : nomH; particleCap = minimum ? 500 : Integer.MAX_VALUE;
        samples = minimum || quality.equals("low") ? 0 : quality.equals("medium") ? 2 : 4;
        if (minimum) { outlineLods = 0; lod0 = 16; lod1 = 30; } else if (quality.equals("low")) { outlineLods = 0; lod0 = 22; lod1 = 42; } else if (quality.equals("medium")) { outlineLods = 1; lod0 = 34; lod1 = 62; } else { outlineLods = 3; lod0 = 55; lod1 = 100; }
    }

    public static void main(String[] a) {
        GdxMain app = new GdxMain(a);
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setTitle("MOBA engine trial: libGDX"); c.setWindowedMode(1280, 720);
        c.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 3, 3);
        c.disableAudio(true);
        boolean bench = app.mode.equals("bench");
        c.useVsync(!bench); c.setForegroundFPS(0); c.setInitialVisible(!bench);
        new Lwjgl3Application(app, c);
    }

    static VertexAttribute va(int n, String name) { return new VertexAttribute(Usage.Generic, n, name); }

    Mesh mesh(Assets.Mesh m, int maxInstances) {
        Mesh g = new Mesh(true, m.vertexCount(), m.indices().length, va(3, "aPos"), va(3, "aNormal"), va(3, "aColor"), va(3, "aSmooth"), va(1, "aJoint"));
        g.setVertices(m.vertices()); short[] idx = new short[m.indices().length];
        for (int i = 0; i < idx.length; i++) idx[i] = (short) m.indices()[i];
        g.setIndices(idx); g.enableInstancedRendering(false, maxInstances, va(4, "iA"), va(4, "iB")); return g;
    }
    Mesh quad(float lo, int maxInstances) {
        Mesh g = new Mesh(true, 4, 0, va(2, "aCorner")); g.setVertices(new float[] {lo, lo, 1, lo, lo, 1, 1, 1});
        if (maxInstances > 0) g.enableInstancedRendering(false, maxInstances, va(4, "iA"), va(4, "iB")); return g;
    }
    ShaderProgram shader(String name) throws Exception {
        Path d = root.resolve("common/shaders"); String v = "#version 330 core\n";
        ShaderProgram p = new ShaderProgram(v + Files.readString(d.resolve(name + ".vert")), v + Files.readString(d.resolve(name + ".frag")));
        if (!p.isCompiled()) throw new IllegalStateException(name + ": " + p.getLog()); return p;
    }

    @Override public void create() {
        try { init(); } catch (Exception e) { throw new RuntimeException(e); }
    }
    void init() throws Exception {
        GL30 gl = Gdx.gl30; ShaderProgram.pedantic = false;
        System.out.printf("libGDX %s | GL %s | %s | java %s%n", com.badlogic.gdx.Version.VERSION, gl.glGetString(GL20.GL_VERSION), gl.glGetString(GL20.GL_RENDERER), Runtime.version());
        assets = Assets.load(root.resolve("assets/baked"));
        int maxC = 10000, maxP = 5000, maxQ = 2000;
        charMesh = new Mesh[assets.characters.size()]; for (int i = 0; i < charMesh.length; i++) charMesh[i] = mesh(assets.characters.get(i), maxC);
        List<Props.Batch> props = Props.scatter(assets, 42); int total = 0; for (Props.Batch b : props) total += b.instances().length;
        snapProps = new float[total]; propTotal = total / F; propKindOf = new int[propTotal]; int po = 0; int[] perKind = new int[assets.propKinds];
        for (Props.Batch b : props) { System.arraycopy(b.instances(), 0, snapProps, po, b.instances().length); Arrays.fill(propKindOf, po / F, po / F + b.count(), b.mesh()); po += b.instances().length; perKind[b.mesh()] = b.count(); }
        if (minimum) {                                                       // draw every other scenery prop
            int kept = 0;
            for (int i = 0; i < propTotal; i += 2, kept++) { System.arraycopy(snapProps, i * F, snapProps, kept * F, F); propKindOf[kept] = propKindOf[i]; }
            propTotal = kept;
        }
        int arrow = assets.prop("weapon-arrow"); perKind[arrow] = maxP;
        propMesh = new Mesh[assets.props.size()]; for (int i = 0; i < propMesh.length; i++) if (perKind[i / L] > 0) propMesh[i] = mesh(assets.props.get(i), perKind[i / L]);
        blobQuad = quad(-1, maxC); ringQuad = quad(-1, Scene.MAX_RINGS); partQuad = quad(-1, maxQ); terrainQuad = quad(0, 0);
        world = shader("world"); terrain = shader("terrain"); ring = shader("ring"); particle = shader("particle");
        snapCreeps = new float[maxC * F]; snapProj = new float[maxP * F]; outCreeps = new float[maxC * F]; outProj = new float[maxP * F]; outProps = new float[total]; parts = new float[maxQ * F]; rings = new float[Scene.MAX_RINGS * F];
        snapCreepsBuf = FloatBuffer.wrap(snapCreeps); snapProjBuf = FloatBuffer.wrap(snapProj); partBuf = FloatBuffer.wrap(parts); ringBuf = FloatBuffer.wrap(rings); kindTmp = new int[maxC];
        creepStart = new int[assets.types * L]; creepCount = new int[assets.types * L]; propStart = new int[assets.propKinds * L]; propCount = new int[assets.propKinds * L];

        texBones = gl.glGenTexture(); gl.glBindTexture(GL20.GL_TEXTURE_2D, texBones);
        FloatBuffer bt = BufferUtils.newFloatBuffer(assets.boneTable.length); bt.put(assets.boneTable).flip();
        gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, assets.joints * 3, assets.rows, 0, GL20.GL_RGBA, GL20.GL_FLOAT, bt);
        gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_NEAREST); gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_NEAREST);
        int n = (int) Scene.MAP; Pixmap pt = new Pixmap(n, n, Pixmap.Format.RGBA8888), pf = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) { pt.drawPixel(x, z, Integer.reverseBytes(Scene.terrain(x, z))); pf.drawPixel(x, z, Integer.reverseBytes(Scene.flow(x, z) | 0xFF000000)); }
        texTerrain = new Texture(pt, true); texTerrain.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        texFlow = new Texture(pf); texFlow.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);

        fbo = gl.glGenFramebuffer(); gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo);
        int rc = gl.glGenRenderbuffer(), rd = gl.glGenRenderbuffer();
        gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, rc); gl.glRenderbufferStorageMultisample(GL20.GL_RENDERBUFFER, samples, GL30.GL_RGBA8, W, H);
        gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, rd); gl.glRenderbufferStorageMultisample(GL20.GL_RENDERBUFFER, samples, GL30.GL_DEPTH_COMPONENT24, W, H);
        gl.glFramebufferRenderbuffer(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_RENDERBUFFER, rc); gl.glFramebufferRenderbuffer(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_RENDERBUFFER, rd);
        fboResolve = gl.glGenFramebuffer(); gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fboResolve);
        int rr = gl.glGenRenderbuffer(); gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, rr); gl.glRenderbufferStorage(GL20.GL_RENDERBUFFER, GL30.GL_RGBA8, W, H);
        gl.glFramebufferRenderbuffer(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_RENDERBUFFER, rr);
        gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
        query = org.lwjgl.opengl.GL33C.glGenQueries();

        // libGDX's built-in 2D shader is GLSL 1.x; these defines let it compile in a 3.3 core context
        ShaderProgram.prependVertexCode = "#version 330 core\n#define attribute in\n#define varying out\n";
        ShaderProgram.prependFragmentCode = "#version 330 core\n#define varying in\n#define texture2D texture\n#define gl_FragColor fragColor\nout vec4 fragColor;\n";
        batch = new SpriteBatch(); font = new BitmapFont(); font.getData().setScale(2f);
        ShaderProgram.prependVertexCode = ""; ShaderProgram.prependFragmentCode = "";
        ortho.setToOrtho2D(0, 0, W, H);
        scene = new Scene(assets, mode.equals("bench") ? counts[0] : 5000, maxP, maxQ, 0.9f, 9);
        if (mode.equals("bench")) {
            System.out.printf("%n%dx%d, preset %s (MSAA %d%s), libGDX; medians over %s frames%n%n| view | creeps | creeps on screen | triangles | snapshot fill ms | cull + LOD ms | upload + draw submit ms | GPU ms | whole frame ms | p99 ms |%s%n|---|---|---|---|---|---|---|---|---|---|%s%n", nomW, nomH, quality, samples, minimum ? String.format(", drawn at %dx%d, half the scenery, %d particles", W, H, particleCap) : "",
                (quick ? "60" : "600") + (capNs > 0 ? String.format(" (fewer if a row passes %.1f s; see the frames column)", capNs / 1e9) : ""), capNs > 0 ? " frames |" : "", capNs > 0 ? "---|" : "");
            benchStep = 0; frame = -200; t = new long[5][quick ? 60 : 600]; rowStart = System.nanoTime();
        }
    }

    void camera(float tx, float tz, float d) {
        double p = Math.toRadians(55); eye[0] = tx - (float) (d * Math.cos(p)); eye[1] = (float) (d * Math.sin(p)); eye[2] = tz;
        float[] f = {(float) Math.cos(p), (float) -Math.sin(p), 0}, r = {0, 0, 1}, u = {(float) Math.sin(p), (float) Math.cos(p), 0};
        float[] view = {r[0], u[0], -f[0], 0, r[1], u[1], -f[1], 0, r[2], u[2], -f[2], 0, -(r[2] * eye[2]), -(u[0] * eye[0] + u[1] * eye[1]), f[0] * eye[0] + f[1] * eye[1], 1};
        float near = Math.max(0.5f, d * 0.05f), far = d * 6 + 200, tt = (float) (1 / Math.tan(Math.toRadians(35) / 2));
        float[] proj = {tt * H / W, 0, 0, 0, 0, tt, 0, 0, 0, 0, (far + near) / (near - far), -1, 0, 0, 2 * far * near / (near - far), 0};
        float[] m = viewProj.val;
        for (int c = 0; c < 4; c++) for (int rr = 0; rr < 4; rr++) { float s = 0; for (int k = 0; k < 4; k++) s += proj[k * 4 + rr] * view[c * 4 + k]; m[c * 4 + rr] = s; }
    }

    int bucket(float[] src, int n, int[] kind, float radius, float yMid, float[] dst, int[] start, int[] count) {
        if (tmpB.length < n) tmpB = new byte[n];
        byte[] b = tmpB; float[] m = viewProj.val; Arrays.fill(count, 0);
        for (int i = 0, o = 0; i < n; i++, o += F) {
            float x = src[o], z = src[o + 1], sc = src[o + 5], y = yMid * sc;
            float cw = m[3] * x + m[7] * y + m[11] * z + m[15], cx = m[0] * x + m[4] * y + m[8] * z + m[12], cy = m[1] * x + m[5] * y + m[9] * z + m[13], mg = radius * sc * 2.2f;
            if (cw < -mg || Math.abs(cx) > cw + mg || Math.abs(cy) > cw + mg * 1.6f) { b[i] = -1; continue; }
            float d = cw / sc; byte lod = (byte) (d < lod0 ? 0 : d < lod1 ? 1 : 2); b[i] = lod; count[(kind == null ? 0 : kind[i]) * L + lod]++;
        }
        int total = 0; for (int k = 0; k < count.length; k++) { start[k] = total; total += count[k]; }
        int[] next = start.clone();
        for (int i = 0, o = 0; i < n; i++, o += F) { if (b[i] < 0) continue; int k = (kind == null ? 0 : kind[i]) * L + b[i]; System.arraycopy(src, o, dst, next[k]++ * F, F); }
        return total;
    }

    long drawBuckets(Mesh[] meshes, int base, float[] data, int[] start, int[] count, int lods) {
        long tr = 0;
        for (int k = 0; k < count.length; k++) {
            if (count[k] == 0 || k % L >= lods) continue;
            Mesh m = meshes[base + k]; m.setInstanceData(data, start[k] * F, count[k] * F); m.render(world, GL20.GL_TRIANGLES); tr += (long) m.getNumIndices() / 3 * count[k];
        }
        return tr;
    }

    void drawScene(boolean timeGpu) {
        GL30 gl = Gdx.gl30;
        if (timeGpu) org.lwjgl.opengl.GL33C.glBeginQuery(org.lwjgl.opengl.GL33C.GL_TIME_ELAPSED, query);
        gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo); gl.glViewport(0, 0, W, H); gl.glClearColor(0.05f, 0.07f, 0.10f, 1); gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        gl.glEnable(GL20.GL_DEPTH_TEST); gl.glDepthMask(true); gl.glDisable(GL20.GL_BLEND); gl.glDisable(GL20.GL_CULL_FACE);
        terrain.bind(); terrain.setUniformMatrix("uViewProj", viewProj); terrain.setUniformf("uMap", Scene.MAP); terrain.setUniformf("uTime", scene.time); terrain.setUniformf("uFlow", 0f);
        texFlow.bind(1); terrain.setUniformi("uFlowTex", 1); texTerrain.bind(0); terrain.setUniformi("uTerrain", 0);
        terrainQuad.render(terrain, GL20.GL_TRIANGLE_STRIP);
        gl.glEnable(GL20.GL_BLEND); gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); gl.glDepthMask(false);
        ring.bind(); ring.setUniformMatrix("uViewProj", viewProj);
        ring.setUniformi("uBlob", 1); blobQuad.setInstanceData(outCreeps, 0, visibleCreeps * F); blobQuad.render(ring, GL20.GL_TRIANGLE_STRIP);
        ring.setUniformi("uBlob", 0); ringQuad.setInstanceData(rings, 0, ringCount * F); ringQuad.render(ring, GL20.GL_TRIANGLE_STRIP);
        gl.glDisable(GL20.GL_BLEND); gl.glDepthMask(true);
        long tr = 2 + 2L * (visibleCreeps + ringCount);
        world.bind(); world.setUniformMatrix("uViewProj", viewProj); world.setUniformf("uLightDir", -0.50f, 0.74f, -0.45f); world.setUniformf("uCamPos", eye[0], eye[1], eye[2]);
        gl.glActiveTexture(GL20.GL_TEXTURE0); gl.glBindTexture(GL20.GL_TEXTURE_2D, texBones); world.setUniformi("uBones", 0);
        for (int pass = 0; pass < (outlineLods > 0 ? 2 : 1); pass++) {
            if (pass == 1) { gl.glEnable(GL20.GL_CULL_FACE); gl.glCullFace(GL20.GL_FRONT); }
            int lods = pass == 0 ? L : outlineLods;
            world.setUniformf("uOutline", pass == 0 ? 0f : 0.0016f); world.setUniformi("uSkinned", 0);
            tr += drawBuckets(propMesh, 0, outProps, propStart, propCount, lods);
            if (pass == 0) tr += drawBuckets(propMesh, assets.prop("weapon-arrow") * L, outProj, projStart, projCount, L);
            world.setUniformi("uSkinned", 1);
            tr += drawBuckets(charMesh, 0, outCreeps, creepStart, creepCount, lods);
        }
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glEnable(GL20.GL_BLEND); gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE); gl.glDepthMask(false);
        particle.bind(); particle.setUniformMatrix("uViewProj", viewProj); particle.setUniformf("uRight", 0f, 0f, 1f); particle.setUniformf("uUp", (float) Math.sin(Math.toRadians(55)), (float) Math.cos(Math.toRadians(55)), 0f);
        int drawnParts = Math.min(scene.particles, particleCap); partQuad.setInstanceData(parts, 0, drawnParts * F); partQuad.render(particle, GL20.GL_TRIANGLE_STRIP);
        gl.glDepthMask(true); gl.glDisable(GL20.GL_DEPTH_TEST);
        tris = tr + 2L * drawnParts;
        gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setProjectionMatrix(ortho); batch.begin(); font.draw(batch, hud, 20, H - 20); batch.end();   // text through libGDX's own 2D path
        gl.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo); gl.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fboResolve);
        gl.glBlitFramebuffer(0, 0, W, H, 0, 0, W, H, GL20.GL_COLOR_BUFFER_BIT, GL20.GL_NEAREST);
        if (timeGpu) org.lwjgl.opengl.GL33C.glEndQuery(org.lwjgl.opengl.GL33C.GL_TIME_ELAPSED);
    }

    float fit() { float w = scene.armyWidth(), d = 2 * scene.armyDepth() + 4; return (float) Math.max(22, Math.sqrt(w * w + d * d) * 0.95); }

    @Override public void render() {
        boolean bench = benchStep >= 0;
        if (bench) { int v = benchStep % 3; dist = v == 0 ? 24 : v == 1 ? 45 : fit(); scene.update(1 / 60f); }
        else {
            float dt = Gdx.graphics.getDeltaTime(); scene.update(Math.min(dt, 0.05f));
            if (Gdx.input.isKeyPressed(com.badlogic.gdx.Input.Keys.Z)) dist *= 1 - dt; if (Gdx.input.isKeyPressed(com.badlogic.gdx.Input.Keys.X)) dist *= 1 + dt;
            if (Gdx.input.isKeyPressed(com.badlogic.gdx.Input.Keys.ESCAPE)) Gdx.app.exit();
        }
        camera(scene.cx, scene.cz, dist);
        long t0 = System.nanoTime();
        snapCreepsBuf.clear(); scene.writeCreeps(snapCreepsBuf); snapProjBuf.clear(); scene.writeProjectiles(snapProjBuf); partBuf.clear(); scene.writeParticles(partBuf); ringBuf.clear(); ringCount = scene.writeRings(ringBuf);
        long t1 = System.nanoTime();
        for (int ty = 0; ty < scene.types; ty++) Arrays.fill(kindTmp, scene.typeStart[ty], scene.typeStart[ty] + scene.typeCount[ty], ty);
        visibleCreeps = bucket(snapCreeps, scene.creeps, kindTmp, 0.7f, 0.4f, outCreeps, creepStart, creepCount);
        bucket(snapProps, propTotal, propKindOf, 2.2f, 1.0f, outProps, propStart, propCount);
        bucket(snapProj, scene.projectiles, null, 0.5f, 1.0f, outProj, projStart, projCount);
        long t2 = System.nanoTime();
        drawScene(bench);
        long t3 = System.nanoTime();
        if (bench) {
            Gdx.gl.glFinish(); long t4 = System.nanoTime();
            if (frame >= 0) { t[0][frame] = t1 - t0; t[1][frame] = t2 - t1; t[2][frame] = t3 - t2; t[3][frame] = org.lwjgl.opengl.GL33C.glGetQueryObjecti64(query, org.lwjgl.opengl.GL33C.GL_QUERY_RESULT); t[4][frame] = t4 - t0; }
            hud = String.format("libGDX  %d creeps, %d on screen  %.2fM triangles", scene.creeps, visibleCreeps, tris / 1e6);
            ++frame; long sinceRow = System.nanoTime() - rowStart;
            if (capNs > 0 && frame < 0 && sinceRow > capNs / 4) frame = 0;                       // slow machine: cut the warm-up short
            if (frame == t[0].length || (capNs > 0 && frame >= 30 && sinceRow > capNs)) {         // ... and the row
                int n = frame; long[] s = Arrays.copyOf(t[4], n); Arrays.sort(s);
                System.out.printf("| %s | %d | %d | %.2fM | %.3f | %.3f | %.3f | %.2f | %.2f | %.2f |%s%n", views[benchStep % 3], scene.creeps, visibleCreeps, tris / 1e6, med(t[0], n), med(t[1], n), med(t[2], n), med(t[3], n), med(t[4], n), s[(int) (n * 0.99)] / 1e6, capNs > 0 ? " " + n + " |" : "");
                rowStart = System.nanoTime();
                if (benchStep % 3 != 1) shot(root.resolve("results/shots/gdx-" + scene.creeps + (benchStep % 3 == 0 ? "-dota-" : "-fit-") + nomW + "x" + nomH + "-" + quality + ".png"));
                benchStep++; frame = -200;
                if (benchStep == counts.length * 3) { Gdx.app.exit(); return; }
                if (benchStep % 3 == 0) scene = new Scene(assets, counts[benchStep / 3], 5000, 2000, 0.9f, 9);
            }
        } else {
            hud = String.format("libGDX  %d creeps, %d on screen  %.2fM triangles  %d fps   Z/X zoom", scene.creeps, visibleCreeps, tris / 1e6, Gdx.graphics.getFramesPerSecond());
            GL30 gl = Gdx.gl30; gl.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fboResolve); gl.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, 0);
            gl.glBlitFramebuffer(0, 0, W, H, 0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(), GL20.GL_COLOR_BUFFER_BIT, GL20.GL_LINEAR);
        }
    }
    static double med(long[] a, int n) { long[] s = Arrays.copyOf(a, n); Arrays.sort(s); return s[n / 2] / 1e6; }

    void shot(Path png) {
        String dir = System.getProperty("trial.shots");
        if (dir != null) { if (dir.equals("none")) return; png = Path.of(dir).resolve(png.getFileName()); }
        Gdx.gl30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fboResolve);
        Pixmap p = new Pixmap(W, H, Pixmap.Format.RGBA8888); ByteBuffer px = p.getPixels(); Gdx.gl.glPixelStorei(GL20.GL_PACK_ALIGNMENT, 1);
        Gdx.gl.glReadPixels(0, 0, W, H, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, px);
        PixmapIO.writePNG(new com.badlogic.gdx.files.FileHandle(png.toFile()), p, 6, true); p.dispose();
    }
}
