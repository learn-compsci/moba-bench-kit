package trial.scene;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Dumps one frame of the stand-in scene (and the scenery) so a non-Java renderer can draw exactly the same thing. */
public final class Export {
    public static void main(String[] a) throws IOException {
        Path root = Path.of(a[0]), out = Path.of(a[1]); Files.createDirectories(out);
        Assets as = Assets.load(root.resolve("assets/baked"));
        for (int n : new int[] {1000, 2500, 5000, 10000}) {
            Scene s = new Scene(as, n, 5000, 2000, 0.9f, 9); s.update(3.21f);
            float[] c = new float[n * Scene.F], p = new float[5000 * Scene.F];
            s.writeCreeps(FloatBuffer.wrap(c)); s.writeProjectiles(FloatBuffer.wrap(p));
            ByteBuffer b = ByteBuffer.allocate(64 + (c.length + p.length) * 4).order(ByteOrder.LITTLE_ENDIAN);
            b.putFloat(s.armyWidth()).putFloat(s.armyDepth()).putInt(s.types); for (int t = 0; t < s.types; t++) b.putInt(s.typeCount[t]);
            for (float f : c) b.putFloat(f);
            b.putInt(5000); for (float f : p) b.putFloat(f);
            Files.write(out.resolve("scene-" + n + ".bin"), java.util.Arrays.copyOf(b.array(), b.position()));
        }
        var props = Props.scatter(as, 42); int total = 0; for (var pb : props) total += pb.instances().length;
        ByteBuffer b = ByteBuffer.allocate(8 + props.size() * 8 + total * 4).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(props.size());
        for (var pb : props) { b.putInt(pb.mesh()).putInt(pb.count()); for (float f : pb.instances()) b.putFloat(f); }
        Files.write(out.resolve("scenery.bin"), b.array());
        ByteBuffer t = ByteBuffer.allocate(256 * 256 * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int z = 0; z < 256; z++) for (int x = 0; x < 256; x++) t.putInt(Scene.terrain(x, z));
        Files.write(out.resolve("terrain.rgba"), t.array());
        System.out.println("exported to " + out);
    }
}
