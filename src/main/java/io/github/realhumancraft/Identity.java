package io.github.realhumancraft;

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
