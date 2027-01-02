package io.github.realhumancraft;

import net.minecraft.world.entity.LivingEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Who a villager is: a name, an age, seven traits and something it likes. Drawn once by Rust from the villager's own
 * number, the one its face comes from (native/mind/src/folk.rs), so a villager of an old world gets who it would
 * have been. The names and likes are in data/realhumancraft/folk/people.json.
 */
record Identity(String name, int age, List<Integer> traits, String like) {
    static final List<String> TRAITS = List.of("brave", "kind", "diligent", "sociable", "curious", "calm", "honest");
    static final Codec<Identity> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("name").forGetter(Identity::name), Codec.INT.fieldOf("age").forGetter(Identity::age),
            Codec.INT.listOf().fieldOf("traits").forGetter(Identity::traits), Codec.STRING.fieldOf("like").forGetter(Identity::like)).apply(i, Identity::new));
    static final AttachmentType<Identity> IDENTITY = AttachmentType.<Identity>builder(() -> null).serialize(CODEC).copyOnDeath().build();

    /** Hunger, thirst, tiredness, dirt, loneliness, fear and how unwell, each from 0 (fine) to 1 (urgent). */
    static final List<String> NEEDS = List.of("hunger", "thirst", "tired", "dirty", "lonely", "afraid", "unwell");
    static final AttachmentType<List<Float>> NEED = AttachmentType.<List<Float>>builder(() -> List.of(0f, 0f, 0f, 0f, 0f, 0f, 0f)).serialize(Codec.FLOAT.listOf()).copyOnDeath().build();
    private static final int NEEDS_IN = 11;
    private static final ByteBuffer NEEDS_BUFFER = Engine.buffer(NEEDS_IN), NEEDS_OUT = Engine.buffer(7);

    /**
     * Its needs after so many game hours of doing this (0 idle, 1 work, 2 sleep, 3 panic), by Rust. A hungry villager
     * with food in its pockets eats some of it. Server only.
     */
    static synchronized List<Float> live(AbstractVillager villager, float hours, int doing) {
        if (!Engine.Part.MIND.ready()) return villager.getData(NEED);
        var level = villager.level();
        boolean company = !level.getEntitiesOfClass(AbstractVillager.class, villager.getBoundingBox().inflate(4, 2, 4), o -> o != villager && o.isAlive()).isEmpty();
        // Beside water it drinks and washes as well as in it.
        boolean wet = villager.isInWaterRainOrBubble() || water(level, villager.blockPosition(), 1) != null;
        int flags = (company ? 1 : 0) | (wet ? 2 : 0) | (doing == 3 ? 4 : 0) | sights(villager);
        float unwell = Math.clamp(Math.max(Vitals.get(villager, "vital.pain"), Math.max(Vitals.get(villager, "vital.blood") * 2, Vitals.get(villager, "vital.fever"))), 0, 1);
        var was = villager.getData(NEED);
        var f = NEEDS_BUFFER.asFloatBuffer().put(hours).put(doing).put(flags);
        for (int i = 0; i < 6; i++) f.put(was.size() > i ? was.get(i) : 0);
        f.put(unwell);
        // How brave it is, so that the same sight frightens people differently.
        var who = of(villager);
        f.put(who == null ? 50 : who.traits().get(0));
        int written = NativeEngine.mindNeeds(NEEDS_BUFFER, NEEDS_IN, NEEDS_OUT, 7);
        if (written != 7) {
            Engine.Part.MIND.failed(written);
            return was;
        }
        var o = new Float[7];
        for (int i = 0; i < 7; i++) o[i] = NEEDS_OUT.asFloatBuffer().get(i);
        if (o[0] > 0.5f && doing != 2 && villager instanceof net.minecraft.world.entity.npc.Villager v) {
            var pockets = v.getInventory();
            for (int i = 0; i < pockets.getContainerSize(); i++) {
                var food = pockets.getItem(i).getFoodProperties(v);
                if (food == null) continue;
                pockets.removeItem(i, 1);
                o[0] = Math.max(0, o[0] - food.nutrition() / 10f);
                break;
            }
        }
        var now = List.of(o);
        villager.setData(NEED, now);
        pace(villager, now);
        return now;
    }

    /** What a villager may want to do, in the order of folk.rs. */
    static final List<String> CHOICES = List.of("sleep", "eat", "work", "meet", "rest", "wash", "hide");
    private static final ByteBuffer CHOOSE_IN = Engine.buffer(16), CHOOSE_OUT = Engine.buffer(8);
    /** The last choice of each villager and how much it wanted it; not saved, since it is made again each second. */
    static final java.util.Map<AbstractVillager, float[]> WANTS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** What it would do now, by Rust, from the hour, who it is and what it needs; -1 if it can't be said. */
    static synchronized int choose(AbstractVillager villager) {
        var who = of(villager);
        if (who == null || !Engine.Part.MIND.ready()) return -1;
        float hour = ((villager.level().getDayTime() % 24000) / 1000f + 6) % 24;
        var f = CHOOSE_IN.asFloatBuffer().put(hour).put(villager.isBaby() ? 1 : 0);
        for (int t : who.traits) f.put(t);
        for (float n : villager.getData(NEED)) f.put(n);
        int written = NativeEngine.mindChoose(CHOOSE_IN, 16, CHOOSE_OUT, 8);
        if (written != 8) {
            Engine.Part.MIND.failed(written);
            return -1;
        }
        var o = new float[8];
        CHOOSE_OUT.asFloatBuffer().get(o);
        WANTS.put(villager, o);
        return (int) o[0];
    }

    /** What it last saw that frightened it, for the watch: "a body", "blood", or none. Not saved. */
    /** Where the body it saw lies, to get away from. Not saved. */
    static final java.util.Map<AbstractVillager, net.minecraft.world.phys.Vec3> BODY_AT = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    /** Where the body of one of its family lies, whom it will not leave (2742). Not saved. */
    static final java.util.Map<AbstractVillager, net.minecraft.world.phys.Vec3> MOURNS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    /** Who it saw bleeding, to go to if it is kind. Not saved. */
    static final java.util.Map<AbstractVillager, LivingEntity> BLEEDING = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    static final java.util.Map<AbstractVillager, String> SAW = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * 8 if it can see a villager or a person lying dead within 12 blocks, 16 if it can see someone bleeding, or 0
     * (folk.rs SAW_BODY and SAW_BLOOD).
     */
    static int sights(AbstractVillager villager) {
        int saw = 0, eyes = eyes(villager);
        // The blind see nothing; with one eye it sees less far. Word of a killing still reaches them by ear.
        double far = eyes == 2 ? 12 : eyes == 1 ? 7 : 0;
        for (var other : eyes == 0 ? List.<LivingEntity>of() : villager.level().getEntitiesOfClass(LivingEntity.class, villager.getBoundingBox().inflate(far, 4, far), o -> o != villager && (o instanceof AbstractVillager || o instanceof net.minecraft.world.entity.player.Player))) {
            if (!villager.hasLineOfSight(other) || villager.distanceTo(other) > far + 1) continue;
            if (other.isDeadOrDying()) {
                saw = 8;
                BODY_AT.put(villager, other.position());
                if (Kin.family(villager, other)) MOURNS.put(villager, other.position());
                villager.setData(FolkSync.SHAKEN, villager.level().getGameTime() + FolkSync.SHAKEN_FOR);
                // Who did it, if it can tell (2749).
                var culprit = Injuries.woundedBy(other);
                if (culprit == null) culprit = other.getLastHurtByMob();
                if (culprit != null && villager.hasLineOfSight(culprit)) FolkSync.witness(villager, culprit);
            }
            else if (saw == 0 && Vitals.get(other, "vital.blood") > 0.1f) {
                saw = 16;
                BLEEDING.put(villager, other);
            }
        }
        if (saw != 8) {
            BODY_AT.remove(villager);
            MOURNS.remove(villager);
        }
        if (saw != 16) BLEEDING.remove(villager);
        if (saw == 0) SAW.remove(villager);
        else SAW.put(villager, saw == 8 ? "a body" : "blood");
        return saw;
    }

    /** How many of its eyes still see: none under Blindness, and an eye hurt past 0.7 sees nothing, as for players. */
    static int eyes(LivingEntity body) {
        if (body.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)) return 0;
        int eyes = 0;
        for (var eye : new String[] {"eye_left", "eye_right"}) if (Vitals.get(body, eye) < 0.7f) eyes++;
        return eyes;
    }

    /** Whether it still hears: not with both ears ruined past 0.7 (2944). */
    static boolean hears(LivingEntity body) {
        return Vitals.get(body, "ear_left") < 0.7f || Vitals.get(body, "ear_right") < 0.7f;
    }

    /** The tired and the unwell walk slower, the frightened faster; at most a third either way. */
    static void pace(AbstractVillager villager, List<Float> needs) {
        var speed = villager.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        float by = Math.clamp(-0.25f * needs.get(2) - 0.15f * needs.get(6) + 0.15f * needs.get(5), -0.33f, 0.33f);
        var id = Injuries.id("needs_pace");
        if (Math.abs(by) < 0.02f) speed.removeModifier(id);
        else speed.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, by, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** The nearest water on the ground within so many blocks, or null. */
    static net.minecraft.core.BlockPos water(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos at, int within) {
        net.minecraft.core.BlockPos best = null;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(at.offset(-within, -1, -within), at.offset(within, 0, within))) {
            if (level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER) && (best == null || p.distSqr(at) < best.distSqr(at))) best = p.immutable();
        }
        return best;
    }

    private static final int IN = 5, OUT = 10;
    private static final ByteBuffer IN_BUFFER = Engine.buffer(IN), OUT_BUFFER = Engine.buffer(OUT);
    private static List<String> men, women, likes;

    private static synchronized void load() {
        if (men != null) return;
        try (var in = Identity.class.getResourceAsStream("/data/realhumancraft/folk/people.json")) {
            JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            men = all.getAsJsonArray("men").asList().stream().map(e -> e.getAsString()).toList();
            women = all.getAsJsonArray("women").asList().stream().map(e -> e.getAsString()).toList();
            likes = all.getAsJsonArray("likes").asList().stream().map(e -> e.getAsString()).toList();
        } catch (Exception e) {
            RealHumanCraft.LOG.error("The list of villagers' names can't be read", e);
            men = women = likes = List.of("?");
        }
    }

    /** As the face shows: the same test Folk.look makes. */
    static boolean woman(int seed) {
        return Math.floorMod(Mth.murmurHash3Mixer(seed + 2 * 0x9E3779B9), 2) == 1;
    }

    /** Who it is, drawn the first time it is asked; null if Rust can't say. Server only. */
    static synchronized Identity of(AbstractVillager villager) {
        var known = villager.hasData(IDENTITY) ? villager.getData(IDENTITY) : null;
        if (known != null) {
            // A child grown up.
            if (!villager.isBaby() && known.age < 18) villager.setData(IDENTITY, known = new Identity(known.name, 18, known.traits, known.like));
            return known;
        }
        if (!Engine.Part.MIND.ready()) return null;
        load();
        int seed = FolkSync.seed(villager);
        boolean woman = woman(seed);
        var names = woman ? women : men;
        IN_BUFFER.asFloatBuffer().put(new float[] {seed, woman ? 1 : 0, villager.isBaby() ? 1 : 0, names.size(), likes.size()});
        int written = NativeEngine.mindFolk(IN_BUFFER, IN, OUT_BUFFER, OUT);
        if (written != OUT) {
            Engine.Part.MIND.failed(written);
            return null;
        }
        var o = new float[OUT];
        OUT_BUFFER.asFloatBuffer().get(o);
        var traits = java.util.stream.IntStream.range(0, 7).mapToObj(i -> (int) o[i]).toList();
        var made = new Identity(names.get((int) o[8]), (int) o[7], traits, likes.get((int) o[9]));
        villager.setData(IDENTITY, made);
        return made;
    }
}
