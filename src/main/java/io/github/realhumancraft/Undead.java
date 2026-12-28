package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** Zombies: Rust decides what each one does, this carries it out, and their bites infect. */
final class Undead {
    /** Ticks between two thinks, and how the acts are numbered; must match native/mind/src/zombie.rs. */
    private static final int EVERY = 5, HEAD = 3, ZOMBIE = 8, TARGET = 7, SCENT = 5, OUT = 6;
    private static final int WANDER = 0, CHASE = 1, GRAB = 2, BITE = 3, EAT = 5;
    /** Presses of sneak that break a hold, and ticks before the same zombie can hold again. */
    private static final int STRUGGLES = 3, LET_GO = 40;
    /** Ticks in which washing a bite still helps, and the chance when it is washed at once. */
    private static final int WASHABLE = 1200;
    private static final float WASH_HELPS = 0.8f;
    /** Ticks a loud noise draws them, and blocks it carries. */
    private static final int ECHOES = 600, LOUD = 48, CARRION = 20;
    private static final String[] BITTEN = {"neck", "left_upper_arm", "right_upper_arm", "left_forearm", "right_forearm"};

    private static final class Hold {
        LivingEntity victim;
        int thinks, presses;
        long free;
        boolean down;
    }

    private record Noise(ServerLevel level, Vec3 at, long until) {}

    private record Fresh(long time, int bites) {}

    private static final Map<Zombie, Hold> HOLDS = new WeakHashMap<>();
    private static final Map<LivingEntity, Fresh> UNWASHED = new WeakHashMap<>();
    private static final List<Noise> NOISES = new ArrayList<>();
    /** Set for the length of one bite, so the blow knows what it is. */
    static Zombie biting;
    private static ByteBuffer in = Engine.buffer(1024), out = Engine.buffer(1024);
    static double micros;

    static void clear() {
        HOLDS.clear();
        UNWASHED.clear();
        NOISES.clear();
    }

    /** Explosions, and later gunshots, draw them from far off. */
    static void noise(ServerLevel level, Vec3 at) {
        if (NOISES.size() < 16) NOISES.add(new Noise(level, at, level.getGameTime() + ECHOES));
    }

    static String bitePlace(LivingEntity victim) {
        return BITTEN[victim.getRandom().nextInt(BITTEN.length)];
    }

    /** A bite went through: count it, and at the set number the infection starts where it went in. */
    static void bitten(LivingEntity victim, String region) {
        if (Bodies.of(victim) != Bodies.Kind.FLESH) return;
        var state = Injuries.copy(Injuries.of(victim));
        int bites = (int) (state.getOrDefault("vital.bites", 0f) + 1);
        state.put("vital.bites", (float) bites);
        if (bites >= ServerConfig.ZOMBIE_BITES.get() && !state.containsKey("vital.zombie")) state.put("vital.zombie", 0.01f);
        // The dead patch shows where the infection will start from.
        if (state.containsKey("vital.zombie")) state.merge(region + ".rot", 0.02f, Math::max);
        victim.setData(Injuries.STATE, state);
        UNWASHED.put(victim, new Fresh(victim.level().getGameTime(), bites));
        Vitals.watch(victim);
    }

    /** Water on a fresh bite may undo it, the sooner the likelier. */
    private static void wash(long now) {
        UNWASHED.entrySet().removeIf(e -> {
            var victim = e.getKey();
            long age = now - e.getValue().time;
            if (!victim.isAlive() || age > WASHABLE) return true;
            if (!victim.isInWaterOrRain()) return false;
            if (victim.getRandom().nextFloat() < WASH_HELPS * (1 - age / (float) WASHABLE)) {
                var state = Injuries.copy(Injuries.of(victim));
                float bites = Math.max(0, state.getOrDefault("vital.bites", 0f) - 1);
                state.put("vital.bites", bites);
                if (bites < ServerConfig.ZOMBIE_BITES.get() && state.getOrDefault("vital.zombie", 0f) < 0.05f) {
                    state.remove("vital.zombie");
                    state.keySet().removeIf(k -> k.endsWith(".rot"));
                }
                victim.setData(Injuries.STATE, state);
            }
            return true;
        });
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        struggle(now);
        if (server.getTickCount() % EVERY != 0) return;
        wash(now);
        NOISES.removeIf(n -> n.until < now);
        if (!ServerConfig.ZOMBIE_AI.get() || !Engine.Part.MIND.ready()) {
            HOLDS.clear();
            return;
        }
        long start = System.nanoTime();
        for (var level : server.getAllLevels()) think(level, now);
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * 0.1;
    }

    /** Pressing sneak again and again, or hitting the zombie, gets you loose. */
    private static void struggle(long now) {
        for (var e : HOLDS.entrySet()) {
            var hold = e.getValue();
            if (hold.victim == null) continue;
            if (hold.victim instanceof Player p) {
                if (p.isShiftKeyDown() && !hold.down) hold.presses++;
                hold.down = p.isShiftKeyDown();
            }
            if (hold.presses < STRUGGLES && e.getKey().hurtTime == 0) continue;
            e.getKey().knockback(0.5, hold.victim.getX() - e.getKey().getX(), hold.victim.getZ() - e.getKey().getZ());
            hold.victim = null;
            hold.thinks = 0;
            hold.free = now + LET_GO;
        }
    }

    private static void think(ServerLevel level, long now) {
        var zombies = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Zombie.class), z -> z.isAlive() && !z.isNoAi() && !z.goalSelector.getAvailableGoals().isEmpty());
        if (zombies.isEmpty()) return;
        List<LivingEntity> targets = new ArrayList<>();
        for (var p : level.players()) if (p.isAlive() && !p.isCreative() && !p.isSpectator()) targets.add(p);
        targets.addAll(level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Villager.class), v -> v.isAlive()));
        List<float[]> scents = new ArrayList<>();
        List<LivingEntity> dead = new ArrayList<>();
        for (var body : Fallen.ALL.keySet()) {
            if (body.level() != level || body.isAlive() || body instanceof Zombie || Bodies.of(body) != Bodies.Kind.FLESH || Vitals.get(body, Rot.ROT) > 0.6f) continue;
            scents.add(new float[] {(float) body.getX(), (float) body.getY(), (float) body.getZ(), CARRION, 1});
            dead.add(body);
        }
        for (var n : NOISES) if (n.level == level) scents.add(new float[] {(float) n.at.x, (float) n.at.y, (float) n.at.z, LOUD, 0});

        int used = HEAD + zombies.size() * ZOMBIE + targets.size() * TARGET + scents.size() * SCENT;
        if (in.capacity() < used * 4) in = Engine.buffer(used * 2);
        if (out.capacity() < zombies.size() * OUT * 4) out = Engine.buffer(zombies.size() * OUT * 2);
        var f = in.asFloatBuffer();
        f.put(zombies.size()).put(targets.size()).put(scents.size());
        for (var z : zombies) {
            var hold = HOLDS.get(z);
            int held = hold == null || hold.victim == null ? -1 : targets.indexOf(hold.victim);
            boolean legs = Injuries.of(z).keySet().stream().anyMatch(k -> (k.endsWith("_thigh.lost") || k.endsWith("_shin.lost")));
            f.put((float) z.getX()).put((float) z.getY()).put((float) z.getZ()).put(held < 0 ? 0 : hold.thinks).put(held).put(legs ? 1 : 0).put(z.isInWater() ? 1 : 0)
                    .put(level.getBrightness(LightLayer.BLOCK, z.blockPosition()));
        }
        for (var t : targets) {
            float bleeds = 0;
            for (var e : Injuries.of(t).entrySet()) if (e.getKey().endsWith(".bleed")) bleeds += e.getValue();
            f.put((float) t.getX()).put((float) t.getY()).put((float) t.getZ()).put(Math.min(1, bleeds)).put(Vitals.out(t) ? 1 : 0)
                    .put(t.isSprinting() || t.swinging ? 1 : 0).put(t.isShiftKeyDown() ? 1 : 0);
        }
        for (var s : scents) f.put(s);
        int written = NativeEngine.mindThink(in, used, out, zombies.size() * OUT);
        if (written < 0) {
            Engine.Part.MIND.failed(written);
            return;
        }
        var o = out.asFloatBuffer();
        for (int i = 0; i < zombies.size(); i++) {
            int at = i * OUT, act = (int) o.get(at), who = (int) o.get(at + 5);
            carry(zombies.get(i), act, new Vec3(o.get(at + 1), o.get(at + 2), o.get(at + 3)), o.get(at + 4), who < 0 ? null : targets.get(who), dead, now);
        }
    }

    private static void carry(Zombie z, int act, Vec3 goal, float speed, LivingEntity target, List<LivingEntity> dead, long now) {
        pace(z, act == WANDER ? 1 : speed);
        var hold = HOLDS.get(z);
        if (act == GRAB || act == BITE) {
            if (hold == null) HOLDS.put(z, hold = new Hold());
            if (now < hold.free) return;
            if (hold.victim != target) grab(z, target, hold);
            hold.thinks++;
            z.getNavigation().stop();
            z.getLookControl().setLookAt(target);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, EVERY * 2, 3, false, false));
            if (act == BITE) {
                bite(z, target);
                hold.thinks = 0;
                hold.free = now + LET_GO;
                hold.victim = null;
            }
            return;
        }
        if (hold != null) hold.victim = null;
        // Seen, or given away by noise or blood; otherwise it only walks to where it last was.
        if (act == CHASE && (z.getSensing().hasLineOfSight(target) || target.isSprinting())) z.setTarget(target);
        else if (act != WANDER && z.getTarget() == null) z.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
        if (act == EAT) eat(z, goal, dead);
    }

    private static void pace(Zombie z, float speed) {
        var id = Injuries.id("mind");
        var walk = z.getAttribute(Attributes.MOVEMENT_SPEED);
        if (walk == null) return;
        if (speed == 1) walk.removeModifier(id);
        else walk.addOrUpdateTransientModifier(new AttributeModifier(id, speed - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Fingers dig into an arm: bruises and scratches. */
    private static void grab(Zombie z, LivingEntity target, Hold hold) {
        hold.victim = target;
        hold.thinks = hold.presses = 0;
        String arm = target.getRandom().nextBoolean() ? "left_forearm" : "right_forearm";
        Injuries.hit(target, new Injuries.Blow(Injuries.Kind.BLUNT, 0.5f * target.getMaxHealth() / 20, arm, z.getEyePosition(), null, null, true));
        z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (target instanceof Player p) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("realhumancraft.grabbed"), true);
    }

    private static void bite(Zombie z, LivingEntity target) {
        z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        z.level().playSound(null, target.blockPosition(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE, 1, 0.6f);
        biting = z;
        target.invulnerableTime = 0;
        target.hurt(z.damageSources().mobAttack(z), 3);
        biting = null;
    }

    /** The dead lose flesh to them, and now and then a limb. */
    private static void eat(Zombie z, Vec3 at, List<LivingEntity> dead) {
        for (var body : dead) {
            if (body.position().distanceToSqr(at) > 1) continue;
            z.getNavigation().stop();
            z.getLookControl().setLookAt(body);
            if (z.getRandom().nextInt(8) != 0) return;
            z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            z.level().playSound(null, body.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 1, 0.5f);
            Fallen.mark(body, Rot.ROT, Math.min(1, Vitals.get(body, Rot.ROT) + 0.02f));
            if (z.getRandom().nextInt(4) == 0) BodySimCommand.sever(body, BITTEN[1 + z.getRandom().nextInt(4)]);
            return;
        }
    }

    private Undead() {}
}
