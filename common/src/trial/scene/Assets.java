package trial.scene;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Reads the baker's output (pipeline/bake.py). Engine-agnostic: plain arrays. */
public final class Assets {
    public static final int VERTEX_FLOATS = 13; // pos3 normal3 colour3 smoothNormal3 joint1

    public record Clip(String name, int start, int frames, float fps, boolean loop) {}
    public record Mesh(String name, float[] vertices, int[] indices) {
        public int vertexCount() { return vertices.length / VERTEX_FLOATS; }
        public int triangles() { return indices.length / 3; }
    }

    public final List<Clip> clips = new ArrayList<>();
    public final List<Mesh> characters = new ArrayList<>();
    public final List<Mesh> props = new ArrayList<>();
    public static final int LODS = 3;
    /** Character types and prop kinds; `characters` and `props` hold LODS meshes for each, in order (index * LODS + lod). */
    public int types, propKinds;
    public int joints, rows;
    /** rows x joints x 12 floats: a 3x4 row-major matrix per joint per frame. */
    public float[] boneTable;

    public static Assets load(Path dir) throws IOException {
        Assets a = new Assets();
        ByteBuffer b = map(dir.resolve("crowd.bin"));
        magic(b, "MOBC"); b.getInt(); int nc = b.getInt() * b.getInt(); a.types = nc / LODS; a.joints = b.getInt(); a.rows = b.getInt(); int ncl = b.getInt();
        for (int i = 0; i < ncl; i++) a.clips.add(new Clip(name(b), b.getInt(), b.getInt(), b.getFloat(), b.getInt() != 0));
        a.boneTable = new float[a.rows * a.joints * 12]; b.asFloatBuffer().get(a.boneTable); b.position(b.position() + a.boneTable.length * 4);
        for (int i = 0; i < nc; i++) a.characters.add(mesh(b));
        b = map(dir.resolve("props.bin"));
        magic(b, "MOBS"); b.getInt(); int np = b.getInt() * b.getInt(); a.propKinds = np / LODS;
        for (int i = 0; i < np; i++) a.props.add(mesh(b));
        return a;
    }

    public Clip clip(String name) { for (Clip c : clips) if (c.name().equals(name)) return c; throw new IllegalArgumentException(name); }
    public int prop(String name) { for (int i = 0; i < propKinds; i++) if (props.get(i * LODS).name().equals(name)) return i; throw new IllegalArgumentException(name); }

    private static ByteBuffer map(Path p) throws IOException {
        try (FileChannel ch = FileChannel.open(p)) { return ch.map(FileChannel.MapMode.READ_ONLY, 0, ch.size()).order(ByteOrder.LITTLE_ENDIAN); }
    }
    private static void magic(ByteBuffer b, String m) { byte[] x = new byte[4]; b.get(x); if (!new String(x).equals(m)) throw new IllegalStateException("bad magic"); }
    private static String name(ByteBuffer b) { byte[] x = new byte[32]; b.get(x); int n = 0; while (n < 32 && x[n] != 0) n++; return new String(x, 0, n); }
    private static Mesh mesh(ByteBuffer b) {
        String n = name(b); int nv = b.getInt(), ni = b.getInt();
        float[] v = new float[nv * VERTEX_FLOATS]; b.asFloatBuffer().get(v); b.position(b.position() + v.length * 4);
        int[] idx = new int[ni]; b.asIntBuffer().get(idx); b.position(b.position() + ni * 4);
        return new Mesh(n, v, idx);
    }
}
