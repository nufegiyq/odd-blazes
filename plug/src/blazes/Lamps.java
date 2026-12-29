package blazes;
import java.util.*;
import java.util.function.Predicate;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Light;
import org.bukkit.entity.*;

/** Light that follows a mob. The game has none, so each player's own game is told there is an invisible light block in the air where he is. Nothing is ever placed in the world: the server, other players and monster spawning know nothing of it. */
final class Lamps {
    private static final int LEVEL = 13, MOST = 10;                                  // a torch is 14; the nearest ten per player, because moving a light costs his computer some work
    private final BlockData light; private final Map<UUID, Block> where = new HashMap<>(); private final Map<UUID, Set<Block>> told = new HashMap<>();
    Lamps() { Light l = (Light) Material.LIGHT.createBlockData(); l.setLevel(LEVEL); light = l; }

    /** The air block at his chest, or near it. He keeps the one he has until he is well out of it, so he doesn't flicker on an edge. */
    private Block spot(Mob m) {
        Location c = m.getLocation().add(0, 1, 0); Block old = where.get(m.getUniqueId());
        if (old != null && old.getWorld().equals(c.getWorld()) && old.getType().isAir() && old.getLocation().add(.5, .5, .5).distanceSquared(c) < .95 * .95) return old;
        for (int[] d : new int[][]{{0, 0, 0}, {0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}}) { Block b = c.getBlock().getRelative(d[0], d[1], d[2]); if (b.getType().isAir()) return b; }
        return null;                                                                // under water, or walled in
    }
    void tick(List<Mob> mobs, Predicate<Player> sees) {
        Map<UUID, Block> now = new HashMap<>(); for (Mob m : mobs) { Block b = spot(m); if (b != null) now.put(m.getUniqueId(), b); } where.clear(); where.putAll(now);
        for (Player p : Bukkit.getOnlinePlayers()) {
            Set<Block> had = told.getOrDefault(p.getUniqueId(), Set.of()); if (had.isEmpty() && (mobs.isEmpty() || !sees.test(p))) continue;
            Set<Block> want = new HashSet<>(); Location at = p.getLocation();
            if (sees.test(p)) mobs.stream().filter(m -> now.containsKey(m.getUniqueId()) && m.getWorld().equals(at.getWorld()) && m.getTrackedBy().contains(p)).sorted(Comparator.comparingDouble(m -> m.getLocation().distanceSquared(at))).limit(MOST).forEach(m -> want.add(now.get(m.getUniqueId())));
            for (Block b : want) if (!had.contains(b)) p.sendBlockChange(b.getLocation(), light);         // the new one first, then the old one out: never a dark moment
            for (Block b : had) if (!want.contains(b)) dark(p, b);
            if (want.isEmpty()) told.remove(p.getUniqueId()); else told.put(p.getUniqueId(), want);
        }
    }
    private static void dark(Player p, Block b) { if (b.getWorld().equals(p.getWorld()) && b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) p.sendBlockChange(b.getLocation(), b.getBlockData()); }
    void forget(UUID u) { told.remove(u); }
    void off() { told.forEach((u, l) -> { if (Bukkit.getPlayer(u) instanceof Player p) l.forEach(b -> dark(p, b)); }); told.clear(); where.clear(); }
}
