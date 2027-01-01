package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Eaten alive: whoever is down among zombies. They spread round the body and kneel over it, bite where the way it lies
 * lets them, and two on one limb may pull it off; the body fights, then weakens, and is held down while they are on it.
 * Get them off in time and it lives. Rust decides (native/mind/src/feast.rs); this carries it out.
 */
final class Feast {
    /** Must match native/mind/src/feast.rs. */
    private static final int HEAD = 9, FEASTER = 5, TOP = 2, OUT = 5;
    private static final String[] PARTS = {"neck", "belly", "chest", "left_forearm", "right_forearm", "left_upper_arm", "right_upper_arm", "left_thigh", "right_thigh", "left_shin", "right_shin"};
    /** Ticks between thinks, how near zombies must be, how far from the middle of the body each kneels, and how long a body stays held down. */
    private static final int EVERY = 5, HELD = 20;
    private static final double NEAR = 2.6, KNEELS_AT = 0.75;

    /** When each one down was first reached, and last held. */
    private static final Map<LivingEntity, Long> SINCE = new WeakHashMap<>(), HELD_DOWN = new WeakHashMap<>();
    /** The place round the body each zombie has. */
    private static final Map<Zombie, Integer> PLACES = new WeakHashMap<>();
    /** How hard each body fought at the last think, in steps, for the ragdoll's act. */
    private static final Map<LivingEntity, Integer> FIGHTS = new WeakHashMap<>();
    private static ByteBuffer in = Engine.buffer(HEAD + 16 * FEASTER), out = Engine.buffer(TOP + 16 * OUT);

    static boolean pinned(LivingEntity body) {
        Long last = HELD_DOWN.get(body);
        return last != null && body.level().getGameTime() - last < HELD;
    }

    static void clear() {
        SINCE.clear();
        HELD_DOWN.clear();
        PLACES.clear();
        FIGHTS.clear();
    }

    /** Whoever could be eaten: alive, of flesh, and down. */
    private static boolean prey(LivingEntity body) {
        return body.isAlive() && (body instanceof Player p ? !p.isCreative() && !p.isSpectator() : body instanceof AbstractVillager) && Bodies.of(body) == Bodies.Kind.FLESH
                && Fallen.of(body) != null && !Pieces.is(body);
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % EVERY != 0 || !Undead.thinks()) return;
        long now = server.overworld().getGameTime();
        Map<Zombie, LivingEntity> taken = new HashMap<>();
        for (var body : List.copyOf(Fallen.ALL.keySet())) {
            if (!prey(body)) {
                SINCE.remove(body);
                continue;
            }
            var zombies = body.level().getEntitiesOfClass(Zombie.class, body.getBoundingBox().inflate(NEAR, 1.5, NEAR),
                    z -> z.isAlive() && !z.isNoAi() && !(z instanceof ZombifiedPiglin) && (PLACES.containsKey(z) || !RustAi.restrained(z)) && !taken.containsKey(z) && (z.getTarget() == body || z.distanceTo(body) < NEAR));
            if (zombies.size() > 16) zombies = zombies.subList(0, 16);
            if (zombies.isEmpty()) {
                SINCE.remove(body);
                continue;
            }
            for (var z : zombies) taken.put(z, body);
            think(body, zombies, now);
        }
        PLACES.keySet().removeIf(z -> !taken.containsKey(z));
    }

    private static void think(LivingEntity body, List<Zombie> zombies, long now) {
        var fallen = Fallen.of(body);
        long since = SINCE.computeIfAbsent(body, b -> now);
        var middle = fallen.id >= 0 && fallen.bodyOf("chest") >= 0 ? fallen.at(fallen.bodyOf("chest")) : body.position();
        float yaw = (float) Math.toRadians(fallen.lyingYaw());
        int arms = (Vitals.armLost(body, net.minecraft.world.entity.HumanoidArm.LEFT) ? 0 : 1) + (Vitals.armLost(body, net.minecraft.world.entity.HumanoidArm.RIGHT) ? 0 : 1);
        int used = HEAD + zombies.size() * FEASTER;
        var f = in.asFloatBuffer();
        f.put(fallen.lies()).put(Vitals.get(body, "vital.weak")).put(Vitals.get(body, "vital.blood")).put(Vitals.get(body, "vital.pain")).put((now - since) / 20f)
                .put(arms).put(Vitals.out(body) ? 1 : 0).put(yaw).put(zombies.size());
        var random = body.getRandom();
        for (var z : zombies) {
            var to = z.position().subtract(middle);
            f.put((float) Math.atan2(to.x, -to.z)).put((float) Math.sqrt(to.x * to.x + to.z * to.z)).put(PLACES.getOrDefault(z, -1)).put(random.nextFloat()).put(random.nextFloat());
        }
        int written = NativeEngine.mindFeast(in, used, out, TOP + zombies.size() * OUT);
        if (written != TOP + zombies.size() * OUT) {
            Engine.Part.MIND.failed(written);
            return;
        }
        var o = out.asFloatBuffer();
        float fights = o.get(0);
        if (o.get(1) > 0) HELD_DOWN.put(body, now);
        struggle(body, fallen, fights);
        for (int i = 0; i < zombies.size(); i++) {
            var z = zombies.get(i);
            int at = TOP + i * OUT;
            float angle = o.get(at);
            boolean kneels = o.get(at + 1) > 0, bites = o.get(at + 3) > 0, tears = o.get(at + 4) > 0;
            int part = (int) o.get(at + 2);
            var spot = middle.add(Math.sin(angle) * KNEELS_AT, 0, -Math.cos(angle) * KNEELS_AT);
            kneel(z, body, spot, middle, kneels);
            if (part < 0) continue;
            PLACES.put(z, placeOf(angle, yaw, zombies.size()));
            String region = PARTS[part];
            if (!Anatomy.of(body).regions().contains(region) || Injuries.of(body).containsKey(region + ".lost")) region = "belly";
            if (bites && kneels) Undead.biteAt(z, body, region);
            if (tears && kneels && body.isAlive() && !Injuries.of(body).containsKey(region + ".lost")) BodySimCommand.sever(body, region);
            if (!body.isAlive()) break;
        }
    }

    /** The place number the angle stands for, as feast.rs counts them. */
    private static int placeOf(float angle, float yaw, int count) {
        int places = Math.min(5, Math.max(1, count));
        return Math.floorMod(Math.round((angle - yaw) / (Mth.TWO_PI / places)), places);
    }

    /** Down on its knees at its place, bent over the body, or on its way there. */
    private static void kneel(Zombie z, LivingEntity body, Vec3 spot, Vec3 middle, boolean kneels) {
        z.getNavigation().stop();
        var way = spot.subtract(z.position()).multiply(1, 0, 1);
        if (way.lengthSqr() > 0.01) {
            if (kneels) z.move(net.minecraft.world.entity.MoverType.SELF, way.normalize().scale(Math.min(0.3, way.length())));
            else z.getNavigation().moveTo(spot.x, spot.y, spot.z, 1);
        }
        z.getLookControl().setLookAt(middle.x, middle.y, middle.z);
        z.setYRot((float) Math.toDegrees(Math.atan2(z.getX() - middle.x, middle.z - z.getZ())));
        z.yBodyRot = z.getYRot();
        z.setPose(kneels ? Pose.CROUCHING : Pose.STANDING);
        z.setTarget(body);
    }

    /** The ragdoll fights while it can, curls up as it weakens, and lies still at the end. */
    private static void struggle(LivingEntity body, Fallen fallen, float fights) {
        int step = fights > 0.5f ? 2 : fights > 0.15f ? 1 : 0;
        Integer was = FIGHTS.put(body, step);
        if (was != null && was == step) return;
        var act = step == 2 ? Orders.Act.WRITHE : step == 1 ? Orders.Act.CURL : Orders.Act.NONE;
        fallen.act(act, Math.max(0.2f, fights), 4);
        if (step > 0 && body instanceof Player p) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("realhumancraft.feast.held"), true);
    }

    /** Whether this zombie is at someone down: its own mind rests meanwhile. */
    static boolean feeding(net.minecraft.world.entity.Mob z) {
        return z instanceof Zombie zombie && PLACES.containsKey(zombie);
    }

    /** For the tests: the zombies now kneeling over bodies. */
    static int kneeling() {
        return PLACES.size();
    }

    private Feast() {}
}
