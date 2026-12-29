package blazes;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import io.papermc.paper.event.player.*;
import net.kyori.adventure.util.TriState;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.craftbukkit.entity.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.entity.property.type.*;

/** Four Burnts and four fire knights. Each is the game's own blaze, made invisible, wearing a body of his own. A Burnt fights exactly like a blaze; a knight has a sword and one big fireball (Fight.java). */
public class BlazesPlugin extends JavaPlugin implements Listener {
    private static final UUID PACK = UUID.fromString("e2a7b05d-61c9-4f38-9d74-0b8e53fa1c26");
    private static final int PORT = Integer.getInteger("oddblazes.port", 8793);           // only reachable from this computer
    private static final String TAG = "oddblaze";
    private static final class One { Mob mob; Body body; Fight fight; String look; byte flags; int bits; final Map<UUID, Integer> plain = new HashMap<>(); }
    private final Map<UUID, One> all = new LinkedHashMap<>(); private final List<Body> heaps = new ArrayList<>(); private final Map<UUID, int[]> ids = new ConcurrentHashMap<>();      // the Geyser extension reads this
    private final Set<UUID> hasPack = new HashSet<>(); private final Random r = new Random(); private final List<Ball> balls = new ArrayList<>(); private Map<String, Rig> rigs; private Lamps lamps; private List<String> looks; private HttpServer web; private byte[] pack, hash; private volatile String packUrl; private EntityDataAccessor<Byte> flagSlot, fireSlot; private EntityDataAccessor<net.minecraft.world.item.ItemStack> ballSlot;
    private static final class Ball { Fireball real; ItemDisplay skin; org.bukkit.util.Vector way; int age; final Map<UUID, Integer> plain = new HashMap<>(); }

    @Override public void onEnable() {
        try (var in = new BufferedReader(new InputStreamReader(getResource("rig.txt"))); var z = getResource("oddblazes-java.zip")) {
            rigs = Rig.read(in.lines().toList()); looks = List.copyOf(rigs.keySet()); pack = z.readAllBytes(); hash = MessageDigest.getInstance("SHA-1").digest(pack);
            var f = net.minecraft.world.entity.Entity.class.getDeclaredField("DATA_SHARED_FLAGS_ID"); f.setAccessible(true);
            @SuppressWarnings("unchecked") var slot = (EntityDataAccessor<Byte>) f.get(null); flagSlot = slot;
            f = net.minecraft.world.entity.monster.Blaze.class.getDeclaredField("DATA_FLAGS_ID"); f.setAccessible(true); @SuppressWarnings("unchecked") var slot2 = (EntityDataAccessor<Byte>) f.get(null); fireSlot = slot2;
            f = net.minecraft.world.entity.projectile.hurtingprojectile.Fireball.class.getDeclaredField("DATA_ITEM_STACK"); f.setAccessible(true); @SuppressWarnings("unchecked") var slot3 = (EntityDataAccessor<net.minecraft.world.item.ItemStack>) f.get(null); ballSlot = slot3;
        } catch (Exception e) { throw new IllegalStateException(e); }
        System.getProperties().put("oddblazes.ids", ids);
        for (World w : getServer().getWorlds()) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG) || e.getScoreboardTags().contains(Body.TAG)) e.remove();
        getServer().getPluginManager().registerEvents(this, this); getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1); saveDefaultConfig(); checkPack(); lamps = new Lamps();
    }
    @Override public void onDisable() { if (lamps != null) lamps.off(); if (web != null) web.stop(0); for (Player p : getServer().getOnlinePlayers()) { var pipe = ((CraftPlayer) p).getHandle().connection.connection.channel.pipeline(); if (pipe.get("oddblazes") != null) pipe.remove("oddblazes"); } for (One g : List.copyOf(all.values())) { if (g.body != null) g.body.remove(); g.mob.remove(); } all.clear(); ids.clear(); heaps.forEach(Body::remove); balls.forEach(b -> { b.skin.remove(); b.real.remove(); }); balls.clear(); System.getProperties().remove("oddblazes.ids"); }

    private boolean knight(String look) { return rigs.get(look).kind.equals("knight"); }
    private static void set(Mob z, org.bukkit.attribute.Attribute a, double v) { var q = z.getAttribute(a); if (q != null) q.setBaseValue(v); }
    private One make(Location at, String look) {
        One g = new One(); g.look = look;
        at.getWorld().spawn(at, Blaze.class, z -> {
            z.setPersistent(false); z.addScoreboardTag(TAG); z.setInvisible(true); z.setRemoveWhenFarAway(false); z.setDespawnInPeacefulOverride(TriState.FALSE);
            if (knight(look)) { set(z, org.bukkit.attribute.Attribute.MAX_HEALTH, 40); z.setHealth(40); set(z, org.bukkit.attribute.Attribute.ATTACK_DAMAGE, 8); set(z, org.bukkit.attribute.Attribute.ARMOR, 6); }          // a blaze has 20, 6 and 0
            g.fight = new Fight(z, knight(look), (f, from, way) -> fire(g, from, way)); ids.put(z.getUniqueId(), new int[]{looks.indexOf(look), 0, 0}); g.mob = z; all.put(z.getUniqueId(), g);
        });
        if (!g.mob.isValid()) { forget(g); return null; }
        g.body = g.fight.body = new Body(this, g.mob, rigs.get(look)); for (Player p : getServer().getOnlinePlayers()) if (pieces(p)) g.body.show(p);
        return g;
    }
    private void forget(One g) { all.remove(g.mob.getUniqueId()); ids.remove(g.mob.getUniqueId()); }

    // ---- the big fireball: the game's own, so it can be knocked back; it breaks no blocks and lights nothing
    private void fire(One g, org.bukkit.util.Vector from, org.bukkit.util.Vector way) {
        Location at = from.toLocation(g.mob.getWorld()); Ball b = new Ball(); b.way = way;
        b.real = at.getWorld().spawn(at.clone().subtract(0, .5, 0), LargeFireball.class, f -> {
            f.addScoreboardTag(TAG + "_ball"); f.setPersistent(false); f.setShooter(g.mob); f.setIsIncendiary(false); f.setYield(1); f.setDirection(way); f.setVelocity(way.clone().multiply(.7)); f.setDisplayItem(Body.item("nothing", false));
            ids.put(f.getUniqueId(), new int[]{looks.indexOf(g.look), (int) Math.round(Math.toDegrees(Math.atan2(-way.getX(), way.getZ()))), (int) Math.round(-Math.toDegrees(Math.asin(way.getY())))}); balls.add(b); b.real = f;
        });
        b.skin = at.getWorld().spawn(at, ItemDisplay.class, d -> { Body.base(d); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); d.setItemStack(Body.item(g.look + "_shot", false)); d.setTransformation(turned(b, 0)); });
        b.real.addPassenger(b.skin); for (Player p : getServer().getOnlinePlayers()) if (pieces(p)) p.showEntity(this, b.skin);
    }
    private static org.bukkit.util.Transformation turned(Ball b, double spin) { // it rides on top of the real one, which is one block high; the tail points back the way it came
        var q = new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0, 0, 1), b.way.toVector3f()).rotateZ((float) spin); return new org.bukkit.util.Transformation(new org.joml.Vector3f(0, -.5f, 0), q, new org.joml.Vector3f(1), new org.joml.Quaternionf());
    }
    private void fly() {
        for (var it = balls.iterator(); it.hasNext(); ) {
            Ball b = it.next(); if (!b.real.isValid() || ++b.age > 200) { b.skin.remove(); b.real.remove(); ids.remove(b.real.getUniqueId()); it.remove(); continue; }
            var v = b.real.getVelocity(); if (v.lengthSquared() > .01) b.way = v.normalize();                      // someone may have knocked it back
            if (b.age % 2 == 0) { b.skin.setInterpolationDelay(0); b.skin.setInterpolationDuration(2); b.skin.setTransformation(turned(b, b.age * .19)); }
            for (var e : b.plain.entrySet()) if (e.getValue() > 0) { e.setValue(e.getValue() - 1); if (Bukkit.getPlayer(e.getKey()) instanceof Player p) send(p, b.real, SynchedEntityData.DataValue.create(ballSlot, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIRE_CHARGE))); }
        }
    }
    @EventHandler public void onPrime(ExplosionPrimeEvent e) { if (e.getEntity().getScoreboardTags().contains(TAG + "_ball")) e.setFire(false); }
    @EventHandler(priority = EventPriority.HIGHEST) public void onExplode(EntityExplodeEvent e) { if (e.getEntity().getScoreboardTags().contains(TAG + "_ball")) e.blockList().clear(); }

    private void tick() {
        heaps.removeIf(h -> !h.tick(NOTHING, false)); fly(); shine();
        for (One g : List.copyOf(all.values())) {
            if (g.body == null) continue;
            if (!g.mob.isValid()) { if (all.containsKey(g.mob.getUniqueId())) { g.body.remove(); forget(g); } continue; }
            if (!g.mob.isInvisible()) g.mob.setInvisible(true);
            smoke(g); g.fight.demo(); g.body.tick(g.fight.does, g.fight.busy()); g.fight.after();
            if (knight(g.look)) { var h = ((CraftMob) g.mob).getHandle(); h.yBodyRot = (float) g.body.facing(); h.setYRot((float) g.body.facing()); }              // Bedrock turns him by this
            byte f = flags(g.mob); int bits = g.fight.does.bits(); boolean news = f != g.flags || bits != g.bits; g.flags = f; g.bits = bits;
            for (var it = g.plain.entrySet().iterator(); it.hasNext(); ) {                      // players without the pieces are told he is not invisible
                var e = it.next(); Player p = Bukkit.getPlayer(e.getKey()); if (p == null) { it.remove(); continue; }
                int wait = e.getValue(); if (wait > 0) e.setValue(wait - 1);
                if (news || wait == 9 || wait == 5 || wait == 1) tell(g, p);
            }
        }
    }
    /** Each living one lights up the ground and walls around him, for players who see the new body. */
    private void shine() {
        if (Bukkit.getCurrentTick() % 2 != 0) return;
        List<Mob> lit = new ArrayList<>(); for (One g : all.values()) if (g.mob.isValid()) lit.add(g.mob);
        lamps.tick(lit, p -> pieces(p) || bedrock(p));
    }
    private static final Body.Does NOTHING = new Body.Does();
    private byte flags(Entity e) { return ((CraftEntity) e).getHandle().getEntityData().get(flagSlot); }
    private static void send(Player p, Entity e, SynchedEntityData.DataValue<?>... v) { ((CraftPlayer) p).getHandle().connection.send(new ClientboundSetEntityDataPacket(e.getEntityId(), List.of(v))); }
    /** Without the pieces he looks like a plain blaze, burning when he is up to something, so nobody is caught out. */
    private void tell(One g, Player p) { var see = SynchedEntityData.DataValue.create(flagSlot, (byte) (g.flags & ~0x20)); if (bedrock(p)) { send(p, g.mob, see); Phone.tell(p, g, looks.indexOf(g.look), knight(g.look) ? "knight" : "burnt"); } else send(p, g.mob, see, SynchedEntityData.DataValue.create(fireSlot, (byte) (g.bits != 0 ? 1 : 0))); }
    private static boolean bedrock(Player p) { return Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot") && Phone.uses(p); }
    private static final class Phone {
        static boolean uses(Player p) { return GeyserApi.api().connectionByUuid(p.getUniqueId()) != null; }
        static void tell(Player p, One g, int look, String kind) {
            var c = GeyserApi.api().connectionByUuid(p.getUniqueId()); if (c == null) return; var z = c.entities().byJavaId(g.mob.getEntityId()); if (z == null) return; var q = System.getProperties(); var d = g.fight.does;
            z.updatePropertiesBatched(u -> {
                if (q.get("oddblazes." + kind + ".look") instanceof GeyserIntEntityProperty k) u.update(k, look);
                boolean[] v = {d.angry, d.blow, d.raise, d.point, d.ball, d.kick}; String[] n = {"angry", "blow", "raise", "point", "ball", "kick"}; for (int i = 0; i < 6; i++) if (q.get("oddblazes." + kind + "." + n[i]) instanceof GeyserBooleanEntityProperty k) u.update(k, v[i]);
            });
            z.override(GeyserEntityDataTypes.SCALE, 1f);
        }
    }
    /** The player's own game puffs 40 big clouds of smoke a second out of anything it is told is a blaze. So players with the pieces are told the invisible body underneath is a piglin brute (nearly the same size, no smoke, no sound of its own),
     *  and the smoke and the crackle come from here instead. Never send such a player a blaze's own data slot (fireSlot): their game would drop the connection. */
    private void calm(Player p) {
        var pipe = ((CraftPlayer) p).getHandle().connection.connection.channel.pipeline(); if (pipe.get("oddblazes") != null) return;
        pipe.addBefore("packet_handler", "oddblazes", new io.netty.channel.ChannelOutboundHandlerAdapter() { @Override public void write(io.netty.channel.ChannelHandlerContext c, Object m, io.netty.channel.ChannelPromise done) throws Exception { super.write(c, swap(m), done); } });
    }
    private Object swap(Object m) {
        if (m instanceof net.minecraft.network.protocol.game.ClientboundBundlePacket b) {
            var l = new ArrayList<net.minecraft.network.protocol.Packet<? super net.minecraft.network.protocol.game.ClientGamePacketListener>>(); boolean mine = false;
            for (var q : b.subPackets()) { Object n = swap(q); mine |= n != q; @SuppressWarnings("unchecked") var k = (net.minecraft.network.protocol.Packet<? super net.minecraft.network.protocol.game.ClientGamePacketListener>) n; l.add(k); }
            return mine ? new net.minecraft.network.protocol.game.ClientboundBundlePacket(l) : m;
        }
        if (!(m instanceof net.minecraft.network.protocol.game.ClientboundAddEntityPacket a) || a.getType() != net.minecraft.world.entity.EntityTypes.BLAZE || !ids.containsKey(a.getUUID())) return m;
        return new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(a.getId(), a.getUUID(), a.getX(), a.getY(), a.getZ(), a.getXRot(), a.getYRot(), net.minecraft.world.entity.EntityTypes.PIGLIN_BRUTE, a.getData(), a.getMovement(), a.getYHeadRot());
    }
    /** Two puffs every three ticks, about 13 a second: a third of what the game itself does. */
    private void smoke(One g) {
        boolean puff = (Bukkit.getCurrentTick() + g.mob.getEntityId()) % 3 != 0, crackle = r.nextInt(24) == 0; if (!puff && !crackle) return; Location l = g.mob.getLocation();
        Location at = l.clone().add(r.nextDouble() * .6 - .3, r.nextDouble() * 1.8, r.nextDouble() * .6 - .3); float loud = 1 + r.nextFloat(), high = r.nextFloat() * .7f + .3f;
        for (Player p : g.mob.getTrackedBy()) if (pieces(p)) { if (puff) p.spawnParticle(Particle.LARGE_SMOKE, at, 0, 0, 0, 0, 0); if (crackle) p.playSound(l, Sound.ENTITY_BLAZE_BURN, SoundCategory.HOSTILE, loud, high); }
    }
    private boolean pieces(Player p) { return hasPack.contains(p.getUniqueId()) && !bedrock(p); }
    @EventHandler public void onTrack(PlayerTrackEntityEvent e) {
        Player p = e.getPlayer(); if (pieces(p)) return; One g = all.get(e.getEntity().getUniqueId()); if (g != null) g.plain.put(p.getUniqueId(), 10);
        if (!bedrock(p)) for (Ball b : balls) if (b.real.equals(e.getEntity())) b.plain.put(p.getUniqueId(), 3);
    }
    @EventHandler public void onUntrack(PlayerUntrackEntityEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null) g.plain.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void onJoin(PlayerJoinEvent e) { hasPack.remove(e.getPlayer().getUniqueId()); offerPack(e.getPlayer()); }
    private void offerPack(Player p) { String url = packUrl; if (url != null && !bedrock(p)) p.addResourcePack(PACK, url, hash, "This lets you see the odd blazes properly.", false); }
    /** Java players are only sent to the address if it holds exactly the pack this plugin was built with. Until then they see the game's own blazes. */
    private void checkPack() {
        String set = getConfig().getString("java-pack-url"), url = set == null ? "" : set.trim(); packUrl = null;
        if (web != null) { web.stop(0); web = null; }
        if (url.isEmpty()) { getLogger().info("No java-pack-url, so Java players see the game's own blazes"); return; }
        if (url.equals("local")) try {
            web = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
            web.createContext("/oddblazes.zip", x -> { x.getResponseHeaders().set("Content-Type", "application/zip"); x.sendResponseHeaders(200, pack.length); try (OutputStream o = x.getResponseBody()) { o.write(pack); } }); web.start();
            url = "http://127.0.0.1:" + PORT + "/oddblazes.zip";
        } catch (IOException e) { getLogger().warning("Could not serve the Java pack: " + e.getMessage()); return; }
        String at = url;
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            String wrong;
            try (var http = java.net.http.HttpClient.newBuilder().followRedirects(java.net.http.HttpClient.Redirect.NORMAL).connectTimeout(java.time.Duration.ofSeconds(15)).build()) {
                var r = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(at)).timeout(java.time.Duration.ofSeconds(30)).build(), java.net.http.HttpResponse.BodyHandlers.ofByteArray());
                wrong = r.statusCode() != 200 ? "it answered " + r.statusCode() : Arrays.equals(r.body(), pack) ? null : "it holds a different file";
            } catch (Exception e) { wrong = e.getClass().getSimpleName() + " " + e.getMessage(); }
            String why = wrong; if (!isEnabled()) return;
            getServer().getScheduler().runTask(this, () -> {
                if (why == null) { packUrl = at; getLogger().info("Java pack checked and ready"); Bukkit.getOnlinePlayers().stream().filter(p -> !hasPack.contains(p.getUniqueId())).forEach(this::offerPack); }
                else getLogger().warning("Java pack not used: " + why + ". Java players see the game's own blazes. Fix it, then type: blazes pack");
            });
        });
    }
    @EventHandler public void onPack(PlayerResourcePackStatusEvent e) {
        if (!PACK.equals(e.getID())) return;
        Player p = e.getPlayer(); getLogger().info("Java pack: " + e.getStatus());
        if (e.getStatus() != PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) return;
        calm(p); hasPack.add(p.getUniqueId());
        for (One g : all.values()) if (g.body != null) { g.plain.remove(p.getUniqueId()); if (g.mob.getTrackedBy().contains(p)) { p.hideEntity(this, g.mob); p.showEntity(this, g.mob); } g.body.show(p); }
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) { UUID u = e.getPlayer().getUniqueId(); hasPack.remove(u); lamps.forget(u); for (One g : all.values()) { g.plain.remove(u); if (g.body != null) g.body.hide(e.getPlayer()); } }

    // ---- fighting
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onHurt(EntityDamageEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null && g.body != null) { g.body.hurt(); if (e instanceof EntityDamageByEntityEvent) g.fight.struck(e.getFinalDamage()); } }
    /** A knight leaves two or three more rods than a blaze would, on the same terms: only when a player did it. */
    @EventHandler public void onDrops(EntityDeathEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null && knight(g.look) && e.getEntity().getKiller() != null && e.getDrops() != null) { e.getDrops().add(new ItemStack(Material.BLAZE_ROD, 2 + r.nextInt(2))); e.setDroppedExp(e.getDroppedExp() * 2); } }
    @EventHandler(priority = EventPriority.MONITOR) public void onDeath(EntityDeathEvent e) {
        One g = all.get(e.getEntity().getUniqueId()); if (g == null || e.isCancelled()) return;
        forget(g); if (g.body != null) { g.body.collapse(); heaps.add(g.body); }
        for (UUID u : g.plain.keySet()) if (Bukkit.getPlayer(u) instanceof Player p) { g.flags = flags(g.mob); g.fight.does.clear(); g.bits = 0; tell(g, p); }
    }
    // ---- a trip to a real fortress and home again
    private final NamespacedKey home = new NamespacedKey("oddblazes", "home");
    private void clear(World w) { for (One g : List.copyOf(all.values())) if (g.mob.getWorld().equals(w)) { if (g.body != null) g.body.remove(); g.mob.remove(); forget(g); } }
    private void visit(CommandSender s, Player p) {
        World nether = getServer().getWorlds().stream().filter(w -> w.getEnvironment() == World.Environment.NETHER).findFirst().orElse(null); if (nether == null) { s.sendMessage("This server has no Nether."); return; }
        s.sendMessage("Off to a Nether fortress. The first time takes a few seconds.");
        Fortress.find(nether, looks.size(), f -> {
            if (!p.isOnline()) return; if (f == null) { s.sendMessage("I couldn't find a good place in a fortress."); return; }
            Location l = p.getLocation(); if (!l.getWorld().equals(nether)) p.getPersistentDataContainer().set(home, org.bukkit.persistence.PersistentDataType.STRING, l.getWorld().getKey() + " " + l.getX() + " " + l.getY() + " " + l.getZ() + " " + l.getYaw() + " " + l.getPitch());
            p.teleportAsync(f.stand()).thenAccept(ok -> { if (!ok) { s.sendMessage("Something stopped the trip."); return; } getServer().getScheduler().runTaskLater(this, () -> {
                if (!p.isOnline() || !p.getWorld().equals(nether)) return; clear(nether); boolean safe = p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR; int made = 0;
                for (int i = 0; i < f.around().size() && all.size() < 40; i++) { One g = make(f.around().get(i), looks.get((i * 5) % looks.size())); if (g == null) continue; made++; g.mob.setAware(false); if (safe) getServer().getScheduler().runTaskLater(this, () -> { if (g.mob.isValid()) g.mob.setAware(true); }, 160); }       // by fives: Burnts and knights mixed
                p.sendMessage(made + " of them, at home. /blazes back takes you home." + (safe ? " They start moving in a few seconds." : " They stand still because you are not in creative; /blazes walk lets them loose, and they will fight."));
            }, 30); });
        });
    }
    private void goHome(CommandSender s, Player p) {
        String q = p.getPersistentDataContainer().get(home, org.bukkit.persistence.PersistentDataType.STRING); World from = p.getWorld(); Location to = getServer().getWorlds().getFirst().getSpawnLocation();
        if (q != null) { String[] v = q.split(" "); World w = getServer().getWorld(NamespacedKey.fromString(v[0])); if (w != null) to = new Location(w, Double.parseDouble(v[1]), Double.parseDouble(v[2]), Double.parseDouble(v[3]), Float.parseFloat(v[4]), Float.parseFloat(v[5])); }
        else if (from.getEnvironment() != World.Environment.NETHER) { s.sendMessage("You haven't been to the fortress yet. Try /blazes nether"); return; }
        p.teleportAsync(to).thenAccept(ok -> { if (!ok) { s.sendMessage("Something stopped the trip."); return; } p.getPersistentDataContainer().remove(home); if (from.getEnvironment() == World.Environment.NETHER) clear(from); p.sendMessage("Home again."); });
    }
    // ---- for operators
    private List<String> match(String x) { return looks.stream().filter(l -> switch (x) { case "burnts" -> !knight(l); case "knight", "knights" -> knight(l); default -> l.equals(x) || l.equals("knight_" + x) && !looks.contains(x); }).toList(); }
    private static String nice(String look) { return switch (look) { case "burnt" -> "Burnt"; case "soul" -> "the Soul Fire Burnt"; case "ashes" -> "Ashes"; case "brick" -> "the Fortress Brick Burnt"; case "knight_soul" -> "the Soul Fire knight"; default -> "the " + Character.toUpperCase(look.charAt(7)) + look.substring(8) + " knight"; }; }
    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String w = a.length == 0 ? "come" : a[0].toLowerCase(Locale.ROOT); List<String> from = looks; int n = 1; Player p = s instanceof Player q ? q : null;
        for (int i = 1; i < a.length; i++) { String x = a[i].toLowerCase(Locale.ROOT); if (!match(x).isEmpty()) from = match(x); else if (x.matches("\\d{1,2}")) n = Integer.parseInt(x); else if (Bukkit.getPlayerExact(a[i]) instanceof Player q) p = q; else { s.sendMessage("I don't know \"" + a[i] + "\". Try: " + String.join(", ", looks) + ". Or: burnts, knights."); return true; } }
        switch (w) {
            case "come", "crowd", "show" -> {
                if (p == null) { s.sendMessage("Say who for: blazes crowd 1 NAME"); return true; }
                boolean show = w.equals("show"); n = w.equals("come") ? 1 : show ? looks.size() : Math.clamp(n, 1, 30); int made = 0; Location l = p.getLocation(); double yaw = Math.toRadians(l.getYaw()); One one = null;
                for (int i = 0; i < n && all.size() < 40; i++) {
                    int row = show ? 1 - i / 4 : i / 6, col = show ? i % 4 : i % 6;                               // Burnts behind, knights in front
                    double side = n == 1 ? 0 : show ? (col - 1.5) * 3.4 : (col - 2.5) * 2.6, far = show ? 6 + row * 4 : 9 + row * 2.8; Location ok = ground(l.clone().add(-Math.sin(yaw) * far - Math.cos(yaw) * side, 0, Math.cos(yaw) * far - Math.sin(yaw) * side));
                    if (ok == null) continue; ok.setYaw(l.getYaw() + 180); ok.setPitch(0); One g = make(ok, show ? looks.get(i) : from.get(r.nextInt(from.size()))); if (g != null) { made++; one = g; if (show) g.mob.setAware(false); }
                }
                s.sendMessage(made == 0 ? "No room here. Try somewhere more open." : show ? "All " + made + ", standing still. /blazes walk lets them go." : made == 1 ? "Here comes: " + nice(one.look) + "." : made + " of them.");
                if (made > 0 && p.getWorld().getDifficulty() == Difficulty.PEACEFUL) s.sendMessage("It is peaceful, so they can't hurt anyone.");
                else if (made > 0 && p.getGameMode() == GameMode.CREATIVE) s.sendMessage("They ignore you in creative. To watch: /blazes sword or /blazes fireball. For a fight: /gamemode survival");
            }
            case "nether", "back" -> { if (p == null) { s.sendMessage("Say who for: blazes " + w + " NAME"); return true; } if (w.equals("nether")) visit(s, p); else goHome(s, p); }
            case "stay", "walk" -> { boolean go = w.equals("walk"); for (One g : all.values()) { g.mob.setAware(go); if (!go) { g.mob.getPathfinder().stopPathfinding(); var h = ((CraftMob) g.mob).getHandle(); h.xxa = 0; h.zza = 0; } } s.sendMessage(go ? "Off they go." : "Standing still."); }
            case "sword", "fireball", "light" -> { int k = 0; for (One g : all.values()) if (w.equals("light") != knight(g.look)) { g.fight.show = w; k++; } s.sendMessage(k == 0 ? w.equals("light") ? "No Burnts here." : "No knights here." : "Watch."); }
            case "remove" -> { int k = all.size(); for (One g : List.copyOf(all.values())) { if (g.body != null) g.body.remove(); g.mob.remove(); forget(g); } for (Ball b : balls) { b.skin.remove(); b.real.remove(); ids.remove(b.real.getUniqueId()); } balls.clear(); s.sendMessage("Removed " + k + "."); }
            case "pack" -> { reloadConfig(); checkPack(); s.sendMessage("Checking the Java pack. The console says how it went."); }
            default -> { return false; }
        }
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> o = new ArrayList<>(a.length < 2 ? List.of("come", "crowd", "show", "stay", "walk", "sword", "fireball", "light", "nether", "back", "remove", "pack") : looks); if (a.length > 1) o.addAll(List.of("burnts", "knights")); o.removeIf(x -> !x.startsWith(a[a.length - 1].toLowerCase(Locale.ROOT))); return o;
    }
    private static Location ground(Location at) {
        for (int d : new int[]{0, 1, -1, 2, -2, 3, -3}) { Location q = at.clone().add(0, d, 0); if (q.getBlock().isPassable() && !q.getBlock().isLiquid() && q.clone().add(0, 1, 0).getBlock().isPassable() && q.clone().add(0, -1, 0).getBlock().isSolid()) { q.setY(q.getBlockY()); return q; } }
        return null;
    }
}
