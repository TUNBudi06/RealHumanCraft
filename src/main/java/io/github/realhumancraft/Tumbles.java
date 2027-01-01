package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What takes people off their feet while they live: blows, steps and jammed bodies on the run, crashes, sand, and bad
 * dreams. Whatever can give way (bodies, creatures, items) is pushed aside instead and only makes one stagger.
 */
final class Tumbles {
    /** Damage (of 20) from which a blow on a leg stops a runner, and from which a blow or blast can knock anyone over. */
    private static final float LEG = 1.5f, PUSH = 5, BLAST = 4;
    /** Chance for each point of damage above PUSH, and with a running start or for weak legs. */
    private static final float EACH = 0.09f, START = 0.2f, WEAK = 0.4f;
    /** Chance to stumble over a body that is jammed, and how much more in the dark or in fear. */
    private static final float JAMMED = 0.3f, DARK = 2.2f, FEAR = 1.6f;
    /** Chance to trip on each step up at a run; the self-test of the server makes it certain. */
    static float step = 0.01f;
    /** Height of a step that can catch a foot: from a slab or stair to a whole block. */
    private static final double LOW = 0.4, HIGH = 1.1;
    /** Ticks a stagger slows, and the share of speed it takes. */
    private static final int STAGGERS = 10;
    private static final float SLOWED = 0.35f;
    private static final ResourceLocation STAGGER = Injuries.id("stagger");
    /** A foot meets a body this near its middle. */
    private static final double NEAR = 0.45;
    /** Ticks before the same person can stumble again, and before a blow can knock over someone who just got up. */
    private static final int CAREFUL = 40, STEADY = 100;
    /** Speed of a vehicle in blocks per tick that throws people off when it is suddenly gone. */
    private static final double CRASH = 0.33;
    /** Chance in each check that fever or a bad dream throws a sleeper out of bed, or that one rolls over an edge. */
    private static final float DREAM = 0.02f, EDGE = 0.06f;
    private static final int SLEEP_CHECK = 60;
    /** A block that falls faster than this (blocks per tick) takes people down. */
    private static final double HEAVY = 0.35;

    private static final Map<LivingEntity, Integer> TRIED = new WeakHashMap<>(), DOWN = new WeakHashMap<>(), SHAKEN = new WeakHashMap<>();
    /** Height of the ground last stood on. */
    private static final Map<LivingEntity, Double> GROUND = new WeakHashMap<>();
    private static final Map<LivingEntity, Ride> RIDES = new WeakHashMap<>();
    private static final List<FallingBlockEntity> BLOCKS = new ArrayList<>();

    /** How fast the vehicle of someone was lately, and for how many ticks it has stood. */
    private record Ride(Vec3 last, Vec3 fast, int stood) {}

    // --- Blows --------------------------------------------------------------

    /** A blow has landed on someone who will survive it. */
    static void afterHit(LivingEntity victim, DamageSource source, Injuries.Blow blow, Injuries.Result result) {
        float damage = blow.damage() * 20 / victim.getMaxHealth();
        if (victim.getVehicle() instanceof Wheelchair chair) {
            if (damage >= Wheelchair.HARD && blow.kind() != Injuries.Kind.BURN) chair.tip(victim.position().subtract(source.getSourcePosition() == null ? victim.position() : source.getSourcePosition()).multiply(1, 0, 1).normalize().scale(0.2));
            return;
        }
        if (!ServerConfig.TUMBLES.get() || blow.kind() == Injuries.Kind.BURN || blow.kind() == Injuries.Kind.FALL || !person(victim)) return;
        var random = victim.getRandom();
        boolean leg = result.region().contains("thigh") || result.region().contains("shin");
        if (leg && damage >= LEG && Dying.runs(victim)) {
            fall(victim, DeathPayload.Manner.TRIP, Orders.speed(victim).scale(0.05), Orders.Act.CLUTCH, result.region());
            return;
        }
        if (blow.kind() == Injuries.Kind.BLAST) {
            if (damage >= BLAST) fall(victim, DeathPayload.Manner.LIMP, victim.getDeltaMovement(), Orders.Act.GUARD, "");
            return;
        }
        boolean golem = source.getDirectEntity() != null && source.getDirectEntity().getType() == EntityType.IRON_GOLEM;
        if (!golem && (leg || result.region().contains("arm")) || !(source.getDirectEntity() instanceof LivingEntity attacker) || victim.tickCount - DOWN.getOrDefault(victim, -STEADY) < STEADY) return;
        float chance = golem ? 1 : damage < PUSH / 2 ? 0 : (damage - PUSH) * EACH + (attacker.isSprinting() ? START : 0);
        if (chance <= 0 || random.nextFloat() > chance + WEAK * Vitals.get(victim, "vital.weak")) return;
        Vec3 away = victim.position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
        fall(victim, DeathPayload.Manner.LIMP, away.scale(Math.min(0.42, 0.16 + damage * 0.018)).add(0, 0.12, 0), Orders.Act.GUARD, result.region());
    }

    /** Mobs keep their balance: with every arrow in the leg stopping them, there would be no danger left. */
    private static boolean person(LivingEntity e) {
        return e instanceof Player || e instanceof AbstractVillager;
    }

    static void fall(LivingEntity body, DeathPayload.Manner manner, Vec3 speed, Orders.Act act, String wound) {
        var how = DeathPayload.quiet(body, manner).pushed(speed, DeathPayload.NONE, body.position(), Vec3.ZERO, 0).acting(manner, act, wound, 0.75f, 1.6f);
        if (Fallen.tumble(body, how)) DOWN.put(body, body.tickCount);
    }

    // --- Each tick ----------------------------------------------------------

    static void tick(MinecraftServer server) {
        SHAKEN.forEach((body, since) -> {
            if (body.tickCount - since >= STAGGERS) body.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(STAGGER);
        });
        if (!ServerConfig.TUMBLES.get()) return;
        for (var player : server.getPlayerList().getPlayers()) {
            crash(player);
            if (player.isSleeping() && player.tickCount % SLEEP_CHECK == 0) sleep(player);
        }
        for (var level : server.getAllLevels()) {
            for (var e : level.getEntities(EntityTypeTest.forClass(LivingEntity.class), e -> e.onGround() && walker(e))) walk(e);
        }
        for (var f : List.copyOf(Fallen.ALL.values())) {
            if (f.id < 0 || Carry.of(f.body) != null) continue;
            for (var e : f.body.level().getEntitiesOfClass(LivingEntity.class, new AABB(f.at(0), f.at(0)).inflate(NEAR, 0.3, NEAR), e -> e != f.body && e.onGround() && Orders.walks(e) && walker(e))) trod(e, f);
        }
        if (server.getTickCount() % SLEEP_CHECK == 0) for (var level : server.getAllLevels()) villagers(level);
        BLOCKS.removeIf(b -> b.isRemoved() || !buries(b));
    }

    /** Those who walk on two legs like people. */
    private static boolean walker(LivingEntity e) {
        return person(e) || Gait.likePerson(e);
    }

    /** Items fly off the feet, a runner bumps into creatures, and a step up can catch a foot. */
    private static void walk(LivingEntity body) {
        Double before = GROUND.put(body, body.getY());
        if (!Orders.walks(body)) return;
        boolean runs = Dying.runs(body);
        Vec3 way = Orders.speed(body).scale(0.05);
        for (var item : body.level().getEntitiesOfClass(ItemEntity.class, body.getBoundingBox(), ItemEntity::onGround)) {
            item.setDeltaMovement(way.x, 0.1, way.z);
            item.hasImpulse = true;
            if (runs) stagger(body);
        }
        if (!runs) return;
        // Minecraft itself pushes the creature.
        if (!body.level().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox(), e -> e != body && e.isAlive() && !e.isSpectator() && !Vitals.limp(e)).isEmpty()) stagger(body);
        if (before != null && body.getY() - before > LOW && body.getY() - before < HIGH) stumble(body, step);
    }

    /** The ragdoll itself is pushed by whoever walks through it, see Orders; only one that can't give way can trip. */
    private static void trod(LivingEntity walker, Fallen f) {
        if (Dying.runs(walker) && f.jammed(Orders.speed(walker).multiply(1, 0, 1).normalize())) stumble(walker, JAMMED);
        else stagger(walker);
    }

    /** Caught for a moment, and on. */
    private static void stagger(LivingEntity body) {
        if (body.tickCount - SHAKEN.getOrDefault(body, -CAREFUL) < CAREFUL) return;
        SHAKEN.put(body, body.tickCount);
        body.getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(STAGGER, -SLOWED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        Vitals.react(body, body.getRandom().nextBoolean() ? "hit_left_leg" : "hit_right_leg");
    }

    private static void stumble(LivingEntity body, float chance) {
        if (body.tickCount - TRIED.getOrDefault(body, -CAREFUL) < CAREFUL) return;
        TRIED.put(body, body.tickCount);
        if (body.level().getMaxLocalRawBrightness(body.blockPosition()) < 6) chance *= DARK;
        if (body.getLastHurtByMob() != null && body.tickCount - body.getLastHurtByMobTimestamp() < 100) chance *= FEAR;
        if (body.getRandom().nextFloat() < chance) fall(body, DeathPayload.Manner.TRIP, Orders.speed(body).scale(0.05), Orders.Act.GUARD, "");
    }

    /** Everyone in a vehicle flies on when it runs into something. */
    private static void crash(ServerPlayer player) {
        var vehicle = player.getRootVehicle();
        if (vehicle == player) {
            RIDES.remove(player);
            return;
        }
        var was = RIDES.get(player);
        Vec3 way = was == null ? Vec3.ZERO : vehicle.position().subtract(was.last).multiply(1, 0, 1);
        // Nobody drives that fast; that was a teleport.
        if (way.length() > 3) way = Vec3.ZERO;
        boolean stands = way.length() < 0.06;
        // A player's vehicle moves by packet, so one tick without any proves nothing.
        var now = new Ride(vehicle.position(), was == null ? Vec3.ZERO : stands ? was.fast : was.fast.lerp(way, 0.5), stands && was != null ? was.stood + 1 : 0);
        RIDES.put(player, now);
        if (now.stood != 3) return;
        RIDES.put(player, new Ride(vehicle.position(), Vec3.ZERO, 0));
        if (now.fast.length() < CRASH) return;
        thrown(vehicle, now.fast);
    }

    static void thrown(Entity vehicle, Vec3 speed) {
        for (var rider : List.copyOf(vehicle.getPassengers())) {
            if (!(rider instanceof LivingEntity body)) continue;
            body.stopRiding();
            body.setPos(vehicle.getX(), vehicle.getY() + 0.4, vehicle.getZ());
            fall(body, DeathPayload.Manner.TRIP, speed.scale(0.9).add(0, 0.18, 0), Orders.Act.GUARD, "");
        }
    }

    private static void villagers(ServerLevel level) {
        for (var v : level.getEntities(EntityTypeTest.forClass(AbstractVillager.class), LivingEntity::isSleeping)) sleep(v);
    }

    /** Fever and dreams throw sleepers about, and next to an edge nobody should turn over. */
    private static void sleep(LivingEntity body) {
        if (Undead.abed(body)) return;
        float restless = DREAM * (1 + 6 * Vitals.get(body, "vital.fever") + 3 * Vitals.get(body, "vital.pain"));
        Direction out = null;
        boolean deep = false;
        for (var side : Direction.Plane.HORIZONTAL) {
            var next = body.blockPosition().relative(side);
            if (!open(body, next)) continue;
            boolean edge = open(body, next.below()) && open(body, next.below(2));
            if (out == null || edge && !deep) out = side;
            deep |= edge;
        }
        if (out == null || body.getRandom().nextFloat() > restless + (deep ? EDGE : 0)) return;
        body.stopSleeping();
        body.setPos(Vec3.atBottomCenterOf(body.blockPosition()).add(out.getStepX() * 0.75, 0.6, out.getStepZ() * 0.75));
        fall(body, DeathPayload.Manner.LIMP, new Vec3(out.getStepX() * 0.08, 0, out.getStepZ() * 0.08), Orders.Act.GUARD, "");
    }

    private static boolean open(LivingEntity body, BlockPos pos) {
        return body.level().getBlockState(pos).getCollisionShape(body.level(), pos).isEmpty();
    }

    // --- Buried -------------------------------------------------------------

    static void onFallingBlock(FallingBlockEntity block) {
        BLOCKS.add(block);
    }

    /** False once the block has hit someone or lies there. */
    private static boolean buries(FallingBlockEntity block) {
        double speed = -block.getDeltaMovement().y;
        if (speed < HEAVY) return true;
        for (var body : block.level().getEntitiesOfClass(LivingEntity.class, block.getBoundingBox().expandTowards(0, -speed, 0), e -> e.isAlive() && !e.isSpectator() && !(e instanceof Player p && p.getAbilities().invulnerable))) {
            Injuries.hit(body, new Injuries.Blow(Injuries.Kind.BLUNT, (float) (speed * 5) * body.getMaxHealth() / 20, body.getRandom().nextInt(3) == 0 ? "head" : "chest", null, null));
            fall(body, DeathPayload.Manner.LIMP, new Vec3(0, -0.1, 0), Orders.Act.GUARD, "");
            if (Fallen.of(body) instanceof Fallen f) f.pin(block);
            return false;
        }
        return true;
    }

    static void clear() {
        BLOCKS.clear();
        RIDES.clear();
        TRIED.clear();
        DOWN.clear();
        SHAKEN.keySet().forEach(body -> body.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(STAGGER));
        SHAKEN.clear();
        GROUND.clear();
    }

    private Tumbles() {}
}
