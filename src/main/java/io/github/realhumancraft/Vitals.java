package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Blood, breath, needs, healing and slow death. Rust does the sums; this hands over the facts and applies the result. */
final class Vitals {
    /** The order matches native/src/vitals.rs. */
    static final List<String> KEYS = List.of("vital.blood", "vital.oxygen", "vital.pain", "vital.trauma", "vital.protein", "vital.carbs",
            "vital.vitamins", "vital.water", "vital.sleep", "vital.out", "vital.concussion", "vital.pulse", "vital.pressure", "vital.hurt",
            "vital.fever", "vital.zombie", "vital.venom", "vital.food", "vital.nausea", "vital.bites",
            "vital.weak", "vital.numb", "vital.adrenaline", "vital.boost", "vital.saline", "vital.transfused",
            "vital.rush", "vital.spent", "vital.fitness", "vital.strength",
            "vital.stinger", "vital.throat", "vital.allergy", "vital.anaphylaxis",
            "vital.anaesthesia", "vital.inhaled", "vital.reversal", "vital.antibiotic", "vital.sepsis");
    /** Rounds between two things that slip from a maimed hand at work, and until a hanging limb tears off on the run. */
    private static final int SLIPS = 60, TEARS = 12;
    /** Set while someone lies on the floor to rest. */
    static final String REST = "vital.rest";
    /** Set while someone who is awake has been knocked over. */
    static final String TUMBLE = "vital.tumble";
    /** Blood on the hands. */
    static final String HANDS = "vital.hands";
    /** Seconds the animation of waking lasts at its usual speed. */
    private static final float WAKING = 4.5f;
    static final Nutrition NOTHING = new Nutrition(0, 0, 0, 0);

    /** Ticks between two rounds. */
    private static final int EVERY = 10;
    /** Rounds between two looks at a creature far from everyone. */
    private static final int FAR_ROUNDS = 4;
    /** Must match HEADER in native/src/vitals.rs. */
    private static final int HEADER = 20;
    private static final String[] CAUSES = {"bled_out", "organ_failure", "suffocated", "blood_poisoning", "zombie_infection"};

    /** Creatures with wounds, and when they last got one; whole ones cost nothing. */
    private static final Map<LivingEntity, Long> WOUNDED = new WeakHashMap<>();
    /** Used again each round, so living costs no new memory. */
    private static final FloatArrayList INPUT = new FloatArrayList();
    private static float[] spare = {};
    private static ByteBuffer in = Engine.buffer(4096), out = Engine.buffer(4096);
    /** Average cost of a round, and the bodies in the last one. */
    static double micros;
    static int count;

    /** The key to lie down on the floor or get up again. */
    record LieDown(boolean down) implements CustomPacketPayload {
        static final Type<LieDown> TYPE = new Type<>(Injuries.id("lie_down"));
        static final StreamCodec<ByteBuf, LieDown> CODEC = ByteBufCodecs.BOOL.map(LieDown::new, LieDown::down);

        @Override
        public Type<LieDown> type() {
            return TYPE;
        }
    }

    // --- Questions about a body; both sides know the answers ----------------

    static float get(LivingEntity entity, String key) {
        return Injuries.of(entity).getOrDefault(key, 0f);
    }

    static boolean out(LivingEntity entity) {
        return get(entity, "vital.out") > 0;
    }

    /** Nothing holds this body up: unconscious, knocked over or carried. It lies there as a ragdoll. */
    static boolean limp(LivingEntity entity) {
        // A wheelchair holds up whoever sits in it.
        return (out(entity) || get(entity, TUMBLE) > 0) && !(entity.getVehicle() instanceof Wheelchair);
    }

    /** Limp, or resting on the floor. */
    static boolean down(LivingEntity entity) {
        return limp(entity) || get(entity, REST) > 0;
    }

    /** 1 for an arm that nothing holds up any more. */
    static float limp(LivingEntity body, String side) {
        float broken = 0;
        for (String part : new String[] {"_upper_arm", "_forearm"}) {
            broken = Math.max(broken, Math.max(get(body, side + part + ".bone"), get(body, side + part + ".muscle")));
            broken = Math.max(broken, get(body, side + part + ".dislocated"));
        }
        return Math.clamp(broken * 2 - 0.5f, 0, 1);
    }

    static boolean armLost(LivingEntity entity, HumanoidArm arm) {
        return armLost(Injuries.of(entity), arm);
    }

    /** Gone, hanging by its skin, or without enough fingers to hold anything. */
    static boolean armLost(Map<String, Float> state, HumanoidArm arm) {
        String side = arm == HumanoidArm.LEFT ? "left" : "right";
        if (Prosthetics.grade(state, side, false) > 0 && !state.containsKey(side + "_upper_arm.hang")) return false;
        return state.containsKey(side + "_forearm.lost") || state.containsKey(side + "_forearm.hang") || state.containsKey(side + "_upper_arm.hang") || fingers(state, side) < 2;
    }

    /** Fingers left on a hand. */
    static int fingers(Map<String, Float> state, String side) {
        return 5 - Integer.bitCount(Math.round(state.getOrDefault(side + "_forearm.digits", 0f) * Limbs.FIVE));
    }

    /** What a hand can't do at all: its owner lies down, or it is gone. */
    static boolean useless(Player player, InteractionHand hand) {
        var arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        return down(player) || out(player) || armLost(player, arm) || Carry.by(player) != null;
    }

    /** Legs that carry nobody. */
    static boolean crawls(LivingEntity entity) {
        return Gait.of(entity).way().low();
    }

    /** An arm that can't help with eating: gone, broken or badly torn. */
    static boolean armHurt(LivingEntity entity) {
        for (String arm : new String[] {"left_upper_arm", "left_forearm", "right_upper_arm", "right_forearm"}) {
            if (get(entity, arm + ".lost") > 0 || get(entity, arm + ".hang") > 0 || get(entity, arm + ".bone") >= 0.5f || get(entity, arm + ".muscle") >= 0.5f || get(entity, arm + ".dislocated") >= 1) return true;
        }
        return false;
    }

    /** Anything worse than a bruise. */
    static boolean injured(LivingEntity entity) {
        return Injuries.of(entity).entrySet().stream()
                .anyMatch(e -> !e.getKey().startsWith("vital.") && !e.getKey().endsWith(".bruise") && !e.getKey().endsWith(".bandage") && !e.getKey().endsWith(".splint") && !e.getKey().endsWith(".tourniquet") && !e.getKey().endsWith(".iodine") && !e.getKey().endsWith(".cast") && !e.getKey().endsWith(".salve") && !e.getKey().endsWith(".tight") && !e.getKey().endsWith(".slack") && !e.getKey().endsWith(".seam") && !e.getKey().endsWith(".numb") && !e.getKey().endsWith(".graft") && !e.getKey().endsWith(".foreign") && !e.getKey().endsWith(".undead") && !e.getKey().equals(Carry.BRACE) && !e.getKey().endsWith(Prosthetics.KEY) && e.getValue() > 0.1f);
    }

    /** How badly someone wants to vomit and sways, 0 to 1. */
    static float sick(LivingEntity entity) {
        return Math.max(get(entity, "vital.venom"), Math.max(get(entity, "vital.food") * 0.8f, get(entity, "vital.nausea") - 0.3f));
    }

    static float worst(LivingEntity entity, String channel) {
        float worst = 0;
        for (var e : Injuries.of(entity).entrySet()) if (e.getKey().endsWith(channel)) worst = Math.max(worst, e.getValue());
        return worst;
    }

    static boolean bleeding(LivingEntity entity) {
        return Injuries.of(entity).entrySet().stream()
                .anyMatch(e -> (e.getKey().endsWith(".bleed") || e.getKey().startsWith("artery")) && e.getValue() > 0.05f);
    }

    /** Empty hands press on the wound as long as their owner stands still. */
    static boolean pressing(LivingEntity entity) {
        return handsFree(entity) && bleeding(entity);
    }

    static boolean handsFree(LivingEntity entity) {
        return entity instanceof Player && !out(entity) && !entity.swinging && !entity.isSleeping()
                && entity.getMainHandItem().isEmpty() && entity.getOffhandItem().isEmpty()
                && !(armLost(entity, HumanoidArm.LEFT) && armLost(entity, HumanoidArm.RIGHT)) && still(entity);
    }

    static boolean still(LivingEntity entity) {
        var body = (entity.level().isClientSide ? BodyBatch.CLIENT : BodyBatch.SERVER).read(entity);
        return body == null || body.speed() < 0.3;
    }

    // --- Time passing -------------------------------------------------------

    /** Keeps an eye on a creature that has just been hurt. */
    static void watch(LivingEntity entity) {
        if (!(entity instanceof Player)) WOUNDED.put(entity, entity.level().getGameTime());
    }

    static Set<LivingEntity> wounded() {
        return WOUNDED.keySet();
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % EVERY != 0) return;
        long start = System.nanoTime();
        List<LivingEntity> bodies = new ArrayList<>(server.getPlayerList().getPlayers()), far = new ArrayList<>();
        WOUNDED.keySet().removeIf(e -> e.isRemoved() || !e.isAlive());
        // Half as much when the computer itself runs out of memory.
        makeRoom(ServerConfig.BODY_MEMORY.get() * 1024L * 1024 / Cost.VITALS.pick(1, 1, 2, 2));
        int round = server.getTickCount() / EVERY, near = Cost.VITALS.pick(Net.FAR_AWAY, 40, 32, 24), every = Cost.VITALS.pick(FAR_ROUNDS, 6, 8, 12);
        for (var e : WOUNDED.keySet()) {
            // Nobody looks at the far ones, so they take longer steps, a part of them each round.
            if (e.level().getNearestPlayer(e, near) != null) bodies.add(e);
            else if ((round + e.getId()) % every == 0) far.add(e);
        }
        live(bodies, EVERY / 20f, -1, NOTHING);
        liveFar(far, EVERY / 20f * every);
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * 0.1;
    }

    /** Far bodies on their way through Rust, and the number to fetch them with. */
    private static Batch away;
    private static int number;

    /** Time passes for them beside the server, and they hear of it a round later. */
    static void liveFar(List<LivingEntity> far, float seconds) {
        if (away != null) {
            int got = Engine.fetch(number, reply(away.room), away.room);
            if (got == 0) return;
            if (got == away.room) finish(away);
            away = null;
        }
        var batch = gather(far, seconds, -1, NOTHING, 0);
        if (batch.jobs.isEmpty()) return;
        count += batch.jobs.size();
        number = Engine.later(in, INPUT.size(), batch.room);
        if (number > 0) {
            away = batch;
            return;
        }
        if (Engine.live(in, INPUT.size(), reply(batch.room), batch.room)) finish(batch);
    }

    /** Lets go of the closed world. */
    static void clear() {
        forget();
        WOUNDED.clear();
        OWED.clear();
        Injuries.forgetOwed();
    }

    /** Rust is being reset: what was on its way through it will not come back, and the bodies are as they were. */
    static void forget() {
        away = null;
        NativeEngine.bodiesForget();
    }

    /** Medicine and food Rust could not be asked about yet: healed, protein, carbs, vitamins, water. */
    private static final Map<LivingEntity, float[]> OWED = new java.util.WeakHashMap<>();

    private static void owe(Batch batch, float healed, Nutrition meal) {
        if (healed == 0 && meal.equals(NOTHING)) return;
        for (var job : batch.jobs) {
            var owed = OWED.computeIfAbsent(job.entity, e -> new float[5]);
            owed[0] += healed;
            owed[1] += meal.protein();
            owed[2] += meal.carbs();
            owed[3] += meal.vitamins();
            owed[4] += meal.water();
        }
    }

    /** Bytes all bodies take in memory, about 16 for each value. */
    static long memory() {
        return WOUNDED.keySet().stream().mapToLong(e -> 200 + 16L * Injuries.of(e).size()).sum();
    }

    /** Creatures nobody hurt for the longest time become well when there are too many. */
    static void makeRoom(long limit) {
        long over = memory() - limit;
        if (over <= 0) return;
        var oldest = WOUNDED.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
        for (var e : oldest) {
            if (over <= 0) break;
            over -= 200 + 16L * Injuries.of(e).size();
            e.removeData(Injuries.STATE);
            WOUNDED.remove(e);
        }
    }

    private record Job(LivingEntity entity, Anatomy anatomy, Map<String, Float> state) {}

    /** @param room floats Rust will answer with */
    private record Batch(List<Job> jobs, int room, float seconds) {}

    /** The body looked at between two rounds, and whether that found it dead. */
    private static LivingEntity settling;
    private static boolean lethal;

    /**
     * What a blow or a potion has just done, without time passing. True if that is the end of it; who asked decides how.
     *
     * @param healed share of all health that medicine gives back
     */
    static boolean settle(LivingEntity body, float healed) {
        var before = settling;
        settling = body;
        lethal = false;
        var batch = gather(List.of(body), 0, -1, NOTHING, healed);
        if (!batch.jobs.isEmpty()) {
            if (Engine.live(in, INPUT.size(), reply(batch.room), batch.room)) finish(batch);
            else owe(batch, healed, NOTHING);
        }
        settling = before;
        return lethal;
    }

    /** Lets {@code seconds} pass. {@code rest} is 0 awake, 1 on the floor, 2 in bed, or -1 to look. */
    static void live(Collection<? extends LivingEntity> entities, float seconds, int rest, Nutrition meal) {
        var batch = gather(entities, seconds, rest, meal, 0);
        count = batch.jobs.size();
        PerfLog.doing(Engine.Part.VITALS, "bodies living through time", null);
        if (count == 0) return;
        if (Engine.live(in, INPUT.size(), reply(batch.room), batch.room)) finish(batch);
        else owe(batch, 0, meal);
    }

    private static final float[] NONE = new float[5];

    /** A dragon's crystals write its number instead of healing it, so they are asked for here. */
    private static float given(LivingEntity body, float seconds) {
        return body instanceof EnderDragon dragon && dragon.nearestCrystal != null ? seconds * 2 / body.getMaxHealth() : 0;
    }

    private static ByteBuffer reply(int room) {
        if (out.capacity() < room * 4) out = Engine.buffer(room * 2);
        return out;
    }

    /** Something has wounded them in the last two seconds; Minecraft forgets it after that. */
    private static boolean inDanger(LivingEntity body) {
        return body.getLastDamageSource() != null && Injuries.kind(body.getLastDamageSource()) != null;
    }

    /** Writes everyone into {@link #in} as Rust reads it. */
    private static Batch gather(Collection<? extends LivingEntity> entities, float seconds, int rest, Nutrition meal, float healed) {
        List<Job> jobs = new ArrayList<>();
        var input = INPUT;
        input.clear();
        int room = 0;
        for (var e : entities) {
            var anatomy = Anatomy.of(e);
            boolean person = e instanceof Player;
            if (anatomy == null || !e.isAlive() || e instanceof Player p && p.getAbilities().invulnerable) continue;
            var state = Injuries.of(e);
            Health.fill(e);
            var owed = OWED.getOrDefault(e, NONE);
            int resting = rest >= 0 ? rest : e.isSleeping() ? 2 : state.containsKey(REST) ? 1 : 0;
            int start = input.size();
            input.addAll(FloatArrayList.of(0, seconds, Health.person(e) && Bodies.of(e) == Bodies.Kind.FLESH ? 1 : Bodies.of(e).number,
                    e.isSprinting() ? 2 : still(e) ? 0 : 1, resting, pressing(e) ? 1 : 0, ServerConfig.HEALING_SPEED.get().floatValue(),
                    healed + owed[0] + given(e, seconds), 0, e.getAirSupply() <= 0 || !e.isSpectator() && Injuries.smothered(e) ? 1 : Grapple.air(e),
                    meal.protein() + owed[1], meal.carbs() + owed[2], meal.vitamins() + owed[3], meal.water() + owed[4], anatomy.regions().size(), anatomy.organs(), ServerConfig.ZOMBIE_MINUTES.get().floatValue() * 60,
                    person && inDanger(e) ? 1 : 0, person && (e.swinging || Carry.by(e) != null) ? 1 : 0, Company.held(e) ? 1 : 0));
            input.addElements(input.size(), anatomy.roles());
            input.addElements(input.size(), anatomy.inner());
            input.addElements(input.size(), anatomy.loads());
            for (String key : anatomy.keys()) input.add((float) state.getOrDefault(key, 0f));
            for (String key : KEYS) input.add((float) state.getOrDefault(key, 0f));
            input.set(start, input.size() - start);
            room += anatomy.keys().size() + KEYS.size() + 3;
            jobs.add(new Job(e, anatomy, state));
        }
        if (in.capacity() < input.size() * 4) in = Engine.buffer(input.size() * 2);
        in.asFloatBuffer().put(input.elements(), 0, input.size());
        return new Batch(jobs, room, seconds);
    }

    /** Gives everyone back what Rust left in {@link #out}. */
    private static void finish(Batch batch) {
        int room = batch.room;
        float seconds = batch.seconds;
        // Copied first, because a death may end up here again.
        float[] result = spare.length < room ? new float[room * 2] : spare;
        spare = new float[0];
        out.asFloatBuffer().get(result, 0, room);
        int at = 0;
        for (var job : batch.jobs) {
            // Something happened to it in the meantime, and that must not be undone.
            if (job.entity.isRemoved() || !job.entity.isAlive() || Injuries.of(job.entity) != job.state) {
                at += job.anatomy.keys().size() + KEYS.size() + 3;
                continue;
            }
            Map<String, Float> after = Injuries.copy(job.state);
            for (var keys : List.of(job.anatomy.keys(), KEYS)) {
                for (String key : keys) {
                    float value = result[at++];
                    if (value != 0) after.put(key, value);
                    else after.remove(key);
                }
            }
            // A look between two rounds takes no time.
            if (seconds > 0) passed(job.entity, after, seconds);
            OWED.remove(job.entity);
            apply(job.entity, after, (int) result[at + 1], result[at + 2]);
            at += 3;
        }
        spare = result;
    }

    /** What else the time that has passed does. */
    private static void passed(LivingEntity body, Map<String, Float> after, float seconds) {
        if (body instanceof ServerPlayer p) {
            stain(p, after, seconds);
            Clothes.live(p, after, seconds);
            Gait.learn(p, after, seconds);
            Ghost.live(p, after);
        }
        // Antiseptic dries off in a minute and a half.
        float dried = seconds / 90;
        after.replaceAll((k, v) -> k.endsWith(".iodine") ? v - dried : v);
        after.entrySet().removeIf(e -> e.getKey().endsWith(".iodine") && e.getValue() <= 0);
        Grafts.live(body, after, seconds);
        Marks.heal(body, after, seconds);
    }

    /** Hands get bloody from pressing on a wound. Water washes them, and any wound that has not festered yet. */
    private static void stain(LivingEntity body, Map<String, Float> after, float seconds) {
        float hands = after.getOrDefault(HANDS, 0f);
        if (body.isInWaterOrRain()) {
            hands -= seconds;
            after.replaceAll((k, v) -> k.endsWith(".infection") && v < 0.3f ? Math.max(0, v - 0.01f * seconds) : v);
            after.values().removeIf(v -> v == 0);
        } else {
            hands += pressing(body) ? 0.06f * seconds : -0.002f * seconds;
        }
        if (hands > 0) after.put(HANDS, Math.min(hands, 1));
        else after.remove(HANDS);
    }

    private static void apply(LivingEntity body, Map<String, Float> after, int death, float slow) {
        boolean person = body instanceof Player, wasOut = out(body);
        float nausea = get(body, "vital.nausea");
        // Someone put to sleep on a table stays on it.
        if (after.containsKey("vital.out") && after.getOrDefault(REST, 0f) < OperatingTable.ON) after.remove(REST);
        body.setData(Injuries.STATE, after);
        if (death == 0 && Pieces.ruined(after)) {
            if (body == settling) lethal = true;
            else fallApart(body);
            return;
        }
        // Without a body of its own it keeps its health points.
        if (death > 0 && Health.hasBody(body)) {
            if (body == settling) lethal = true;
            // Whoever gave it the wounds is named, if that was lately.
            else Health.end(body, body.damageSources().source(ResourceKey.create(Registries.DAMAGE_TYPE, Injuries.id(CAUSES[death - 1])), Injuries.woundedBy(body)));
            return;
        }
        if (!person) Bodies.live(body, after, slow);
        if (person || Gait.likePerson(body)) Gait.apply(body);
        if (!person && !after.containsKey(TUMBLE) && !after.containsKey("vital.oxygen") && !after.containsKey("vital.trauma") && !after.containsKey("vital.venom") && after.keySet().stream().allMatch(k -> k.startsWith("vital.")) && !after.containsKey("vital.blood")
                && !after.containsKey("vital.anaesthesia") && !after.containsKey("vital.inhaled") && !after.containsKey("vital.out")) {
            body.removeData(Injuries.STATE);
            WOUNDED.remove(body);
        }
        if (body instanceof ServerPlayer player) {
            // Three to six seconds, by how bad it was.
            if (wasOut && !out(player) && !(player.getVehicle() instanceof Wheelchair)) {
                if (get(player, REST) >= OperatingTable.ON) OperatingTable.settle(player);
                else react(player, "wake", WAKING / (3 + 3 * Math.min(1, get(player, "vital.weak"))) * Mth.lerp(0.5f, 1, pace(player)));
            }
            // Back to nothing at once means that everything came out.
            if (nausea > 0.8f && !out(player) && after.getOrDefault("vital.nausea", 0f) < 0.2f) {
                react(player, "vomit");
                Actions.sound(player, SoundEvents.PLAYER_BURP);
            }
            if (sick(player) > 0.4f) player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, true, false, false));
            if (!wasOut && out(player)) Journal.note(player, get(player, "vital.anaesthesia") >= 0.5f ? "note.asleep" : "note.fainted");
            limit(player, after);
        }
    }

    /** Nothing helps someone who has lost their head, not even a totem. */
    static void fallApart(LivingEntity body) {
        Health.end(body, body.damageSources().source(ResourceKey.create(Registries.DAMAGE_TYPE, Injuries.id("dismembered"))));
        if (body.isAlive()) body.kill();
    }

    /** What a weak player can't do; what a maimed one can't is up to {@link Gait}. */
    private static void limit(ServerPlayer player, Map<String, Float> state) {
        float weak = Math.clamp(state.getOrDefault("vital.blood", 0f) * 1.6f + state.getOrDefault("vital.oxygen", 0f) * 0.5f - 0.15f, 0, 0.7f);
        weak = Math.max(weak, 0.5f * state.getOrDefault("vital.weak", 0f));
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (weak > 0) speed.addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("weak"), -weak, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else speed.removeModifier(Injuries.id("weak"));
        if (state.containsKey("vital.out")) {
            player.stopUsingItem();
            if (player.isSleeping()) player.stopSleeping();
        }
        // The other hand takes over from a lost one.
        var arm = player.clientInformation().mainHand();
        if (armLost(player, arm) && !armLost(player, arm.getOpposite())) arm = arm.getOpposite();
        if (player.getMainArm() != arm) player.setMainArm(arm);
        // Few fingers let things slip, and what hangs by its skin tears off on the run.
        boolean clumsy = fingers(state, arm == HumanoidArm.LEFT ? "left" : "right") < 4;
        if (clumsy && player.swinging && player.getRandom().nextInt(SLIPS) == 0 && !player.getMainHandItem().isEmpty()) player.drop(true);
        if (player.isSprinting() && player.getRandom().nextInt(TEARS) == 0) state.keySet().stream().filter(k -> k.endsWith(".hang")).findFirst().map(k -> k.substring(0, k.length() - 5))
                .ifPresent(r -> Injuries.hit(player, new Injuries.Blow(Injuries.Kind.SEVER, state.getOrDefault(r + ".at", 0f), r, null, null)));
        float lungs = (state.getOrDefault("lung_left", 0f) + state.getOrDefault("lung_right", 0f)) / 2;
        if (lungs > 0.15f && !down(player) && player.getRandom().nextInt(400 / EVERY) == 0) react(player, "cough_blood");
    }

    /** Closes every wound that bleeds and takes a body back from the edge; for totems and for testing. */
    /** From here a stump is closed; see STUMP_HEALS in native/physiology/src/wounds.rs. */
    static final float GROWN_OVER = 0.5f;

    static void stabilise(LivingEntity body) {
        Map<String, Float> after = new HashMap<>();
        Injuries.of(body).forEach((key, value) -> {
            boolean vital = key.startsWith("brain") || key.startsWith("vein") || key.startsWith("heart") || key.startsWith("lung") || key.equals("vital.concussion");
            if (key.startsWith("vein")) return;
            if (vital) after.put(key, Math.min(value, 0.4f));
            else if (key.equals("vital.blood")) after.put(key, Math.min(value, 0.3f));
            else if (!key.endsWith(".bleed") && !key.startsWith("artery") && !List.of("vital.oxygen", "vital.out", "vital.trauma", "vital.hurt", "vital.venom").contains(key)) after.put(key, value);
        });
        body.setData(Injuries.STATE, after);
        Health.fill(body);
        watch(body);
    }

    /** Plays a movement that only has to look good. */
    static void react(LivingEntity player, String animation) {
        react(player, animation, pace(player));
    }

    static void react(LivingEntity player, String animation, float pace) {
        react(player, animation, pace, 0, 1);
    }

    static void react(LivingEntity player, String animation, float pace, float from, float strength) {
        Net.tell(player, new Injuries.Reaction(player.getId(), animation, pace, from, strength));
    }

    /** A little faster or slower than last time. */
    static float pace(LivingEntity body) {
        return Mth.randomBetween(body.getRandom(), 0.88f, 1.14f);
    }

    static void lieDown(ServerPlayer player, boolean lies) {
        if (lies == get(player, REST) > 0 || out(player) || lies && (!player.onGround() || player.isPassenger() || player.isSleeping())) return;
        Map<String, Float> after = Injuries.copy(Injuries.of(player));
        if (lies) after.put(REST, 1f);
        else after.remove(REST);
        player.setData(Injuries.STATE, after);
        if (!lies) react(player, "get_up");
    }

    /** What stays when someone respawns with the setting for it. */
    static void keepDisabilities(LivingEntity from, LivingEntity to) {
        Map<String, Float> kept = new HashMap<>();
        Injuries.of(from).forEach((key, value) -> {
            // A new body has old stumps.
            if (key.endsWith(".lost")) kept.put(key, GROWN_OVER);
            if (key.endsWith(".at") || key.endsWith(".digits")) kept.put(key, value);
            if (key.endsWith(".crooked") || key.equals(Gait.SKILL) || key.equals(Actions.MEDIC)) kept.put(key, value);
            if (key.endsWith(Prosthetics.KEY) || key.equals(Prosthetics.ADAPT)) kept.put(key, value);
            // A new limb stays what it is, and so does its trouble.
            if (key.endsWith(".graft") || key.endsWith(".flaw") || key.endsWith(".foreign") || key.endsWith(".reject") || key.endsWith(".undead")) kept.put(key, value);
            // A damaged brain or heart would kill again at once.
            if (key.endsWith(Anatomy.LASTING) && !key.startsWith("brain") && !key.startsWith("heart")) {
                kept.put(key, value);
                kept.put(key.substring(0, key.length() - Anatomy.LASTING.length()), value);
            }
        });
        if (!kept.isEmpty()) to.setData(Injuries.STATE, kept);
        Marks.keepScars(from, to);
        Grafts.keepAll(from, to);
    }

    /** Whoever has just lost consciousness or their life here on the client, and is not on the ground yet. */
    static final Set<Entity> FALLING = ConcurrentHashMap.newKeySet();

    static boolean falling(LivingEntity body) {
        return body.level().isClientSide && FALLING.contains(body);
    }

    /** Someone lying down is as low as a swimmer. */
    static EntityDimensions size(LivingEntity body, EntityDimensions normal) {
        // Minecraft makes the dead tiny at once.
        if (falling(body)) return body.getType().getDimensions().scale(body.getScale());
        if (body instanceof Player) return down(body) ? EntityDimensions.scalable(0.6f, 0.6f).withEyeHeight(0.4f).scale(body.getScale()) : normal;
        if (body.isAlive() && !limp(body) && crawls(body)) return EntityDimensions.scalable(normal.width() / body.getScale(), 0.6f).scale(body.getScale());
        if (body.isAlive() ? !limp(body) : Bodies.of(body) == Bodies.Kind.SLIME) return normal;
        // Lying there it is as long as it was tall, more or less; a box can't turn with it.
        var stood = body.getType().getDimensions();
        return EntityDimensions.scalable(Math.max(stood.width(), Math.min(1.1f, stood.height() * 0.5f)), Math.min(0.45f, stood.height() * 0.5f)).scale(body.getScale());
    }

    /** Runs on both sides, since the state may arrive at any moment. */
    static void checkSize(Player player) {
        // Minecraft's own crawling, for its box and its eyes.
        boolean crawls = (crawls(player) || Prone.flat(player)) && !down(player) && !(player.getVehicle() instanceof Wheelchair);
        if (crawls != (player.getForcedPose() == Pose.SWIMMING)) player.setForcedPose(crawls ? Pose.SWIMMING : null);
        // Turning the head must not turn someone who lies on the floor.
        if (down(player)) {
            float rest = get(player, REST);
            if (rest >= OperatingTable.ON) player.yBodyRotO = OperatingTable.yaw(rest);
            player.yBodyRot = player.yBodyRotO;
            if (player.getVehicle() instanceof Stretcher s) player.yBodyRot = player.yBodyRotO = s.getYRot();
        }
        var pose = player.getPose();
        if (pose != Pose.STANDING && pose != Pose.CROUCHING) return;
        if ((down(player) && !falling(player)) != player.getBbHeight() < 0.7f * player.getScale()) player.refreshDimensions();
    }

    /**
     * The first time a player from a world without this mod joins: Minecraft's hunger and running poison move into the
     * body. Missing health points follow by themselves in the next round.
     */
    static void moveIn(ServerPlayer player) {
        if (player.hasData(Injuries.STATE)) return;
        float hunger = 1 - player.getFoodData().getFoodLevel() / 20f;
        Map<String, Float> state = new HashMap<>();
        if (hunger > 0) for (String need : new String[] {"protein", "carbs"}) state.put("vital." + need, hunger);
        player.setData(Injuries.STATE, state);
        player.sendSystemMessage(Component.translatable("realhumancraft.handed", Component.translatable("options.mainHand." + (Gait.usual(player) == HumanoidArm.LEFT ? "left" : "right"))));
        for (var effect : List.copyOf(player.getActiveEffects())) {
            var poison = effect.getEffect().getData(Poison.EFFECTS);
            if (poison == null) continue;
            player.removeEffect(effect.getEffect());
            Poison.take(player, poison, effect.isInfiniteDuration() ? 60 : effect.getDuration() / 20f * (effect.getAmplifier() + 1));
        }
    }

    /** Everything there is to know, for examinations and the commands. */
    static List<Component> describe(Map<String, Float> state, boolean person) {
        List<Component> lines = new ArrayList<>();
        if (!state.containsKey("vital.pulse")) return lines;
        lines.add(Component.translatable("realhumancraft.vitals", left(state, "blood"), Math.round(state.getOrDefault("vital.pressure", 0f)),
                Math.round(state.get("vital.pulse")), left(state, "oxygen"), 100 - left(state, "pain")));
        if (!person) return lines;
        if (state.getOrDefault("vital.anaphylaxis", 0f) > 0.05f) lines.add(Component.translatable("realhumancraft.anaphylaxis"));
        else if (state.getOrDefault("vital.throat", 0f) > 0.2f) lines.add(Component.translatable("realhumancraft.throat"));
        lines.add(Component.translatable("realhumancraft.needs", left(state, "protein"), left(state, "carbs"), left(state, "vitamins"), left(state, "water"), left(state, "sleep")));
        if (List.of("fever", "venom", "food", "zombie").stream().anyMatch(v -> state.getOrDefault("vital." + v, 0f) > 0.05f)) {
            lines.add(Component.translatable("realhumancraft.illness", 100 - left(state, "fever"), 100 - left(state, "venom"), 100 - left(state, "food"), 100 - left(state, "zombie")));
        }
        lines.add(Component.translatable("realhumancraft.habits", 100 - left(state, "fitness"), 100 - left(state, "strength")));
        if (state.containsKey("vital.rush")) lines.add(Component.translatable("realhumancraft.rush", 100 - left(state, "rush"), left(state, "spent")));
        if (state.containsKey("vital.out")) lines.add(Component.translatable("realhumancraft.unconscious", Math.round(state.get("vital.out"))));
        return lines;
    }

    private static int left(Map<String, Float> state, String vital) {
        return Math.round((1 - state.getOrDefault("vital." + vital, 0f)) * 100);
    }

    private Vitals() {}

    /** How much one part hurts, 0 to 1. Nothing gets past a cut spine. */
    /* Here and not with the pictures: the server asks too. */
    static float pain(LivingEntity body, String region) {
        boolean leg = region.endsWith("thigh") || region.endsWith("shin"), arm = region.endsWith("arm");
        if (out(body) || (leg || arm || region.equals("chest") || region.equals("belly")) && get(body, "spine_neck") >= 0.7f
                || leg && Math.max(get(body, "spine_chest"), get(body, "spine_waist")) >= 0.7f) return 0;
        var state = Injuries.of(body);
        float skin = 0.35f * of(state, region, "bruise");
        for (String open : new String[] {"cut", "hole", "bite", "burn"}) skin = Math.max(skin, 0.75f * of(state, region, open));
        float bone = of(state, region, "bone"), deep = Math.max(0.5f * of(state, region, "muscle"), bone >= 0.5f ? 0.4f + 0.6f * bone : 0);
        float sick = Math.max(0.8f * of(state, region, "infection"), 0.6f * Math.max(of(state, region, "wither"), of(state, region, "rot")));
        sick = Math.max(sick, 0.7f * of(state, region, "reject"));
        return Math.clamp(Math.max(Math.max(skin, deep), Math.max(sick, 0.6f * of(state, region, "stuck"))), 0, 1) * (1 - 0.9f * of(state, region, "numb"));
    }

    private static float of(Map<String, Float> state, String region, String channel) {
        return state.getOrDefault(region + "." + channel, 0f);
    }
}
