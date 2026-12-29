package blazes;
import java.util.*;
import org.joml.*;
import java.lang.Math;

/** Works out where each piece goes. Bones come from rig.txt, angles from Gait (written by motion.py). Drawn facing -z with his right at +x; turned round once here. */
public class Rig {
    public record Bone(String name, String parent, Vector3f pivot, double[] rest, boolean solid) {}
    public record Pose(Vector3f pos, Quaternionf rot, Vector3f size) {}
    /** t seconds; move, angry, raise, blow, point, kick, ball 0-1 (see motion.py); bodyYaw, headYaw, headPitch. */
    public record State(double t, double move, double angry, double raise, double blow, double point, double kick, double ball, double bodyYaw, double headYaw, double headPitch) { Gait.In in() { return new Gait.In(t, move, angry, raise, blow, point, kick, ball, headYaw, headPitch); } }
    private static final double[] STILL = {0, 0, 0, 0, 0, 0, 1, 1, 1};
    public final String look, kind; public final float size; public final List<Bone> bones = new ArrayList<>(); private final Map<String, Bone> by = new HashMap<>();
    private Rig(String look, String kind, float size) { this.look = look; this.kind = kind; this.size = size; }
    public static Map<String, Rig> read(List<String> lines) {
        Map<String, Rig> all = new LinkedHashMap<>(); Rig r = null;
        for (String l : lines) {
            String[] a = l.trim().split(" ");
            if (a[0].equals("look")) all.put(a[1], r = new Rig(a[1], a[2], Float.parseFloat(a[3])));
            else { double[] v = new double[6]; for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(a[i + 3]); Bone b = new Bone(a[1], a[2], new Vector3f((float) v[0], (float) v[1], (float) v[2]), new double[]{v[3], v[4], v[5]}, a[9].equals("1")); r.bones.add(b); r.by.put(b.name, b); }
        }
        return all;
    }
    Map<String, double[]> raw(State s) { return Gait.of(look, s.in()); }
    public Map<String, Pose> pose(State s) {
        Map<String, Pose> out = new LinkedHashMap<>(); var raw = raw(s);
        for (Bone b : bones) {
            double[] a = raw.getOrDefault(b.name, STILL); double x = a[0] + b.rest[0], y = a[1] + b.rest[1] - (b.name.equals("root") ? s.bodyYaw : 0), z = a[2] + b.rest[2];
            Quaternionf q = new Quaternionf().rotationZYX((float) -Math.toRadians(z), (float) Math.toRadians(y), (float) -Math.toRadians(x));     // turned to face +z: x and z change sign
            Vector3f off = new Vector3f(b.pivot); Pose p = out.get(b.parent); if (p != null) off.sub(by.get(b.parent).pivot);
            off.add((float) a[3], (float) a[4], (float) a[5]).mul(-size / 16f, size / 16f, -size / 16f);
            Vector3f big = new Vector3f((float) a[6], (float) a[7], (float) a[8]).mul(size);
            out.put(b.name, p == null ? new Pose(off, q, big) : new Pose(p.rot.transform(off).add(p.pos), new Quaternionf(p.rot).mul(q), big));
        }
        return out;
    }
}
