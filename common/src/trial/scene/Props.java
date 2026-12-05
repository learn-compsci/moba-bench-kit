package trial.scene;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Static scenery as instance arrays (layout: x, z, yaw, y | team, scale, flash, pitch), one batch per prop kind. */
public final class Props {
    public record Batch(int mesh, float[] instances) { public int count() { return instances.length / Scene.F; } }

    public static List<Batch> scatter(Assets a, long seed) {
        SplittableRandom r = new SplittableRandom(seed);
        List<List<float[]>> per = new ArrayList<>();
        for (int i = 0; i < a.propKinds; i++) per.add(new ArrayList<>());
        String[] trees = {"tree_pineRoundA", "tree_pineRoundC", "tree_oak", "detail-tree", "detail-tree-large", "detail-tree-large"};
        for (int i = 0; i < 9000; i++) {                     // jungle on both sides of the lane
            float x = (float) r.nextDouble() * Scene.MAP, z = (float) r.nextDouble() * Scene.MAP;
            if (Math.abs(x - z) < 30 || Math.abs(x + z - 255) < 8) continue;
            String m = i % 9 == 0 ? "rock_largeA" : i % 9 == 1 ? "rock_tallB" : i % 9 == 2 ? "plant_bushLarge" : trees[r.nextInt(trees.length)];
            float s = m.startsWith("detail") ? 3.2f + (float) r.nextDouble() * 1.6f : m.startsWith("tree") ? 2.4f + (float) r.nextDouble() * 1.4f : 1.5f + (float) r.nextDouble() * 1.5f;
            per.get(a.prop(m)).add(new float[] {x, z, (float) (r.nextDouble() * 6.283), 0, 0, s, 0, 0});
        }
        float D = 0.70710678f;
        for (int k = -6; k <= 6; k++) {                      // towers along the lane, alternating sides
            if (k == 0) continue;
            float along = k * 16f, side = (k & 1) == 0 ? 9.5f : -9.5f, x = 128 + along * D + side * D, z = 128 + along * D - side * D;
            int team = k < 0 ? 1 : 2; boolean round = (Math.abs(k) & 1) == 0; String p = round ? "tower-round-" : "tower-square-"; float s = 3.2f, h = round ? 0.6f : 0.5f;
            per.get(a.prop(p + "bottom-a")).add(new float[] {x, z, 0, 0, team, s, 0, 0});
            per.get(a.prop(p + "middle-a")).add(new float[] {x, z, 0, h * s, team, s, 0, 0});
            per.get(a.prop(p + "roof-a")).add(new float[] {x, z, 0, 2 * h * s, team, s, 0, 0});
            per.get(a.prop("detail-crystal-large")).add(new float[] {x + 2.6f, z + 2.6f, k, 0, team, 1.6f, 0, 0});
        }
        List<Batch> out = new ArrayList<>();
        for (int i = 0; i < per.size(); i++) {
            if (per.get(i).isEmpty()) continue;
            float[] f = new float[per.get(i).size() * Scene.F]; int o = 0;
            for (float[] inst : per.get(i)) { System.arraycopy(inst, 0, f, o, Scene.F); o += Scene.F; }
            out.add(new Batch(i, f));
        }
        return out;
    }
}
