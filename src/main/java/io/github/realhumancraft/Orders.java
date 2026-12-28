package io.github.realhumancraft;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What acts on one ragdoll in its next tick, on either side, written down for native/ragdoll/src/forces.rs. */
final class Orders {
    /** What dying or frightened muscles try to do; the numbers follow Act in Rust. */
    enum Act { NONE, GUARD, CLUTCH, CURL, SEIZE, FLAIL, WRITHE, HANG }

    private static final int NUMBERS = 17;
    /** Blocks per second one tick of movement stands for, and the slowest walk that moves a body. */
    private static final double PER_SECOND = 20, WALKS = 0.4;
    /** Full lungs pull a body under; clothes help, for each point of armour. */
    private static final float DROWNED = 1.6f, SOAKED = 0.1f;
    /** Radius of a fist or foot that strikes a body. */
    private static final float FIST = 0.35f;

    /** Blocks are looked up a little further than needed, so that the next ticks can do without; and the most of those. */
    private static final double MARGIN = 0.4;
    private static final int LOOK = 4;

    private AABB seen;
    private int since;

    final FloatArrayList grips = new FloatArrayList(), shoves = new FloatArrayList();
    Act act = Act.NONE;
    float strength, stiff, sink;
    int wound = -1, broken;

    /** @param bodyOf the body in Rust for a region of the anatomy, or -1 */
    void look(LivingEntity e, DeathPayload how, int age, ToIntFunction<String> bodyOf) {
        float left = how.seconds() <= 0 ? 0 : 1 - age / (how.seconds() * 20);
        act = left > 0 ? how.act() : Act.NONE;
        // Muscles fade slowly at first and then give up.
        strength = left <= 0 ? 0 : how.strength() * Math.min(1, 1.6f * left);
        wound = how.wound().isEmpty() ? -1 : bodyOf.applyAsInt(how.wound());
        stiff = Vitals.get(e, "vital.rigor");
        sink = (how.drowned() ? DROWNED : 0) + e.getArmorValue() * SOAKED;
        broken = 0;
        for (var entry : Injuries.of(e).entrySet()) {
            if (entry.getValue() < 1 || !entry.getKey().endsWith(".bone")) continue;
            int body = bodyOf.applyAsInt(entry.getKey().substring(0, entry.getKey().length() - 5));
            if (body > 0 && body < 24) broken |= 1 << body;
        }
    }

    void grip(int body, Vec3 to, float strength) {
        grips.addAll(FloatArrayList.of(body, (float) to.x, (float) to.y, (float) to.z, strength));
    }

    /** A blow or a kick at a place seen from the ragdoll's origin, with its speed in blocks per second. */
    void strike(Vec3 at, Vec3 speed) {
        shove(at.subtract(0, FIST, 0), FIST, 2 * FIST, speed);
    }

    private void shove(Vec3 feet, float radius, float height, Vec3 speed) {
        shoves.addAll(FloatArrayList.of((float) feet.x, (float) feet.y, (float) feet.z, radius, height, (float) speed.x, (float) speed.y, (float) speed.z));
    }

    /** Everyone who walks through the place where {@code body} lies, except it hangs on. */
    void walkers(LivingEntity body, AABB reach, Vec3 origin, List<? extends Entity> holders) {
        walkers(body, reach, origin, holders, body.level().getEntitiesOfClass(LivingEntity.class, reach, Orders::walks));
    }

    /** The same from a list already made: many bodies share one look around. */
    void walkers(LivingEntity body, AABB reach, Vec3 origin, List<? extends Entity> holders, List<LivingEntity> walking) {
        for (var other : walking) {
            if (other == body || holders.contains(other) || !other.getBoundingBox().intersects(reach)) continue;
            shove(other.position().subtract(origin), other.getBbWidth() / 2, other.getBbHeight(), speed(other));
        }
    }

    /** Whether someone moves fast enough to shove a body. */
    static boolean walks(LivingEntity e) {
        return e.isAlive() && !e.isSpectator() && !Vitals.limp(e) && speed(e).horizontalDistance() >= WALKS;
    }

    /** In blocks per second. The server hears of a player's steps by packet only. */
    static Vec3 speed(LivingEntity e) {
        Vec3 way = !e.level().isClientSide && e instanceof Player p ? p.getKnownMovement() : new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo);
        // Someone who was teleported did not run.
        return way.lengthSqr() > 4 ? Vec3.ZERO : way.scale(PER_SECOND);
    }

    /**
     * Writes all of it for the ragdoll {@code id} and forgets what lasts only one tick.
     *
     * @param at     the middle of the body in the world
     * @param common the point that all ragdolls are seen from to find out who lies on whom
     * @param blocks whether the blocks around it are worth a look
     */
    void write(FloatArrayList to, int id, float distance, Level level, AABB reach, Vec3 origin, Vec3 at, Vec3 common, boolean blocks) {
        float water = RagdollWorld.surface(level, at, origin);
        Vec3 flow = water == RagdollWorld.DRY ? Vec3.ZERO : RagdollWorld.flow(level, at), place = origin.subtract(common);
        int start = to.size();
        to.addAll(FloatArrayList.of(id, distance, water, (float) flow.x, (float) flow.z, sink, (float) place.x, (float) place.y, (float) place.z,
                stiff, act.ordinal(), strength, wound, broken, grips.size() / 5, shoves.size() / 8, -1));
        to.addAll(grips);
        to.addAll(shoves);
        if (blocks && (seen == null || ++since >= LOOK || !holds(seen, reach))) {
            // Whole blocks: otherwise a body that turned over in its sleep would find other blocks around it, and wake up.
            if (seen == null || !holds(seen, reach)) seen = new AABB(Mth.floor(reach.minX - MARGIN), Mth.floor(reach.minY - MARGIN), Mth.floor(reach.minZ - MARGIN),
                    Mth.ceil(reach.maxX + MARGIN), Mth.ceil(reach.maxY + MARGIN), Mth.ceil(reach.maxZ + MARGIN));
            since = 0;
            to.set(start + NUMBERS - 1, RagdollWorld.addBoxes(level, seen, origin, to));
        }
        grips.clear();
        shoves.clear();
    }

    private static boolean holds(AABB outer, AABB inner) {
        return outer.minX <= inner.minX && outer.minY <= inner.minY && outer.minZ <= inner.minZ && outer.maxX >= inner.maxX && outer.maxY >= inner.maxY && outer.maxZ >= inner.maxZ;
    }

    /** The flags of a part in Rust: what kind of limb it is, told from its name. */
    static int role(String name) {
        boolean left = name.contains("left"), arm = name.contains("arm"), leg = name.contains("leg") || name.contains("thigh") || name.contains("shin");
        int role = name.contains("head") || name.equals("neck") ? 1 : name.equals("body") || name.equals("chest") || name.equals("belly") || name.contains("torso") ? 2
                : arm ? left ? 4 : 3 : leg ? left ? 6 : 5 : 0;
        return role << 3 | (name.equals("belly") || name.contains("forearm") || name.contains("shin") ? 64 : 0);
    }
}
