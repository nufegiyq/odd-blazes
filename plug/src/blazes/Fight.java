package blazes;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.phys.Vec3;
import org.bukkit.*;
import org.bukkit.util.Vector;

/** How they fight. A Burnt does exactly what the game's own blaze does. A knight has two moves of his own: a sword up close, one big fireball from far away. */
class Fight extends Goal {
    interface Shot { void fire(Fight f, Vector from, Vector way); }
    static final double NEAR = 5, AWAY = 7, REACH = 2.9; static final int GROW = 40;
    final Blaze me; final org.bukkit.entity.Mob mob; final Body.Does does = new Body.Does(); private final boolean knight; private final Shot shot; Body body;
    private int step, time, lastSeen, blow, act, clock, rest; String show = "";                     // act: 0 nothing, 1 swinging, 2 summoning, 3 just fired
    Fight(org.bukkit.entity.Mob mob, boolean knight, Shot shot) {
        this.mob = mob; this.me = (Blaze) ((org.bukkit.craftbukkit.entity.CraftMob) mob).getHandle(); this.knight = knight; this.shot = shot; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        net.minecraft.world.entity.ai.goal.GoalSelector goals; try { var q = net.minecraft.world.entity.Mob.class.getDeclaredField("goalSelector"); q.setAccessible(true); goals = (net.minecraft.world.entity.ai.goal.GoalSelector) q.get(me); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        var own = goals.getAvailableGoals().stream().map(g -> g.getGoal()).filter(g -> g.getClass().getSimpleName().equals("BlazeAttackGoal")).toList(); if (own.size() != 1) throw new IllegalStateException("the game's own attack was not found");
        own.forEach(goals::removeGoal); goals.addGoal(4, this);
    }
    @Override public boolean canUse() { LivingEntity t = me.getTarget(); return t != null && t.isAlive() && me.canAttack(t); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void start() { step = 0; show = ""; act = clock = 0; does.clear(); }
    @Override public void stop() { lastSeen = 0; if (knight) { if (act == 2) fizzle(); act = 0; } does.clear(); blow = 0; }
    boolean busy() { return act > 0 || does.angry; }
    void after() { if (blow > 0 && --blow == 0) does.blow = false; }                                 // every tick, fighting or not
    @Override public void tick() {
        LivingEntity t = me.getTarget(); if (t == null) return; boolean sees = me.getSensing().hasLineOfSight(t); if (sees) lastSeen = 0; else lastSeen++;
        if (knight) knight(t, sees); else burnt(t, sees);
    }
    private void go(LivingEntity t) { me.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), 1); }
    /** The numbers are the game's own. */
    private void burnt(LivingEntity t, boolean sees) {
        time--; double d = me.distanceToSqr(t);
        if (d < 4) { if (!sees) return; if (time <= 0) { time = 20; hit(); me.doHurtTarget((net.minecraft.server.level.ServerLevel) me.level(), t); } go(t); }
        else if (d < far() * far() && sees) {
            double x = t.getX() - me.getX(), y = t.getY(.5) - me.getY(.5), z = t.getZ() - me.getZ();
            if (time <= 0) {
                step++; if (step == 1) { time = 60; does.angry = true; } else if (step <= 4) time = 6; else { time = 100; step = 0; does.angry = false; }
                if (step > 1) {
                    double h = Math.sqrt(Math.sqrt(d)) * .5; if (!me.isSilent()) me.level().levelEvent(null, 1018, me.blockPosition(), 0); hit();
                    var f = new SmallFireball(me.level(), me, new Vec3(me.getRandom().triangle(x, 2.297 * h), y, me.getRandom().triangle(z, 2.297 * h)).normalize()); f.setPos(f.getX(), me.getY(.5) + .5, f.getZ()); me.level().addFreshEntity(f);
                }
            }
            me.getLookControl().setLookAt(t, 10, 10);
        } else if (lastSeen < 5) go(t);
    }
    private double far() { return mob.getAttribute(org.bukkit.attribute.Attribute.FOLLOW_RANGE).getValue(); }
    private void hit() { does.blow = true; blow = 5; }

    private void knight(LivingEntity t, boolean sees) {
        if (rest > 0) rest--; double d = Math.sqrt(me.distanceToSqr(t)); me.getLookControl().setLookAt(t, 20, 30);
        if (act == 2) { if (d < 3.5 && body.grown() < .6) { fizzle(); rest = 60; } else { summon(t); return; } }
        if (act == 3) { after(t); return; }
        if (act == 1) { swing(t); if (d > 1.6) go(t); return; }
        boolean out = d < (does.angry ? AWAY : NEAR); if (out && !does.angry) { sound(Sound.ITEM_FIRECHARGE_USE, .5f, .7f); clock = 10; } does.angry = out;
        if (out) { if (clock > 0) clock--; if (d > 1.6) go(t); if (clock <= 0 && d < REACH && sees) { act = 1; clock = 0; } return; }
        if (d < far() && sees) { if (rest <= 0) { act = 2; clock = 0; } } else if (lastSeen < 5) go(t);
    }
    /** Up over his shoulder for half a second, then across and down. */
    private void swing(LivingEntity t) {
        clock++; if (clock == 1) does.raise = true;
        if (clock == 11) { does.raise = false; hit(); sound(Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, .7f); }
        if (clock == 13 && t != null && me.distanceToSqr(t) < REACH * REACH * 1.2 && me.getSensing().hasLineOfSight(t) && me.doHurtTarget((net.minecraft.server.level.ServerLevel) me.level(), t)) t.getBukkitEntity().setFireTicks(Math.max(t.getBukkitEntity().getFireTicks(), 80));
        if (clock >= 18) { act = 0; clock = 24; }                                                    // so one swing about every two seconds
    }
    /** He points; it lights up past his fist; it grows; it goes. */
    private void summon(LivingEntity t) {
        clock++; does.point = true; does.angry = false; if (clock == 6) { does.ball = true; sound(Sound.ENTITY_BLAZE_BURN, 1.5f, .6f); } if (clock == 26) sound(Sound.ENTITY_BLAZE_BURN, 1.5f, .9f);
        me.getMoveControl().setWait(); if (clock < 6 + GROW) return;
        Location from = body.ball(), eye = mob.getEyeLocation(); if (eye.getWorld().rayTraceBlocks(eye, from.toVector().subtract(eye.toVector()), eye.distance(from) + .5, FluidCollisionMode.NEVER, true) != null) from = eye;       // not through a wall he is pressed against
        Vector way = t != null ? new Vector(t.getX(), t.getY(.5), t.getZ()).subtract(from.toVector()).normalize() : ahead(); shot.fire(this, from.toVector(), way);
        does.ball = false; does.kick = true; sound(Sound.ENTITY_GHAST_SHOOT, 2, .8f); Vector back = way.clone().setY(0); if (back.lengthSquared() > .001) mob.setVelocity(mob.getVelocity().add(back.normalize().multiply(-.25))); act = 3; clock = 0;
    }
    private Vector ahead() { Location l = mob.getLocation(); l.setPitch(0); return l.getDirection(); }
    private void after(LivingEntity t) { if (++clock == 7) does.kick = false; if (clock >= 12) { does.point = false; act = 0; clock = 0; rest = 90; } }
    /** Hit hard while it is still growing, he loses it. */
    boolean struck(double damage) { if (act != 2 || damage < 4) return false; fizzle(); rest = 60; return true; }
    private void fizzle() { if (does.ball) { Location l = body.ball(); l.getWorld().spawnParticle(Particle.LARGE_SMOKE, l, 14, .15, .15, .15, .02); l.getWorld().playSound(l, Sound.BLOCK_FIRE_EXTINGUISH, 1, .9f); } does.ball = does.point = does.kick = false; act = 0; clock = 0; }
    private void sound(Sound s, float loud, float high) { mob.getWorld().playSound(mob.getLocation(), s, SoundCategory.HOSTILE, loud, high); }
    /** /blazes sword and /blazes fireball: he does it at nobody. */
    void demo() {
        if (show.isEmpty() || me.getTarget() != null) { show = ""; return; }
        if (!knight) { if (clock == 0) does.angry = true; if (++clock == 60) hit(); if (clock > 70) { does.angry = false; clock = 0; show = ""; } return; }
        if (show.equals("fireball")) { if (act == 0) { act = 2; clock = 0; does.angry = false; } if (act == 2) summon(null); else after(null); if (act == 0) show = ""; }
        else { if (act == 0) { if (!does.angry) { does.angry = true; clock = 0; sound(Sound.ITEM_FIRECHARGE_USE, .5f, .7f); } if (++clock == 20) { act = 1; clock = 0; } else if (clock > 60) { does.angry = false; show = ""; } } else { swing(null); if (act == 0) clock = 21; } }
    }
}
