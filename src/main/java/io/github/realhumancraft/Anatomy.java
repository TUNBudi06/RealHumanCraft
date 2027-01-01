package io.github.realhumancraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * One data/&lt;modid&gt;/anatomy/&lt;entity&gt;.json. The format is described in docs/anatomi.md.
 *
 * @param parts for each region the larger part it belongs to, such as left_arm
 * @param roles what each organ does and the region it is in, as native/src/vitals.rs reads them
 * @param shape regions and organs as native/src/anatomy.rs reads them
 * @param inner for each region the next one towards the torso, or -1
 * @param loads for each region its share of the body's weight; legs have one
 * @param body  what it is made of, or null to go by Minecraft's own tags
 * @param blood its colour, {@link #USUAL} or {@link #NONE}
 * @param keys  names of the values in a body's state, in the order Rust uses
 */
record Anatomy(List<String> regions, List<String> parts, float[] shape, float[] roles, float[] inner, float[] loads, Bodies.Kind body, int blood, List<String> keys) {
    static final int USUAL = -1, NONE = -2;
    static final List<String> CHANNELS = List.of("bruise", "cut", "hole", "burn", "muscle", "bone", "bleed", "crooked", "lost", "bite", "infection", "rot", "wither", "stuck", "bandage", "at", "digits", "hang", "splint", "tourniquet", "tight", "slack", "seam", "dislocated", "loose", "cast", "salve", "numb");
    /** Floats per region in {@link #shape}; must match REGION in native/src/anatomy.rs. */
    private static final int REGION = 13;
    private static final int ORGAN = 10;
    /** Added to an organ's name for damage that never heals. */
    static final String LASTING = ".lasting";
    /** What organs do, told from the start of their name; the numbers follow Organ in native/src/vitals.rs. */
    private static final List<String> ROLES = List.of("brain", "eye", "ear", "spine_neck", "spine", "heart", "lung", "liver", "kidney", "stomach", "intestines", "artery", "vein_head");
    private static final int[] ROLE_NUMBERS = {1, 2, 3, 4, 5, 6, 7, 8, 8, 9, 9, 10, 11};

    static final Shelf<Anatomy> FILES = new Shelf<>("anatomy", 0) {
        @Override
        byte[] compile(JsonElement json, Function<ResourceLocation, JsonElement> files) {
            return parse(GsonHelper.convertToJsonObject(json, "file"), files).pack();
        }

        @Override
        Anatomy read(byte[] page) {
            return unpack(ByteBuffer.wrap(page).order(ByteOrder.LITTLE_ENDIAN));
        }
    };

    /** For players whose own game has no data packs; everything they see of a body follows from these. */
    record Files(Map<ResourceLocation, byte[]> pages) implements CustomPacketPayload {
        static final Type<Files> TYPE = new Type<>(Injuries.id("anatomy"));
        static final StreamCodec<ByteBuf, Files> CODEC = ByteBufCodecs.<ByteBuf, ResourceLocation, byte[], Map<ResourceLocation, byte[]>>map(
                HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.BYTE_ARRAY).map(Files::new, Files::pages);

        @Override
        public Type<Files> type() {
            return TYPE;
        }
    }

    /** Creatures share the names of what they have in common. */
    private static final Map<Object, Object> SHARED = new ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    static <T> T shared(T value) {
        var known = SHARED.putIfAbsent(value, value);
        return known == null ? value : (T) known;
    }

    private byte[] pack() {
        List<String> organs = keys.subList(regions.size() * CHANNELS.size(), regions.size() * CHANNELS.size() + organs());
        byte[] words = (String.join(" ", regions) + "\n" + String.join(" ", parts) + "\n" + String.join(" ", organs)).getBytes(StandardCharsets.UTF_8);
        var out = ByteBuffer.allocate(16 + words.length + 4 * (shape.length + roles.length + inner.length + loads.length)).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(words.length).put(words).putInt(regions.size()).putInt(body == null ? -1 : body.ordinal()).putInt(blood);
        for (float[] part : new float[][] {shape, roles, inner, loads}) for (float f : part) out.putFloat(f);
        return out.array();
    }

    private static Anatomy unpack(ByteBuffer in) {
        byte[] words = new byte[in.getInt()];
        in.get(words);
        String[] lines = new String(words, StandardCharsets.UTF_8).split("\n", -1);
        List<String> regions = words(lines[0]), organs = words(lines[2]);
        int count = in.getInt(), body = in.getInt(), blood = in.getInt();
        float[] shape = floats(in, count * REGION + organs.size() * ORGAN), roles = floats(in, organs.size() * 2), inner = floats(in, count), loads = floats(in, count);
        return new Anatomy(regions, words(lines[1]), shape, roles, inner, loads, body < 0 ? null : Bodies.Kind.values()[body], blood, keys(regions, organs));
    }

    private static List<String> words(String line) {
        return line.isEmpty() ? List.of() : shared(Arrays.stream(line.split(" ")).map(Anatomy::shared).toList());
    }

    private static float[] floats(ByteBuffer in, int count) {
        float[] result = new float[count];
        for (int i = 0; i < count; i++) result[i] = in.getFloat();
        return result;
    }

    private static List<String> keys(List<String> regions, List<String> organs) {
        List<String> keys = new ArrayList<>();
        for (String region : regions) for (String channel : CHANNELS) keys.add(shared(region + "." + channel));
        keys.addAll(organs);
        for (String organ : organs) keys.add(shared(organ + LASTING));
        return shared(List.copyOf(keys));
    }

    static int count() {
        return FILES.names().size();
    }

    /** Creatures without a file get a person's anatomy when they are tall, an animal's otherwise. */
    static Anatomy of(LivingEntity entity) {
        var own = FILES.get(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        if (own != null) return own;
        String shape = entity.getBbHeight() > entity.getBbWidth() * 2 ? "humanoid" : "quadruped";
        return FILES.get(ResourceLocation.fromNamespaceAndPath(RealHumanCraft.ID, "template/" + shape));
    }

    /** x, y and z from and to, as shares of the body's width and height. */
    float[] box(int region) {
        return Arrays.copyOfRange(shape, region * REGION, region * REGION + 6);
    }

    /** A place in a region's box, in blocks from the feet. */
    Vec3 point(int region, Vec3 share, double width, double height) {
        float[] box = box(region);
        return new Vec3((box[0] + share.x * (box[3] - box[0])) * width, (box[1] + share.y * (box[4] - box[1])) * height, (box[2] + share.z * (box[5] - box[2])) * width);
    }

    /** From a hand to the upper arm, from there to the chest. */
    private static float[] inner(List<String> names, List<String> parts, FloatArrayList shape) {
        float[] inner = new float[names.size()];
        for (int i = 0; i < inner.length; i++) {
            String part = parts.get(i);
            inner[i] = names.indexOf(part.contains("leg") ? "belly" : part.startsWith("left_") || part.startsWith("right_") || part.equals("head") ? "chest" : "");
        }
        for (int i = 0; i < inner.length; i++) {
            int beyond = (int) shape.getFloat(i * REGION + 11);
            if (beyond >= 0) inner[beyond] = i;
        }
        return inner;
    }

    int organs() {
        return roles.length / 2;
    }

    /** Skin, muscle or bone (0, 1, 2) of a region, as strong as the file says. */
    float layer(int region, int which) {
        return shape[region * REGION + 6 + which];
    }

    /** How a region comes off, as in sever.rs: 0 never, 1 a limb, 2 a hand or foot, 3 the neck, 4 the waist, 5 the head. */
    int comes(int region) {
        return (int) shape[region * REGION + 12];
    }

    /** The number of the heart (or a slime's core) among the organs, -1 without one. */
    int heart() {
        int heart = ROLE_NUMBERS[ROLES.indexOf("heart")];
        for (int i = 0; i < organs(); i++) if ((int) roles[2 * i] == heart) return i;
        return -1;
    }

    /** The names of the organs and arteries in a region. */
    List<String> organsIn(String region) {
        int at = regions.indexOf(region), first = regions.size() * CHANNELS.size();
        return java.util.stream.IntStream.range(0, organs()).filter(i -> (int) roles[2 * i + 1] == at).mapToObj(i -> keys.get(first + i)).toList();
    }

    static Anatomy parse(JsonObject json, Function<ResourceLocation, JsonElement> files) {
        Map<String, JsonElement> regions = new LinkedHashMap<>(), organs = new LinkedHashMap<>();
        // What the template says about blood also holds for those who use it.
        var words = new JsonObject();
        if (json.has("template")) {
            // A template can't have its own template, so files can't refer to each other in a circle.
            String id = GsonHelper.getAsString(json, "template");
            if (!(files.apply(ResourceLocation.parse(id)) instanceof JsonObject template)) throw new IllegalArgumentException("no such template: " + id);
            read(template, regions, organs);
            words.asMap().putAll(template.asMap());
        }
        read(json, regions, organs);
        words.asMap().putAll(json.asMap());

        float[] tough = {1, 1, 1, 1};
        if (json.has("toughness")) tough = numbers(json, "toughness", 4);
        List<String> names = List.copyOf(regions.keySet()), parts = new ArrayList<>(), inside = new ArrayList<>();
        var shape = new FloatArrayList();
        regions.forEach((name, element) -> {
            var r = GsonHelper.convertToJsonObject(element, name);
            parts.add(GsonHelper.getAsString(r, "part", name));
        });
        if (names.isEmpty()) throw new IllegalArgumentException("no regions");
        for (String name : names) {
            var r = regions.get(name).getAsJsonObject();
            shape.addAll(FloatArrayList.of(numbers(r, "box", 6)));
            shape.add(strength(r, "skin") * tough[0]);
            shape.add(strength(r, "muscle") * tough[1]);
            shape.add(strength(r, "bone") * tough[2]);
            shape.add(strength(r, "load"));
            String part = GsonHelper.getAsString(r, "part", name);
            shape.add(role(part));
            shape.add(names.indexOf(GsonHelper.getAsString(r, "beyond", "")));
            shape.add(comes(name, role(part), parts.stream().anyMatch(p -> p.endsWith("_leg") && role(p) < 6), GsonHelper.getAsString(words, "body", "").equals("metal")));
        }
        float[] inner = inner(names, parts, shape);
        var roles = new FloatArrayList();
        // A toughness of 0 means that the creature has none, as a skeleton has no organs.
        if (tough[3] > 0) for (var e : organs.entrySet()) {
            var o = GsonHelper.convertToJsonObject(e.getValue(), e.getKey());
            int in = names.indexOf(GsonHelper.getAsString(o, "in"));
            if (in < 0) throw new IllegalArgumentException(e.getKey() + ": \"in\" is not a region of this body");
            inside.add(e.getKey());
            int role = ROLES.indexOf(ROLES.stream().filter(e.getKey()::startsWith).findFirst().orElse(""));
            roles.add(role < 0 ? 0 : ROLE_NUMBERS[role]);
            roles.add(in);
            shape.add(in);
            shape.addAll(FloatArrayList.of(numbers(o, "box", 6)));
            shape.add(GsonHelper.getAsFloat(o, "strength", 4) * tough[3]);
            shape.add(GsonHelper.getAsBoolean(o, "shallow", false) ? 1 : 0);
            // No blow reaches what lies within, see hit.rs.
            shape.add(GsonHelper.getAsBoolean(o, "within", false) ? -1 : strength(o, "load"));
        }
        float[] loads = new float[names.size()];
        for (int i = 0; i < loads.length; i++) loads[i] = shape.getFloat(i * REGION + 9);
        String blood = GsonHelper.getAsString(words, "blood", "");
        return new Anatomy(names, List.copyOf(parts), shape.toFloatArray(), roles.toFloatArray(), inner, loads,
                words.has("body") ? Bodies.Kind.of(GsonHelper.getAsString(words, "body")) : null,
                blood.isEmpty() ? USUAL : blood.equals("none") ? NONE : Integer.decode(blood), keys(names, inside));
    }

    /** How a part moves with a step; must match stance.rs. Above 0 for limbs. */
    private static int role(String part) {
        if (part.equals("head")) return -1;
        boolean left = part.startsWith("left_");
        if (!left && !part.startsWith("right_")) return 0;
        int kind = part.endsWith("_arm") ? 2 : part.endsWith("front_leg") ? 6 : part.endsWith("_leg") ? 4 : 0;
        return kind == 0 ? 1 : left ? kind : kind + 1;
    }

    /** How a region comes off; must match Comes in sever.rs. */
    private static int comes(String name, int role, boolean stands, boolean metal) {
        if (role > 0) return !metal && (name.endsWith("forearm") || name.endsWith("shin")) ? 2 : 1;
        return switch (name) {
            case "neck" -> 3;
            case "belly" -> stands ? 4 : 0;
            case "head" -> 5;
            default -> 0;
        };
    }

    /** The file's own entries replace the template's; null removes one. */
    private static void read(JsonObject json, Map<String, JsonElement> regions, Map<String, JsonElement> organs) {
        GsonHelper.getAsJsonObject(json, "regions", new JsonObject()).entrySet().forEach(e -> put(regions, e));
        GsonHelper.getAsJsonObject(json, "organs", new JsonObject()).entrySet().forEach(e -> put(organs, e));
    }

    private static void put(Map<String, JsonElement> into, Map.Entry<String, JsonElement> e) {
        if (e.getValue().isJsonNull()) into.remove(e.getKey());
        else into.put(e.getKey(), e.getValue());
    }

    private static float strength(JsonObject o, String name) {
        float value = GsonHelper.getAsFloat(o, name, 0);
        if (!(value >= 0)) throw new IllegalArgumentException(name + " must not be negative");
        return value;
    }

    private static float[] numbers(JsonObject o, String name, int count) {
        JsonArray array = GsonHelper.getAsJsonArray(o, name);
        if (array.size() != count) throw new IllegalArgumentException(name + " needs " + count + " numbers");
        float[] result = new float[count];
        for (int i = 0; i < count; i++) result[i] = array.get(i).getAsFloat();
        return result;
    }
}
