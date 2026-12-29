package blazes;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.*;
import java.lang.Math;

/** What Java players see: small pieces riding one invisible anchor that follows the real, invisible blaze. Grown out of the new piglins' Body.java. */
public class Body {
    static final String TAG = "oddblaze_part", NS = "oddblazes";
    /** Private tests only (-Doddblazes.trace=FILE): writes down every pose sent to players. */
    private static final java.io.PrintStream TRACE = open(System.getProperty("oddblazes.trace"));
    private static java.io.PrintStream open(String f) { try { return f == null ? null : new java.io.PrintStream(new java.io.FileOutputStream(f), true); } catch (java.io.IOException e) { return null; } }
    /** What he is doing. For a Burnt "angry" means his fire has climbed; for a knight, that his sword is out. */
    public static final class Does { boolean angry, raise, blow, point, ball, kick; int bits() { return (angry ? 1 : 0) | (raise ? 2 : 0) | (blow ? 4 : 0) | (point ? 8 : 0) | (ball ? 16 : 0) | (kick ? 32 : 0); } void clear() { angry = raise = blow = point = ball = kick = false; } }
    private record Loose(ItemDisplay piece, Vector3f end, Quaternionf turn, int from) {}
    private final Rig rig; private final Mob mob; private final ItemDisplay anchor; private final Plugin plugin; private final boolean knight;
    private final Map<String, ItemDisplay> parts = new LinkedHashMap<>(); private final Map<String, String> wears = new HashMap<>(); private final List<Loose> loose = new ArrayList<>(); private final Set<UUID> viewers = new HashSet<>(); private final java.util.Random r = new java.util.Random();
    private Location last, shown; private double move, body, headYaw, headPitch, vx, vz, w, ra, k, g, c, b; private int age, red; private boolean over;

    public Body(Plugin plugin, Mob mob, Rig rig) {
        this.plugin = plugin; this.mob = mob; this.rig = rig; knight = rig.kind.equals("knight"); age = r.nextInt(400) * 2;
        last = mob.getLocation(); body = last.getYaw(); shown = flat(last);
        anchor = shown.getWorld().spawn(shown, ItemDisplay.class, d -> { base(d); d.setShadowRadius(.5f); d.setShadowStrength(1); });
        for (Rig.Bone q : rig.bones) if (q.solid() && !q.name().startsWith("lrod")) {
            ItemDisplay part = shown.getWorld().spawn(shown, ItemDisplay.class, d -> { base(d); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); });
            parts.put(q.name(), part); anchor.addPassenger(part);
        }
        dress(); pose(0);
    }
    static ItemStack item(String model, boolean red) {
        ItemStack i = new ItemStack(Material.PAPER);
        i.editMeta(m -> { m.setItemModel(new NamespacedKey(NS, model)); if (red) { var c = m.getCustomModelDataComponent(); c.setColors(List.of(Color.fromRGB(255, 110, 100))); m.setCustomModelDataComponent(c); } });
        return i;
    }
    private static boolean fire(String n) { return switch (n) { case "sword", "blade", "ball", "spark", "embers", "tail_0", "tail_1", "tail_2" -> true; default -> false; }; }
    /** Which model each piece should be right now: nothing at all, a dark rod, a burning rod, red because he was hurt. Only changes are sent. Returns the pieces that have just appeared. */
    private Set<String> dress() {
        var in = state().in(); Set<String> fresh = new HashSet<>();
        for (var e : parts.entrySet()) {
            String n = e.getKey(), m = n.startsWith("rod") ? Gait.shown("lrod", in) ? "l" + n : n : Gait.shown(n, in) ? n : ""; boolean hurt = red > 0 && !(fire(n) && !n.startsWith("tail")); String want = m.isEmpty() ? "" : m + (hurt ? "!" : ""), old = wears.put(n, want);
            if (want.equals(old)) continue;
            e.getValue().setItemStack(m.isEmpty() ? new ItemStack(Material.AIR) : item(rig.look + "_" + m, hurt)); if (old == null || old.isEmpty()) fresh.add(n);
        }
        return fresh;
    }
    static void base(ItemDisplay d) { d.setVisibleByDefault(false); d.setPersistent(false); d.setTeleportDuration(2); d.setInterpolationDuration(2); d.setViewRange(.9f); d.setBrightness(new Display.Brightness(15, 15)); d.addScoreboardTag(TAG); }
    private static Location flat(Location l) { l = l.clone(); l.setYaw(0); l.setPitch(0); return l; }
    static double wrap(double d) { return ((d % 360) + 540) % 360 - 180; }
    double facing() { return body; }
    double grown() { return b; }
    /** Where the middle of his fireball is in the world. */
    Location ball() { return shown.clone().add(org.bukkit.util.Vector.fromJOML(rig.pose(state()).get("ball").pos())); }

    public void show(Player p) { if (viewers.add(p.getUniqueId())) { p.showEntity(plugin, anchor); parts.values().forEach(d -> p.showEntity(plugin, d)); loose.forEach(l -> p.showEntity(plugin, l.piece)); } }
    public void hide(Player p) { if (viewers.remove(p.getUniqueId())) { parts.values().forEach(d -> p.hideEntity(plugin, d)); loose.forEach(l -> p.hideEntity(plugin, l.piece)); p.hideEntity(plugin, anchor); } }
    public void remove() { over = true; parts.values().forEach(Entity::remove); loose.forEach(l -> l.piece.remove()); loose.clear(); parts.clear(); anchor.remove(); }
    public void hurt() { red = 10; }
    /** The fire goes out, and what is left falls in a heap. */
    public void collapse() {
        over = true; red = 0; w = ra = k = g = c = b = 0; dress(); parts.values().forEach(d -> d.setBrightness(null));
        for (String n : List.copyOf(parts.keySet())) {
            ItemDisplay d = parts.remove(n); if (fire(n)) { anchor.removePassenger(d); d.remove(); continue; }
            Transformation t = d.getTransformation(); double a = r.nextDouble() * Math.PI * 2, far = .15 + r.nextDouble() * .4; Vector3f from = t.getTranslation(); boolean lump = n.equals("head") || n.equals("body") || n.startsWith("lump");
            Vector3f end = new Vector3f((float) (from.x * 1.1 + Math.cos(a) * far), lump ? .02f : n.equals("jaw") ? .1f : knight ? .16f : .07f, (float) (from.z * 1.1 + Math.sin(a) * far)); Quaternionf turn = new Quaternionf().rotationY((float) (r.nextDouble() * Math.PI * 2)); if (!lump && !n.equals("jaw")) turn.rotateX((float) Math.toRadians(r.nextBoolean() ? 90 : -90));
            double drop = drop(); end.y -= (float) drop;                                             // he may die in the air
            Vector3f up = new Vector3f(from).lerp(end, .3f); up.y = from.y + .12f; anchor.removePassenger(d); move(d, new Rig.Pose(up, new Quaternionf(t.getLeftRotation()).slerp(turn, .35f), new Vector3f(rig.size)), 3); loose.add(new Loose(d, end, turn, age));
        }
    }
    private double drop() { var hit = shown.getWorld().rayTraceBlocks(shown.clone().add(0, .3, 0), new org.bukkit.util.Vector(0, -1, 0), 12, FluidCollisionMode.NEVER, true); return hit == null ? 0 : Math.max(0, shown.getY() - hit.getHitPosition().getY()); }
    private static void move(ItemDisplay d, Rig.Pose p, int ticks) { d.setInterpolationDuration(ticks); d.setInterpolationDelay(0); d.setTransformation(new Transformation(p.pos(), p.rot(), p.size(), new Quaternionf())); }
    private static double ease(double x, boolean to, double by) { x += ((to ? 1 : 0) - x) * by; return x < .02 ? 0 : x > .99 ? 1 : x; }

    /** Returns false once he is gone and the last piece has been swept up. */
    public boolean tick(Does does, boolean facing) {
        age++;
        for (var it = loose.iterator(); it.hasNext(); ) {
            Loose l = it.next(); int old = age - l.from;
            if (old == 3) move(l.piece, new Rig.Pose(l.end, l.turn, new Vector3f(rig.size)), 6); else if (old == 60) move(l.piece, new Rig.Pose(l.end, l.turn, new Vector3f(.01f)), 10); else if (old > 70) { l.piece.remove(); it.remove(); }
        }
        if (over) { if (loose.isEmpty()) { anchor.remove(); return false; } return true; }
        if (red > 0) red--;
        Location now = mob.getLocation(); double dx = now.getX() - last.getX(), dz = now.getZ() - last.getZ();
        vx += (dx - vx) * .3; vz += (dz - vz) * .3; double speed = Math.hypot(vx, vz); move += (Math.min(1, Math.max(0, speed - .02) * 6) - move) * .25; if (move < .01) move = 0;
        double look = now.getYaw(), want = knight && facing ? look : mob.getBodyYaw(), most = knight ? 6 : 25;
        want = look + Math.clamp(wrap(want - look), -most, most); body = wrap(body + wrap(want - body) * .35);       // his body comes along with his head, or the spikes would touch his helmet
        w = ease(w, does.angry, .25); ra = ease(ra, does.raise, .4); k = ease(k, does.blow, .55); g = ease(g, does.point, .3); c = ease(c, does.kick, .6);
        b = does.kick ? 0 : Math.clamp(b + (does.ball ? .0275 : -.3), 0, 1);
        int turn = knight ? 12 : 30; headYaw += (Math.clamp(wrap(look - body), -turn, turn) - headYaw) * .5; headPitch += (Math.clamp(now.getPitch(), -35, 35) - headPitch) * .5;
        double ox = now.getX() - shown.getX(), oy = now.getY() - shown.getY(), oz = now.getZ() - shown.getZ(), off = Math.sqrt(ox * ox + oy * oy + oz * oz);
        if (off > 3 || !now.getWorld().equals(shown.getWorld())) { shown = flat(now); anchor.teleport(shown); } else if (off > .01) { shown.add(ox * .5, oy * .5, oz * .5); anchor.teleport(shown); }
        last = now; if (TRACE != null) TRACE.println(Bukkit.getCurrentTick() + " anchor 2 " + shown.getX() + " " + shown.getY() + " " + shown.getZ() + " " + move + " " + w + " " + ra + " " + k + " " + g + " " + c + " " + b + " " + rig.look);
        Set<String> fresh = dress(); boolean busy = move > 0 || w > 0 && w < 1 || ra > 0 || k > 0 || g > 0 || c > 0 || b > 0 || !fresh.isEmpty();     // busy: a fresh pose every tick, each eased over two, so a late message doesn't show
        if (!viewers.isEmpty() && (busy || age % 3 == 0)) pose(busy ? 2 : 4, fresh);
        return true;
    }
    private Rig.State state() { return new Rig.State(age / 20.0, move, w, ra, k, g, c, b, body, headYaw, headPitch); }
    /** The game replays a piece's last move if it is sent the same pose twice, so still pieces would jiggle. */
    private final Map<String, Rig.Pose> sent = new HashMap<>();
    private void pose(int ticks) { pose(ticks, Set.of()); }
    private void pose(int ticks, Set<String> fresh) {
        var p = rig.pose(state());
        for (var e : parts.entrySet()) {
            String n = e.getKey(); if (wears.get(n).isEmpty()) continue;
            Rig.Pose q = p.get(n); if (q.equals(sent.put(n, q))) continue;
            int t = fresh.contains(n) ? 0 : ticks; move(e.getValue(), q, t);                         // a piece that has just appeared starts in its place, it doesn't fly there
            if (TRACE != null) TRACE.println(Bukkit.getCurrentTick() + " " + n + " " + t + " " + q.pos().x + " " + q.pos().y + " " + q.pos().z + " " + q.rot().x + " " + q.rot().y + " " + q.rot().z + " " + q.rot().w + " " + q.size().y);
        }
    }
}
