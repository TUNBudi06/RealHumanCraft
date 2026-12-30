package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Throwing by hand: what can be thrown, the flight (one function for the thing in the air and for the line the thrower
 * sees, so the line never lies) and what the server does with a client's "winding up", "now" and "never mind".
 */
final class Throws {
    /** Small things that are thrown: stones, bricks, bottles, torches. Data packs add to it. */
    static final TagKey<Item> SMALL = TagKey.create(Registries.ITEM, Injuries.id("throwable"));

    /** Blocks per tick at full strength and the fall per tick; a trident flies as Minecraft's own does. */
    enum Kind {
        KNIFE(1.6, 0.05), AXE(1.3, 0.055), SPEAR(1.7, 0.05), STONE(1.4, 0.05), BOTTLE(1.2, 0.05), TRIDENT(2.5, 0.05);

        final double speed, gravity;

        Kind(double speed, double gravity) {
            this.speed = speed;
            this.gravity = gravity;
        }

        boolean sharp() {
            return this == KNIFE || this == AXE || this == SPEAR || this == TRIDENT;
        }
    }

    /** Ticks to wind fully, and the fewest before anything leaves the hand; the swing until it does. */
    static final int FULL = 20, LEAST = 4, SWING = 3;
    private static final double DRAG = 0.99, WET = 0.8;

    static Kind kind(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof TridentItem) return Kind.TRIDENT;
        if (stack.is(SMALL)) return stack.is(net.minecraft.world.item.Items.GLASS_BOTTLE) ? Kind.BOTTLE : Kind.STONE;
        return switch (Fighting.Arm.of(stack)) {
            case KNIFE -> Kind.KNIFE;
            case AXE -> Kind.AXE;
            case SPEAR -> Kind.SPEAR;
            default -> null;
        };
    }

    /** What both sides know of whether this player can throw what is in the main hand. */
    static boolean can(Player player) {
        var stack = player.getMainHandItem();
        var kind = kind(stack);
        if (kind == null || !Fighting.enabled() || player.isSpectator() || Vitals.down(player) || Vitals.out(player) || Carry.by(player) != null
                || Grapple.occupied(player) || Vitals.armLost(player, player.getMainArm()) || player.getCooldowns().isOnCooldown(stack.getItem())) return false;
        // Riptide throws the one who holds it: that stays Minecraft's.
        return kind != Kind.TRIDENT || EnchantmentHelper.getTridentSpinAttackStrength(stack, player) <= 0;
    }

    /**
     * Whether pressing the use key winds up a throw here, or belongs to what Minecraft would do with it. A block or
     * someone peaceful in view, or a shield, bow or food in the other hand, keep the key; sneaking takes it back for
     * blades and spears.
     */
    static boolean takes(Player player, HitResult aimed) {
        if (!can(player)) return false;
        var kind = kind(player.getMainHandItem());
        if (player.isShiftKeyDown() && kind.sharp()) return true;
        if (aimed instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) return false;
        if (aimed instanceof net.minecraft.world.phys.EntityHitResult hit && !(hit.getEntity() instanceof net.minecraft.world.entity.monster.Enemy || hit.getEntity() instanceof Player)) return false;
        var other = player.getOffhandItem();
        if (other.getUseAnimation() != UseAnim.NONE) return false;
        // A bottle looking at water is for filling.
        if (kind == Kind.BOTTLE) {
            var from = player.getEyePosition();
            var at = player.level().clip(new ClipContext(from, from.add(player.getLookAngle().scale(player.blockInteractionRange())), ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
            if (player.level().getFluidState(at.getBlockPos()).is(FluidTags.WATER)) return false;
        }
        return true;
    }

    /** How badly someone throws, 0 to 1: everything that spoils a blow, and a hurt throwing arm most of all. */
    static float clumsy(LivingEntity body) {
        float arm = Vitals.limp(body, body.getMainArm() == HumanoidArm.RIGHT ? "right" : "left");
        return Mth.clamp(Math.max(Fighting.clumsy(body), arm * 1.6f), 0, 1);
    }

    /** How far the aim wanders, in degrees, after {@code ticks} of holding: little at first, more the longer and the worse. */
    static float sway(float ticks, float clumsy) {
        float long_ = Mth.clamp((ticks - FULL) / 60, 0, 1);
        return 0.25f + 4 * clumsy + 2.5f * long_;
    }

    /** Where the aim has wandered to at this moment, as yaw and pitch in degrees. */
    static float[] wander(float ticks, float clumsy) {
        float amp = sway(ticks, clumsy);
        return new float[] {amp * (0.65f * Mth.sin(ticks * 0.13f) + 0.35f * Mth.sin(ticks * 0.37f)), amp * 0.8f * Mth.sin(ticks * 0.17f + 1.3f)};
    }

    static double speed(Kind kind, float charge, float clumsy) {
        return kind.speed * (0.35 + 0.65 * charge) * (1 - 0.35 * clumsy);
    }

    /** Where the thing leaves the hand: beside and a little under the eyes, on the side of the arm that throws. */
    static Vec3 hand(Player player, float yaw) {
        double side = player.getMainArm() == HumanoidArm.RIGHT ? 0.3 : -0.3, r = yaw * Mth.DEG_TO_RAD;
        return player.getEyePosition().add(-Math.cos(r) * side - Math.sin(r) * 0.25, -0.08, -Math.sin(r) * side + Math.cos(r) * 0.25);
    }

    /** The velocity it leaves with: from the hand to where the eyes look, far out. */
    static Vec3 velocity(Player player, float yaw, float pitch, double speed) {
        var to = player.getEyePosition().add(Vec3.directionFromRotation(pitch, yaw).scale(16));
        return to.subtract(hand(player, yaw)).normalize().scale(speed);
    }

    /** The velocity one tick on. The thing moves first and slows after, as Minecraft's arrows do. */
    static Vec3 next(Vec3 v, Kind kind, boolean wet) {
        return v.scale(wet && kind != Kind.TRIDENT ? WET : DRAG).add(0, -kind.gravity, 0);
    }

    /** What a flight meets: a body and the part of it, or a block. */
    record Met(Entity who, String region, Vec3 at, BlockHitResult block) {}

    /** The first thing between two places, or null. {@code box} goes by the box around a body, as a trident does. */
    static Met meet(Level level, Vec3 from, Vec3 to, Entity thrown, Entity thrower, boolean box) {
        var wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, thrown));
        var end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
        var way = end.subtract(from);
        Met first = null;
        double near = 2;
        for (var body : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.5),
                e -> e != thrower && !e.isSpectator() && !e.isRemoved() && (e.isAlive() || Fallen.of(e) != null))) {
            var anatomy = box ? null : Anatomy.of(body);
            float[] all = anatomy == null ? null : Hitboxes.boxes(body, anatomy);
            if (all == null) {
                var hit = body.getBoundingBox().inflate(box ? 0.3 : 0.1).clip(from, end).orElse(null);
                double along = hit == null ? 2 : from.distanceTo(hit) / Math.max(1e-6, way.length());
                if (along < near) {
                    near = along;
                    first = new Met(body, null, hit, null);
                }
                continue;
            }
            var start = from.subtract(body.position());
            for (int r = 0; r < anatomy.regions().size(); r++) {
                if (Vitals.get(body, anatomy.regions().get(r) + ".lost") > 0) continue;
                double along = Hitboxes.entry(all, r, start, way, 1, 0.08f);
                if (along >= 0 && along < near) {
                    near = along;
                    first = new Met(body, anatomy.regions().get(r), from.add(way.scale(along)), null);
                }
            }
        }
        if (first == null && wall.getType() != HitResult.Type.MISS) return new Met(null, null, wall.getLocation(), wall);
        return first;
    }

    /** Where a thing flies from here to the first body or block, tick by tick; the line a thrower is shown. */
    static java.util.List<Vec3> path(Entity thrower, Kind kind, Vec3 at, Vec3 v) {
        var level = thrower.level();
        java.util.List<Vec3> path = new java.util.ArrayList<>();
        path.add(at);
        for (int i = 0; i < 100; i++) {
            var to = at.add(v);
            var met = meet(level, at, to, thrower, thrower, kind == Kind.TRIDENT);
            if (met != null) {
                path.add(met.at());
                break;
            }
            path.add(to);
            boolean wet = level.getFluidState(net.minecraft.core.BlockPos.containing(to)).is(FluidTags.WATER);
            at = to;
            v = next(v, kind, wet);
        }
        return path;
    }

    // --- The wire ------------------------------------------------------------

    static final int WIND = 0, THROW = 1, CANCEL = 2;

    record Toss(int what, float yaw, float pitch, float charge) implements CustomPacketPayload {
        static final Type<Toss> TYPE = new Type<>(Injuries.id("toss"));
        static final StreamCodec<ByteBuf, Toss> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Toss::what,
                ByteBufCodecs.FLOAT, Toss::yaw, ByteBufCodecs.FLOAT, Toss::pitch, ByteBufCodecs.FLOAT, Toss::charge, Toss::new);

        @Override
        public Type<Toss> type() {
            return TYPE;
        }
    }

    // --- Server --------------------------------------------------------------

    private static final class Wind {
        final ItemStack stack;
        final long since;
        /** When the thing leaves the hand, or 0 while the arm is still drawn back. */
        long release;
        float yaw, pitch, charge;

        Wind(ItemStack stack, long since) {
            this.stack = stack;
            this.since = since;
        }
    }

    private static final Map<ServerPlayer, Wind> WINDS = new HashMap<>();

    static void clear() {
        WINDS.clear();
    }

    static boolean winding(LivingEntity body) {
        return WINDS.containsKey(body);
    }

    static void toss(ServerPlayer player, Toss toss) {
        var wind = WINDS.get(player);
        long now = player.level().getGameTime();
        if (toss.what == WIND) {
            if (wind != null || !can(player) || Fighting.busy(player) || Actions.busy(player)) return;
            var stack = player.getMainHandItem();
            WINDS.put(player, new Wind(stack, now));
            Posture.set(player, new Posture(Posture.AIM, -1, now, 0, 0, 0, 0));
            return;
        }
        if (wind == null || wind.release != 0) return;
        if (toss.what == CANCEL) {
            stop(player);
            return;
        }
        if (toss.what != THROW || now - wind.since < LEAST || !Float.isFinite(toss.yaw + toss.pitch + toss.charge)) return;
        // Never more strength than the time held gives, and never further off the look than the aim can wander.
        float held = now - wind.since, most = 1.5f * sway(held + 10, clumsy(player)) + 2;
        wind.charge = Mth.clamp(toss.charge, 0, Math.min(1, (held + 2) / FULL));
        wind.yaw = player.getYRot() + Mth.clamp(Mth.wrapDegrees(toss.yaw - player.getYRot()), -most, most);
        wind.pitch = Mth.clamp(player.getXRot() + Mth.clamp(toss.pitch - player.getXRot(), -most, most), -90, 90);
        wind.release = now + SWING;
        Posture.set(player, new Posture(Posture.HURL, -1, now, 0, wind.charge, 0, 0));
    }

    private static void stop(ServerPlayer player) {
        if (WINDS.remove(player) != null) Posture.clear(player, Posture.AIM, Posture.HURL);
    }

    static void tick(MinecraftServer server) {
        if (WINDS.isEmpty()) return;
        for (var entry : java.util.List.copyOf(WINDS.entrySet())) {
            var player = entry.getKey();
            var wind = entry.getValue();
            long now = player.level().getGameTime();
            if (player.isRemoved() || !player.isAlive() || player.getMainHandItem() != wind.stack || !can(player)) stop(player);
            else if (wind.release == 0) {
                // A raised arm tires.
                if (now - wind.since > FULL && (now - wind.since) % 10 == 0) Fighting.breath(player, 0.01f);
            } else if (now == wind.release) launch(player, wind);
            else if (now > wind.release + 12) stop(player);
        }
    }

    /** It leaves the hand: the item moves at once into the one thing that flies. */
    private static void launch(ServerPlayer player, Wind wind) {
        var kind = kind(wind.stack);
        if (kind == null) return;
        var v = velocity(player, wind.yaw, wind.pitch, speed(kind, wind.charge, clumsy(player)));
        var from = hand(player, wind.yaw);
        // A wall between the eyes and the hand: it leaves from the eyes.
        if (player.level().clip(new ClipContext(player.getEyePosition(), from, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) from = player.getEyePosition();
        boolean free = player.getAbilities().instabuild;
        var one = wind.stack.copyWithCount(1);
        // The hand only lets go of what has really entered the world: another mod may refuse it.
        if (kind == Kind.TRIDENT) {
            one.hurtAndBreak(1, player.serverLevel(), player, item -> {});
            if (one.isEmpty()) {
                wind.stack.shrink(1);
                return;
            }
            var trident = new ThrownTrident(player.level(), player, one);
            trident.setPos(from);
            trident.shoot(v.x, v.y, v.z, (float) v.length(), 0);
            trident.pickup = free ? AbstractArrow.Pickup.CREATIVE_ONLY : AbstractArrow.Pickup.ALLOWED;
            if (!player.level().addFreshEntity(trident)) return;
            player.level().playSound(null, trident, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1, 1);
        } else {
            if (!player.level().addFreshEntity(Thrown.of(player, one.copy(), kind, from, v, free))) return;
            player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.4f);
        }
        if (!free) wind.stack.shrink(1);
        // The arm follows through before anything else.
        player.getCooldowns().addCooldown(one.getItem(), 12);
        Fighting.breath(player, 0.03f + 0.03f * wind.charge);
    }

    private Throws() {}
}
