package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What hands do through the body screen besides treatments: feeling a pulse, turning a limp body over, putting a mark
 * with a note on it. And a patient who will not hold still. The server checks every wish.
 */
final class Care {
    // --- A patient who struggles -------------------------------------------------

    /** Ticks into a step before a patient may first flinch, and between two chances. */
    static final int FIRST = 20, EVERY = 25;
    /** How often a step survives it; with this one it is broken off. */
    static final int STRUGGLES = 3;
    /** Pain and fear that are borne quietly; twice as far above it as here makes a patient struggle for sure. */
    private static final float BEARS = 0.5f, FEAR = 0.4f, CALMED = 0.2f;
    /** Ticks a patient stays calmer after a step that went well. */
    private static final int CALM_FOR = 20 * 30;

    private static final Map<LivingEntity, Long> CALM = new WeakHashMap<>();

    /** The chance that this patient starts to struggle now. Only mobs of flesh that are awake do. */
    static float chance(LivingEntity body) {
        if (!(body instanceof Mob mob) || mob instanceof Enemy || Bodies.of(mob) != Bodies.Kind.FLESH || !mob.isAlive() || Vitals.down(mob)) return 0;
        float distress = Vitals.get(mob, "vital.pain") + (mob.getLastHurtByMob() != null ? FEAR : 0)
                - (CALM.getOrDefault(mob, 0L) > mob.level().getGameTime() ? CALMED : 0);
        return Math.clamp((distress - BEARS) * 2, 0, 1);
    }

    /** Nobody struggles over work on a place that feels nothing. */
    static float chance(LivingEntity body, String region) {
        return Vitals.get(body, region + ".numb") >= 0.5f ? 0 : chance(body);
    }

    static void calm(LivingEntity body) {
        CALM.put(body, body.level().getGameTime() + CALM_FOR);
    }

    static void struggle(LivingEntity body, boolean over) {
        if (body instanceof Villager villager) villager.setUnhappyCounter(40);
        if (body instanceof Mob mob) mob.playAmbientSound();
        Net.tell(body, new Struggle(body.getId(), over));
    }

    record Struggle(int target, boolean over) implements CustomPacketPayload {
        static final Type<Struggle> TYPE = new Type<>(Injuries.id("struggle"));
        static final StreamCodec<ByteBuf, Struggle> CODEC = Net.Traffic.REACTIONS.counted(StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Struggle::target, ByteBufCodecs.BOOL, Struggle::over, Struggle::new));

        @Override
        public Type<Struggle> type() {
            return TYPE;
        }
    }

    // --- Turning a limp body -----------------------------------------------------

    record Turn(int target) implements CustomPacketPayload {
        static final Type<Turn> TYPE = new Type<>(Injuries.id("turn"));
        static final StreamCodec<ByteBuf, Turn> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Turn::target, Turn::new);

        @Override
        public Type<Turn> type() {
            return TYPE;
        }
    }

    static boolean turn(ServerPlayer player, int id) {
        var target = Actions.reached(player, id);
        if (target == null || target == player || !(Fallen.of(target) instanceof Fallen f) || !f.roll()) return false;
        note(target, player, "note.turned");
        return true;
    }

    // --- The pulse ---------------------------------------------------------------

    record Feel(int target, String region) implements CustomPacketPayload {
        static final Type<Feel> TYPE = new Type<>(Injuries.id("feel"));
        static final StreamCodec<ByteBuf, Feel> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Feel::target, ByteBufCodecs.stringUtf8(64), Feel::region, Feel::new);

        @Override
        public Type<Feel> type() {
            return TYPE;
        }
    }

    /** What a hand feels. @param rate beats a minute, only to move the picture; 0 for none */
    record Felt(int target, String region, float rate, boolean weak, boolean irregular) implements CustomPacketPayload {
        static final Type<Felt> TYPE = new Type<>(Injuries.id("felt"));
        static final StreamCodec<ByteBuf, Felt> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Felt::target, ByteBufCodecs.STRING_UTF8, Felt::region,
                ByteBufCodecs.FLOAT, Felt::rate, ByteBufCodecs.BOOL, Felt::weak, ByteBufCodecs.BOOL, Felt::irregular, Felt::new);

        @Override
        public Type<Felt> type() {
            return TYPE;
        }

        /** In words only: nobody counts exactly with three fingers. */
        List<Component> words() {
            if (rate == 0) return List.of(Component.translatable("realhumancraft.pulse.none"));
            List<Component> words = new ArrayList<>();
            words.add(Component.translatable("realhumancraft.pulse." + (rate > 100 ? "fast" : rate < 50 ? "slow" : "steady")));
            if (weak) words.add(Component.translatable("realhumancraft.pulse.weak"));
            if (irregular) words.add(Component.translatable("realhumancraft.pulse.irregular"));
            return words;
        }
    }

    /** Neck, wrist and groin, by the region they are on. */
    static boolean pulsePoint(String region) {
        return region.equals("neck") || region.contains("forearm") || region.contains("thigh");
    }

    /** The pulse at one of those places, or null for any other. */
    static Felt felt(LivingEntity body, String region) {
        var anatomy = Anatomy.of(body);
        if (anatomy == null || !anatomy.regions().contains(region) || !pulsePoint(region) || Vitals.get(body, region + ".lost") > 0) return null;
        var state = Injuries.of(body);
        // Nobody has looked after this body yet, so it is well.
        boolean unknown = !state.containsKey("vital.pulse");
        float rate = unknown ? 70 : state.get("vital.pulse"), pressure = unknown ? 93 : state.getOrDefault("vital.pressure", 0f);
        boolean weak = pressure < 65, gone = !body.isAlive() || rate < 20 || pressure < 25;
        // Only the wrist lies beyond what can be tied off; the groin is above anything on the thigh.
        if (region.contains("forearm")) {
            for (String part : new String[] {region, region.replace("forearm", "upper_arm")}) {
                if (Vitals.get(body, part + ".tourniquet") > 0) {
                    if (Vitals.get(body, part + ".slack") > 0) weak = true;
                    else gone = true;
                }
                if (Vitals.get(body, part + ".tight") > 0.3f) weak = true;
                if (Vitals.get(body, part + ".lost") > 0) gone = true;
            }
        }
        boolean irregular = Vitals.get(body, "heart") > 0.1f || Vitals.get(body, "vital.adrenaline") > 0.8f;
        return new Felt(body.getId(), region, gone ? 0 : rate, weak, irregular);
    }

    static Felt feel(ServerPlayer player, Feel wish) {
        var target = Actions.reached(player, wish.target);
        var felt = target == null ? null : felt(target, wish.region);
        if (felt == null) return null;
        var words = Component.empty();
        for (var word : felt.words()) words.append(words.getSiblings().isEmpty() ? "" : ", ").append(word);
        note(target, player, "note.pulse", Injuries.name(wish.region), words);
        PacketDistributor.sendToPlayer(player, felt);
        return felt;
    }

    // --- Marks with a note -------------------------------------------------------

    /** Most marks on one body, letters in one note, and colours to choose from. */
    static final int MOST = 8, LETTERS = 48;
    static final int[] COLORS = {0xFFE04040, 0xFFF0C030, 0xFF50B050, 0xFF4080E0, 0xFFF0F0F0, 0xFF202020};
    static final String[] NAMES = {"red", "yellow", "green", "blue", "white", "black"};

    record Flag(String region, int color, String text, String by) {
        static final Codec<Flag> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("region").forGetter(Flag::region),
                Codec.intRange(0, COLORS.length - 1).fieldOf("color").forGetter(Flag::color), Codec.STRING.fieldOf("text").forGetter(Flag::text),
                Codec.STRING.fieldOf("by").forGetter(Flag::by)).apply(i, Flag::new));
        static final StreamCodec<ByteBuf, Flag> PACKED = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Flag::region, ByteBufCodecs.VAR_INT, Flag::color,
                ByteBufCodecs.STRING_UTF8, Flag::text, ByteBufCodecs.STRING_UTF8, Flag::by, Flag::new);
    }

    static final AttachmentType<List<Flag>> FLAGS = AttachmentType.<List<Flag>>builder(() -> List.of())
            .serialize(Save.stored("flags", Flag.CODEC.listOf())).sync(Net.Traffic.SKIN.counted(Flag.PACKED.apply(ByteBufCodecs.list()))).build();

    /** @param color of the mark, or -1 to take it off */
    record Pin(int target, String region, int color, String text) implements CustomPacketPayload {
        static final Type<Pin> TYPE = new Type<>(Injuries.id("pin"));
        static final StreamCodec<ByteBuf, Pin> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Pin::target,
                ByteBufCodecs.stringUtf8(64), Pin::region, ByteBufCodecs.VAR_INT, Pin::color, ByteBufCodecs.stringUtf8(256), Pin::text, Pin::new);

        @Override
        public Type<Pin> type() {
            return TYPE;
        }
    }

    static List<Flag> flags(LivingEntity body) {
        return body.getExistingData(FLAGS).orElse(List.of());
    }

    /** No control or invisible characters and no colour codes. */
    static String clean(String text) {
        var out = new StringBuilder();
        text.codePoints().filter(c -> !Character.isISOControl(c) && c != '§' && Character.getType(c) != Character.FORMAT).forEach(out::appendCodePoint);
        return out.toString().strip();
    }

    /** One mark to a region. False if the wish was refused. */
    static boolean pin(ServerPlayer player, Pin wish) {
        var target = Actions.reached(player, wish.target);
        var anatomy = target == null ? null : Anatomy.of(target);
        if (anatomy == null || !anatomy.regions().contains(wish.region) || wish.color < -1 || wish.color >= COLORS.length || wish.text.length() > LETTERS) return false;
        List<Flag> flags = new ArrayList<>(flags(target));
        boolean had = flags.removeIf(f -> f.region.equals(wish.region));
        if (wish.color < 0) {
            if (!had) return false;
            note(target, player, "note.unmarked", Injuries.name(wish.region));
        } else {
            if (flags.size() >= MOST) return false;
            String text = clean(wish.text);
            flags.add(new Flag(wish.region, wish.color, text, player.getScoreboardName()));
            note(target, player, text.isEmpty() ? "note.marked" : "note.marked_note", Injuries.name(wish.region),
                    Component.translatable("realhumancraft.colour." + NAMES[wish.color]), text);
        }
        if (flags.isEmpty()) target.removeData(FLAGS);
        else target.setData(FLAGS, List.copyOf(flags));
        return true;
    }

    /** Into the patient's history, with who did it first. */
    private static void note(LivingEntity target, ServerPlayer player, String key, Object... words) {
        var all = new ArrayList<Object>(List.of(words));
        all.addFirst(player.getDisplayName());
        Journal.note(target, key, all.toArray());
    }

    private Care() {}
}
