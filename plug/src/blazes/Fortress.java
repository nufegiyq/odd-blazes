package blazes;
import java.util.*;
import java.util.function.Consumer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.generator.structure.*;
import org.bukkit.util.BoundingBox;

/** Finds a good place to stand in the nearest Nether fortress, and places around it for the eight. Only looks: builds nothing, changes no block. */
final class Fortress {
    record Place(Location stand, List<Location> around) {}
    /** Answers later, once that part of the Nether is there (the first time it has to be made, which takes some seconds). Null if there is no good place. */
    static void find(World nether, int many, Consumer<Place> then) {
        var hit = nether.locateNearestStructure(new Location(nether, 0, 64, 0), Structure.FORTRESS, 100, false); if (hit == null) { then.accept(null); return; }
        int cx = hit.getLocation().getBlockX() >> 4, cz = hit.getLocation().getBlockZ() >> 4, R = 4;
        nether.getChunksAtAsync(cx - R, cz - R, cx + R, cz + R, false, () -> then.accept(look(nether, cx, cz, R, many)));
    }
    private static Place look(World w, int cx, int cz, int R, int many) {
        Set<Block> floor = new LinkedHashSet<>();
        for (GeneratedStructure s : w.getStructures(cx, cz, Structure.FORTRESS)) for (StructurePiece piece : s.getPieces()) {
            BoundingBox b = piece.getBoundingBox();
            for (int x = Math.max((int) b.getMinX(), (cx - R) << 4); x < Math.min((int) b.getMaxX(), (cx + R + 1) << 4); x++) for (int z = Math.max((int) b.getMinZ(), (cz - R) << 4); z < Math.min((int) b.getMaxZ(), (cz + R + 1) << 4); z++)
                for (int y = (int) b.getMinY(); y < Math.min(b.getMaxY(), 110); y++) { Block f = w.getBlockAt(x, y, z); if (f.getType() == Material.NETHER_BRICKS && clear(f)) floor.add(f); }
        }
        // the best place is the one with the most floor at the same height around it: a crossing, or a wide walkway
        Map<Integer, List<Block>> level = new HashMap<>(); for (Block f : floor) level.computeIfAbsent(f.getY(), k -> new ArrayList<>()).add(f);
        Block best = null; int most = 0;
        for (Block f : floor) { if ((f.getX() + f.getZ()) % 3 != 0 || !roomy(f, floor)) continue; int n = 0; for (Block o : level.get(f.getY())) if (far(f, o) <= 14 * 14) n++; if (n > most) { most = n; best = f; } }
        if (best == null) return null; Block at = best;
        List<Block> near = new ArrayList<>(level.get(at.getY())); near.removeIf(o -> far(at, o) < 5 * 5 || far(at, o) > 18 * 18 || !roomy(o, floor)); near.sort(Comparator.comparingDouble(o -> far(at, o)));
        List<Block> taken = new ArrayList<>(); for (double gap = 3.5; gap >= 2 && taken.size() < many; gap -= .75) for (Block o : near) if (taken.size() < many) { double g = gap; if (taken.stream().allMatch(t -> far(t, o) >= g * g)) taken.add(o); }
        if (taken.isEmpty()) return null; Location stand = at.getLocation().add(.5, 1, .5); double mx = 0, mz = 0;
        for (Block o : taken.subList(0, Math.min(4, taken.size()))) { mx += o.getX() - at.getX(); mz += o.getZ() - at.getZ(); }
        if (Math.hypot(mx, mz) < 1) { mx = taken.getFirst().getX() - at.getX(); mz = taken.getFirst().getZ() - at.getZ(); }
        stand.setYaw((float) Math.toDegrees(Math.atan2(-mx, mz))); List<Location> out = new ArrayList<>();
        for (Block o : taken) { Location l = o.getLocation().add(.5, 1, .5); l.setYaw((float) Math.toDegrees(Math.atan2(l.getX() - stand.getX(), stand.getZ() - l.getZ()))); out.add(l); }
        return new Place(stand, out);
    }
    private static boolean clear(Block f) { for (int i = 1; i <= 3; i++) if (!f.getRelative(0, i, 0).getType().isAir()) return false; return true; }
    /** Floor and air on all four sides too, so nobody arrives half in a wall or on an edge. */
    private static boolean roomy(Block f, Set<Block> floor) { return floor.contains(f.getRelative(1, 0, 0)) && floor.contains(f.getRelative(-1, 0, 0)) && floor.contains(f.getRelative(0, 0, 1)) && floor.contains(f.getRelative(0, 0, -1)); }
    private static double far(Block a, Block b) { double x = a.getX() - b.getX(), z = a.getZ() - b.getZ(); return x * x + z * z; }
}
