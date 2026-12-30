package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * On a ledge or on a seat: climbing up, letting oneself down, hanging by the hands, sitting and getting up again.
 * The server decides it and nothing of it is saved. Whoever moves the player (their own client, and the server for one
 * without a connection) follows the same path from the same numbers, so there is no teleport and nothing to correct.
 * The pose is native/motion/src/perch.rs.
 *
 * @param edge the rim: on the face of the wall or seat, at the height of its top
 * @param yaw  the way the body faces
 * @param arg  climbing, how slow (1 is fresh and unarmoured); sitting, how far the ground drops ahead of the seat
 * @param dir  hanging, -1 or 1 while moving along the rim
 */
record Perch(int kind, long since, Vec3 edge, float yaw, float arg, int dir) {
    static final int CLIMB = 1, HANG = 2, LOWER = 3, SIT = 4, RISE = 5;
    /** What a key asks for. */
    static final int ASK_CLIMB = 0, ASK_LOWER = 1, ASK_GRAB = 2, ASK_LET_GO = 3, ASK_LEFT = 4, ASK_RIGHT = 5, ASK_STILL = 6, ASK_SIT = 7, ASK_STAND = 8;
    /** Parts of a climb, in ticks of a fresh one: hands on, up the wall, over the rim, on the feet. */
    static final int REACH = 6, UP = 20, OVER = 34, CLIMBED = 40;
    /** Ticks down onto a seat and up again, and how much longer for the weak. */
    static final int SITS = 16, WEAKLY = 14;
    /** Feet below the rim when hanging, and body from the wall. */
    static final double HANGS = 1.85, FLUSH = 0.32;
    private static final float TIRED = 0.35f, SPENT = 0.44f;

    static final AttachmentType<Perch> TYPE = AttachmentType.builder(() -> new Perch(0, 0, Vec3.ZERO, 0, 1, 0))
            .sync(StreamCodec.<ByteBuf, Perch>of((buf, p) -> {
                buf.writeByte(p.kind);
                buf.writeLong(p.since);
                buf.writeDouble(p.edge.x);
                buf.writeDouble(p.edge.y);
                buf.writeDouble(p.edge.z);
                buf.writeFloat(p.yaw);
                buf.writeFloat(p.arg);
                buf.writeByte(p.dir);
            }, buf -> new Perch(buf.readByte(), buf.readLong(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(), buf.readFloat(), buf.readByte()))).build();

    record Ask(int what) implements CustomPacketPayload {
        static final Type<Ask> TYPE = new Type<>(Injuries.id("perch"));
        static final StreamCodec<ByteBuf, Ask> CODEC = ByteBufCodecs.VAR_INT.map(Ask::new, Ask::what);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** How long someone has been at it, counted by the side that asks, from where they were when it began. */
    static final class Run {
        private long since;
        private int kind;
        Vec3 from;
        int ticks;
    }

    /** One map for each side: a client's player and the server's are equal to each other as keys. */
    private static final List<Map<Player, Run>> RUNS = List.of(new WeakHashMap<>(), new WeakHashMap<>());
    private static final Map<Player, Long> CAUGHT = new WeakHashMap<>();

    static Perch of(Player p) {
        var it = p.getExistingData(TYPE).orElse(null);
        return it == null || it.kind == 0 ? null : it;
    }

    static int kind(Player p) {
        var it = of(p);
        return it == null ? 0 : it.kind;
    }

    static boolean sitting(Player p) {
        return kind(p) == SIT;
    }

    static Run run(Player p) {
        return RUNS.get(p.level().isClientSide ? 1 : 0).get(p);
    }

    private Direction facing() {
        return Direction.fromYRot(yaw);
    }

    private static boolean can(Player p) {
        return p.isAlive() && !Vitals.down(p) && !Vitals.out(p) && !p.isPassenger() && !p.isSleeping() && !p.isFallFlying() && !p.isSpectator()
                && !p.getAbilities().flying && !Prone.down(p) && Posture.move(p) < Posture.CLINCH && Carry.by(p) == null && Carry.of(p) == null;
    }

    static boolean clear(Player p, Vec3 at, double height) {
        return p.level().noCollision(p, new AABB(at.x - 0.3, at.y, at.z - 0.3, at.x + 0.3, at.y + height, at.z + 0.3).deflate(0.005));
    }

    private static BlockHitResult ray(Player p, Vec3 from, Vec3 to) {
        var hit = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit;
    }

    /** The rim of a ledge ahead whose top is between {@code low} and {@code high} above the feet, or null. */
    static Vec3 ledge(Player p, Direction way, double low, double high) {
        var at = p.position();
        var over = at.add(way.getStepX() * 0.55, 0, way.getStepZ() * 0.55);
        var top = ray(p, over.add(0, high + 0.05, 0), over.add(0, low - 0.05, 0));
        if (top == null || top.getDirection() != Direction.UP) return null;
        double y = top.getLocation().y;
        if (y - at.y < low || y - at.y > high) return null;
        var block = p.level().getBlockState(top.getBlockPos());
        var on = p.level().getBlockState(top.getBlockPos().above());
        // No hold on ice, nothing that hurts, and nothing that is too thin to stand on.
        if (block.getBlock().getFriction() > 0.6f && !block.is(Blocks.SLIME_BLOCK) || block.is(Blocks.MAGMA_BLOCK) || block.is(Blocks.CACTUS)
                || block.is(BlockTags.CAMPFIRES) || block.is(BlockTags.FENCES) || block.is(BlockTags.WALLS) || block.is(BlockTags.FENCE_GATES)
                || on.is(BlockTags.FIRE) || on.is(Blocks.SWEET_BERRY_BUSH) || on.is(Blocks.POWDER_SNOW)) return null;
        var under = new Vec3(at.x, y - 0.06, at.z);
        var face = ray(p, under, under.add(way.getStepX() * 0.85, 0, way.getStepZ() * 0.85));
        return face == null ? null : new Vec3(face.getLocation().x, y, face.getLocation().z);
    }

    /** {@code at} moved to just in front of the wall. */
    private Vec3 flush(Vec3 at) {
        var way = facing();
        return way.getAxis() == Direction.Axis.X ? new Vec3(edge.x - way.getStepX() * FLUSH, at.y, at.z) : new Vec3(at.x, at.y, edge.z - way.getStepZ() * FLUSH);
    }

    private static double eased(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Where the feet are {@code u} ticks into a climb that began at {@code from}. */
    Vec3 climbing(Vec3 from, double u) {
        // From too high the arms would not reach: the body drops into them first.
        var wall = flush(from).with(Direction.Axis.Y, Math.min(from.y, edge.y - 0.9));
        if (u < REACH) return from.lerp(wall, eased(u / REACH));
        double up = eased((u - REACH) / (UP - REACH)), over = eased((u - UP) / (OVER - UP));
        var way = facing();
        return new Vec3(wall.x + way.getStepX() * 0.66 * over, Mth.lerp(up, wall.y, edge.y + 0.01), wall.z + way.getStepZ() * 0.66 * over);
    }

    /** The same backwards: from where one stands above, {@code u} ticks of letting oneself down to hang. */
    private Vec3 lowering(Vec3 from, double u) {
        var hang = flush(from).with(Direction.Axis.Y, edge.y - HANGS);
        var top = climbing(hang, OVER);
        return u < REACH ? from.lerp(top, eased(u / REACH)) : climbing(hang, CLIMBED - u);
    }

    private static void begin(Player p, Perch next) {
        p.setData(TYPE, next);
    }

    static void stop(Player p) {
        if (of(p) == null) return;
        p.removeData(TYPE);
        RUNS.get(p.level().isClientSide ? 1 : 0).remove(p);
        p.setForcedPose(null);
        p.refreshDimensions();
    }

    /** How bad the worse arm is, from 0 to 1. */
    static float arms(Player p) {
        float worst = 0;
        for (var arm : HumanoidArm.values()) {
            String side = arm == HumanoidArm.LEFT ? "left" : "right";
            float bad = Vitals.armLost(p, arm) ? 1 : Vitals.limp(p, side);
            for (String kind : new String[] {".cut", ".hole", ".burn", ".bite", ".bruise"}) bad = Math.max(bad, Vitals.get(p, side + "_forearm" + kind) * (kind.equals(".bruise") ? 0.6f : 1));
            worst = Math.max(worst, bad);
        }
        return worst;
    }

    static float weak(Player p) {
        float worst = Math.max(Math.max(Vitals.get(p, "vital.weak"), Vitals.sick(p)), Vitals.get(p, "vital.oxygen") * 2);
        return Math.clamp(Math.max(worst, Vitals.get(p, "vital.pain")), 0, 1);
    }

    /** Why these arms will not pull anyone up, or null. */
    private static String refuses(Player p) {
        if (arms(p) > 0.4f) return "arm";
        if (Gait.of(p).way() != Gait.Way.WALK) return "leg";
        if (!p.getMainHandItem().isEmpty() && !p.getOffhandItem().isEmpty()) return "hands";
        return Vitals.get(p, "vital.oxygen") > TIRED ? "tired" : null;
    }

    private static boolean able(Player p) {
        String why = refuses(p);
        if (why != null) p.displayClientMessage(Component.translatable("realhumancraft.climb." + why), true);
        return why == null;
    }

    private static float pace(Player p) {
        return 1 + p.getArmorValue() * 0.035f + weak(p) * 0.6f;
    }

    /** Pulls up onto the rim, if there is room to be there at all. */
    private static void climb(ServerPlayer p, Vec3 edge, float yaw) {
        var next = new Perch(CLIMB, p.level().getGameTime(), edge, yaw, pace(p), 0);
        var from = p.position();
        for (int u = REACH; u <= OVER; u += 2) {
            // On top it is enough to have room to crouch.
            if (!clear(p, next.climbing(from, u), 1.5)) {
                p.displayClientMessage(Component.translatable("realhumancraft.climb.room"), true);
                return;
            }
        }
        Fighting.breath(p, 0.08f + p.getArmorValue() * 0.004f);
        begin(p, next);
    }

    static void ask(ServerPlayer p, int what) {
        var now = of(p);
        long time = p.level().getGameTime();
        var way = Direction.fromYRot(p.getYRot());
        float yaw = way.toYRot();
        if (now == null) {
            if (!can(p)) return;
            // Whoever comes down from higher than a jump has to catch the rim first, and may miss it.
            if (what == ASK_CLIMB && !p.onGround() && p.fallDistance < 2) {
                var edge = ledge(p, way, p.isInWater() ? 0.6 : 0.05, 2.1);
                if (edge != null && able(p)) climb(p, edge, yaw);
            } else if (what == ASK_GRAB && !p.onGround() && !p.isInWater()) {
                grab(p, way);
            } else if (what == ASK_LOWER) {
                // The drop is behind: one turns round and goes over backwards.
                var back = way.getOpposite();
                var behind = p.position().add(back.getStepX() * 0.75, 0, back.getStepZ() * 0.75);
                if (!clear(p, behind.add(0, -2, 0), 2) || !able(p)) return;
                var from = behind.add(0, -0.1, 0);
                var face = ray(p, from, from.add(way.getStepX() * 1.2, 0, way.getStepZ() * 1.2));
                if (face == null) return;
                var next = new Perch(LOWER, time, new Vec3(face.getLocation().x, p.getY(), face.getLocation().z), yaw, pace(p), 0);
                if (!clear(p, next.lowering(p.position(), CLIMBED), 1.8)) return;
                Fighting.breath(p, 0.04f);
                begin(p, next);
            } else if (what == ASK_SIT && p.onGround() && !p.isInWater() && p.getForcedPose() == null && Vitals.get(p, Dressing.KEY) == 0) {
                sit(p, way);
            }
            return;
        }
        if (now.kind == HANG) {
            if (what == ASK_LET_GO) stop(p);
            else if (what == ASK_CLIMB && able(p)) climb(p, p.position().add(0, HANGS, 0).with(now.facing().getAxis(), now.edge.get(now.facing().getAxis())), now.yaw);
            else if (what == ASK_LEFT || what == ASK_RIGHT || what == ASK_STILL) {
                begin(p, new Perch(HANG, now.since, now.edge, now.yaw, now.arg, what == ASK_LEFT ? -1 : what == ASK_RIGHT ? 1 : 0));
            }
        } else if (now.kind == SIT && what == ASK_STAND) {
            begin(p, new Perch(RISE, time, now.edge, now.yaw, now.arg, 0));
        }
    }

    /** A hand thrown out at a rim that goes past: the faster the fall and the worse the hands, the likelier it slips. */
    private static void grab(ServerPlayer p, Direction way) {
        long time = p.level().getGameTime();
        if (time - CAUGHT.getOrDefault(p, -100L) < 20 || refuses(p) != null && !"tired".equals(refuses(p))) return;
        // Wider than what the client looked for: at this speed a tick late is most of a block.
        var edge = ledge(p, way, 0.7, 2.9);
        if (edge == null) return;
        var next = new Perch(HANG, time, edge, way.toYRot(), 1, 0);
        if (!clear(p, next.flush(p.position()).with(Direction.Axis.Y, edge.y - HANGS), 1.8)) return;
        CAUGHT.put(p, time);
        float hurt = arms(p), breath = Vitals.get(p, "vital.oxygen");
        float limit = 9 - 10 * hurt - 8 * breath, fall = p.fallDistance;
        if (fall > limit || fall > 2 && p.getRandom().nextFloat() < 0.6f * (fall - 2) / (limit - 2) + hurt) {
            p.displayClientMessage(Component.translatable("realhumancraft.climb.slipped"), true);
            if (fall > 4) strain(p, 0.15f);
            return;
        }
        if (fall > limit / 2) strain(p, 0.25f * fall / limit);
        Fighting.breath(p, 0.04f + 0.01f * fall);
        p.resetFallDistance();
        begin(p, next);
    }

    private static void strain(ServerPlayer p, float by) {
        var state = Injuries.copy(Injuries.of(p));
        for (String region : new String[] {"right_forearm", "left_forearm"}) state.merge(region + ".bruise", by, (a, b) -> Math.min(1, a + b));
        state.merge("vital.pain", by, (a, b) -> Math.min(1, a + b));
        p.setData(Injuries.STATE, state);
        Vitals.watch(p);
    }

    /** Down where one stands; over an edge the legs hang down it, on a step or a slab the feet go to the one below. */
    private static void sit(ServerPlayer p, Direction way) {
        var at = p.position();
        var ahead = at.add(way.getStepX() * 0.6, 0, way.getStepZ() * 0.6);
        var below = p.level().clip(new ClipContext(ahead.add(0, 0.05, 0), ahead.add(0, -1.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double depth = below.isInside() ? 0 : below.getType() == HitResult.Type.MISS ? 1.5 : at.y - below.getLocation().y;
        var edge = at;
        if (depth >= 0.25) {
            var from = ahead.add(0, -0.05, 0);
            var face = ray(p, from, from.add(way.getStepX() * -0.95, 0, way.getStepZ() * -0.95));
            double far = face == null ? 9 : (face.getLocation().x - at.x) * way.getStepX() + (face.getLocation().z - at.z) * way.getStepZ();
            if (far > -0.35 && far < 0.55) edge = face.getLocation().with(Direction.Axis.Y, at.y);
            else depth = 0;
        }
        begin(p, new Perch(SIT, p.level().getGameTime(), edge, way.toYRot(), (float) Math.clamp(depth < 0.25 ? 0 : depth, 0, 1), 0));
    }

    /** Whether what one sits on, or holds on to, is still there. */
    private boolean holds(Player p) {
        var at = p.position();
        if (kind == SIT || kind == RISE) return !p.level().noCollision(p, new AABB(at.x - 0.3, at.y - 0.1, at.z - 0.3, at.x + 0.3, at.y - 0.001, at.z + 0.3));
        var way = facing();
        var rim = flush(at).add(way.getStepX() * (FLUSH + 0.05), 0, way.getStepZ() * (FLUSH + 0.05)).with(Direction.Axis.Y, edge.y);
        return !p.level().noCollision(p, new AABB(rim.x - 0.03, rim.y - 0.2, rim.z - 0.03, rim.x + 0.03, rim.y - 0.02, rim.z + 0.03));
    }

    /** Struck hard enough to let go; anything at all gets someone off their seat. */
    static void hit(Player p, float amount) {
        var now = of(p);
        if (now != null && amount > 0 && (now.kind == SIT || now.kind == RISE || amount >= 3)) stop(p);
    }

    private static boolean ends(ServerPlayer p, Perch now, Run run) {
        boolean seat = now.kind == SIT || now.kind == RISE;
        if (!can(p) || !now.holds(p) || seat && (p.isInWater() || p.position().distanceToSqr(run.from) > 0.25)) return true;
        return switch (now.kind) {
            // A few ticks over, so that a client that began late gets there too.
            case CLIMB -> run.ticks > CLIMBED * now.arg + 4 || arms(p) > 0.4f;
            case HANG -> {
                Fighting.breath(p, (0.0016f + p.getArmorValue() * 0.00005f) * (1 + 3 * arms(p)));
                yield Vitals.get(p, "vital.oxygen") >= SPENT || arms(p) > 0.6f;
            }
            case RISE -> run.ticks >= SITS + WEAKLY * weak(p);
            default -> false;
        };
    }

    /** Both sides, every tick, for every player. */
    static void tick(Player p) {
        var runs = RUNS.get(p.level().isClientSide ? 1 : 0);
        var now = of(p);
        if (now == null) {
            if (runs.remove(p) != null) {
                p.setForcedPose(null);
                p.refreshDimensions();
            }
            return;
        }
        var run = runs.computeIfAbsent(p, k -> new Run());
        if (run.since != now.since || run.kind != now.kind || run.from == null) {
            run.since = now.since;
            run.kind = now.kind;
            run.from = p.position();
            run.ticks = 0;
            p.setForcedPose(Pose.STANDING);
            p.refreshDimensions();
        }
        run.ticks++;
        if (p instanceof ServerPlayer server) {
            if (ends(server, now, run)) {
                if (now.kind == HANG && Vitals.get(p, "vital.oxygen") >= SPENT) p.displayClientMessage(Component.translatable("realhumancraft.climb.spent"), true);
                stop(p);
                return;
            }
            if (now.kind == LOWER && run.ticks >= CLIMBED * now.arg) {
                begin(p, new Perch(HANG, p.level().getGameTime(), now.edge, now.yaw, 1, 0));
                return;
            }
            // Sitting is rest.
            if (now.kind == SIT && run.ticks > SITS && Vitals.get(p, "vital.oxygen") > 0) {
                var state = Injuries.copy(Injuries.of(p));
                state.merge("vital.oxygen", -0.0015f, (a, b) -> Math.max(0, a + b));
                p.setData(Injuries.STATE, state);
            }
        }
        // Others are moved by what the server says of them.
        if (now.kind == SIT || now.kind == RISE) return;
        if (p.level().isClientSide && !p.isLocalPlayer()) {
            p.yBodyRot = now.yaw;
            return;
        }
        p.yBodyRot = now.yaw;
        Vec3 to = null;
        double u = run.ticks / now.arg;
        if (now.kind == CLIMB) {
            to = now.climbing(run.from, Math.min(u, CLIMBED));
            // No room to stand up there: stay low until out.
            if (u > UP && !clear(p, now.climbing(run.from, CLIMBED), 1.8)) p.setForcedPose(Pose.CROUCHING);
        } else if (now.kind == LOWER) {
            to = now.lowering(run.from, Math.min(u, CLIMBED));
        } else {
            var hang = now.flush(p.position()).with(Direction.Axis.Y, now.edge.y - HANGS);
            if (now.dir != 0 && run.ticks > 8) {
                var way = now.facing();
                var next = hang.add(-way.getStepZ() * 0.035 * now.dir, 0, way.getStepX() * 0.035 * now.dir);
                var rim = next.add(way.getStepX() * (FLUSH + 0.05), 0, way.getStepZ() * (FLUSH + 0.05));
                if (clear(p, next, 1.8) && !p.level().noCollision(p, new AABB(rim.x - 0.03, now.edge.y - 0.2, rim.z - 0.03, rim.x + 0.03, now.edge.y - 0.02, rim.z + 0.03))) hang = next;
            }
            to = p.position().lerp(hang, run.ticks < 8 ? 0.45 : 1);
        }
        p.setPos(to);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
    }
}
