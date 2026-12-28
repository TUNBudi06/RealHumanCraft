package io.github.realhumancraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/** What happened to each player in the last minutes, and what killed a body: for the death screen and for whoever examines it. */
final class Journal {
    /** @param death the reader's own; otherwise someone's body they have just examined
     *  @param minutes how long the dead one may wait for help, or 0 when nobody can bring them back */
    record Report(boolean death, Component title, List<Component> lines, int minutes) implements CustomPacketPayload {
        static final Type<Report> TYPE = new Type<>(Injuries.id("report"));
        static final StreamCodec<RegistryFriendlyByteBuf, Report> CODEC = Net.Traffic.DEATHS.counted(StreamCodec.composite(
                ByteBufCodecs.BOOL, Report::death, ComponentSerialization.STREAM_CODEC, Report::title,
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), Report::lines, ByteBufCodecs.VAR_INT, Report::minutes, Report::new));

        @Override
        public Type<Report> type() {
            return TYPE;
        }
    }

    private record Note(long time, Component what) {}

    /** Notes kept for each body, and ticks after which one is forgotten. */
    private static final int MOST = 24;
    private static final long OLD = 20 * 60 * 10;
    /** Damage from which an organ is worth a line, and from which the brain is what kills. */
    private static final float DAMAGED = 0.1f, DESTROYED = 0.7f;

    private static final Map<UUID, Deque<Note>> NOTES = new HashMap<>();
    private static final Map<LivingEntity, Component> CAUSES = new WeakHashMap<>();

    static void note(LivingEntity body, String key, Object... words) {
        if (body.level().isClientSide) return;
        long now = body.level().getGameTime();
        var notes = NOTES.computeIfAbsent(body.getUUID(), id -> new ArrayDeque<>());
        var what = text(key, words);
        // Mobs come and go; nobody asks about one that was left alone this long.
        NOTES.values().removeIf(d -> d != notes && !d.isEmpty() && now - d.getLast().time > OLD);
        // The same again within a moment, such as fire, is one event.
        if (!notes.isEmpty() && now - notes.getLast().time < 40 && notes.getLast().what.equals(what)) return;
        notes.add(new Note(now, what));
        while (notes.size() > MOST || now - notes.getFirst().time > OLD) notes.removeFirst();
    }

    static void forget(Player player) {
        NOTES.remove(player.getUUID());
    }

    static void clear() {
        NOTES.clear();
        CAUSES.clear();
    }

    /** Remembers why this body dies, and tells its player. */
    static void onDeath(LivingEntity body, DamageSource source) {
        var cause = cause(body, source);
        CAUSES.put(body, cause);
        if (!(body instanceof ServerPlayer p)) return;
        Ghost.onDeath(p);
        List<Component> lines = new ArrayList<>(organs(body));
        lines.addAll(notes(body));
        if (p.connection.hasChannel(Report.TYPE)) PacketDistributor.sendToPlayer(p, new Report(true, cause, lines, Ghost.minutes(p)));
    }

    static Component causeOf(LivingEntity body) {
        return CAUSES.getOrDefault(body, text("cause.unknown"));
    }

    private static Component cause(LivingEntity body, DamageSource source) {
        var state = Injuries.of(body);
        var key = source.typeHolder().unwrapKey().map(k -> k.location()).orElse(Injuries.id(""));
        String own = key.getNamespace().equals(RealHumanCraft.ID) ? key.getPath() : "";
        String artery = worst(state, k -> k.startsWith("artery") && !k.contains(".")), wound = Bodies.worstBleeding(body);
        switch (own) {
            case "bled_out" -> {
                String from = artery != null ? artery : wound;
                return from == null ? text("cause.bled") : text("cause.bled_from", Injuries.name(from));
            }
            case "suffocated" -> {
                String lung = worst(state, k -> k.equals("lung_left") || k.equals("lung_right"));
                return lung == null ? text("cause.air") : text("cause.organ", Injuries.name(lung));
            }
            case "organ_failure" -> {
                String organ = worst(state, k -> k.equals("brain") || k.equals("heart"));
                return organ == null ? text("cause.organs") : text("cause.organ", Injuries.name(organ));
            }
            case "blood_poisoning" -> {
                String from = worst(state, k -> k.endsWith(".infection"));
                return from == null ? text("cause.poisoning") : text("cause.poisoning_from", Injuries.name(from.substring(0, from.indexOf('.'))));
            }
            case "zombie_infection" -> {
                return text("cause.zombie");
            }
            default -> {}
        }
        if (state.getOrDefault("brain", 0f) >= DESTROYED) return text("cause.organ", Injuries.name("brain"));
        var kind = Injuries.kind(source);
        if (kind == Injuries.Kind.BURN || kind == Injuries.Kind.BLAST || kind == Injuries.Kind.FALL) return text("cause." + kind.id());
        if (kind != null) return text("cause.blow", text("blow." + kind.id()), Injuries.name(Injuries.lastHit(body)));
        // Drowning, hunger and whatever other mods bring: Minecraft has words for them.
        return source.getLocalizedDeathMessage(body);
    }

    private static String worst(Map<String, Float> state, Predicate<String> which) {
        return state.entrySet().stream().filter(e -> which.test(e.getKey()) && e.getValue() > DAMAGED).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    private static List<Component> organs(LivingEntity body) {
        var hurt = Injuries.of(body).entrySet().stream().filter(e -> !e.getKey().contains(".") && e.getValue() > DAMAGED)
                .sorted(Map.Entry.<String, Float>comparingByValue(Comparator.reverseOrder())).toList();
        if (hurt.isEmpty()) return List.of();
        var line = text("notes.organs");
        for (int i = 0; i < hurt.size(); i++) line.append(i > 0 ? ", " : " ").append(Injuries.name(hurt.get(i).getKey())).append(" " + Math.round(hurt.get(i).getValue() * 100) + "%");
        return List.of(line);
    }

    /** Newest first. */
    static List<Component> notes(LivingEntity body) {
        List<Component> lines = new ArrayList<>();
        long now = body.level().getGameTime();
        for (var note : NOTES.getOrDefault(body.getUUID(), new ArrayDeque<>()).reversed()) {
            long seconds = (now - note.time) / 20;
            lines.add(seconds < 60 ? text("notes.seconds", seconds, note.what) : text("notes.minutes", seconds / 60, note.what));
        }
        return lines;
    }

    /** What someone with a stethoscope finds out about another body, or about their own. */
    static void examine(ServerPlayer reader, LivingEntity body) {
        List<Component> lines = new ArrayList<>();
        if (body == reader) Exam.of(reader);
        if (!body.isAlive()) {
            lines.add(text("exam.cause", causeOf(body)));
            // Stiffness and decay only tell roughly how long ago it was.
            float rot = Vitals.get(body, Rot.ROT), stiff = Vitals.get(body, "vital.rigor");
            long minutes = Pieces.age(body, body.level()) / 1200;
            lines.add(text(rot > 0.3f ? "exam.since.rotting" : stiff > 0 ? "exam.since.stiff" : "exam.since.fresh", Math.max(1, minutes)));
            lines.addAll(clues(body));
            if (body instanceof ServerPlayer p) {
                String why = Ghost.hopeless(p);
                lines.add(why == null ? text("exam.hope", Ghost.secondsLeft(p) / 60 + 1) : text("hopeless." + why));
            }
        } else lines.addAll(Vitals.describe(Injuries.of(body), body instanceof Player));
        var wounds = Injuries.describe(Injuries.of(body), Bodies.of(body));
        lines.addAll(wounds.isEmpty() ? List.of(text("exam.whole")) : wounds);
        var history = notes(body);
        if (!history.isEmpty()) {
            lines.add(text("exam.history"));
            lines.addAll(history);
        }
        if (reader.connection.hasChannel(Report.TYPE)) PacketDistributor.sendToPlayer(reader, new Report(false, text(body.isAlive() ? "exam.title" : "exam.corpse", body.getDisplayName()), lines, 0));
    }

    /** Which kind of thing made the wounds, and whether the arms were held up against it. */
    private static List<Component> clues(LivingEntity body) {
        var marks = Marks.of(body).stream().filter(m -> m.peak() > 0).toList();
        List<Component> lines = new ArrayList<>(marks.stream()
                .map(m -> (m.seed() & Marks.CLAWS) != 0 ? "claws" : Marks.KINDS.get(m.kind())).distinct().<Component>map(k -> text("exam.weapon." + k)).toList());
        if (marks.stream().anyMatch(m -> m.region().endsWith("forearm") && (m.kind() == 1 || m.kind() == 2))) lines.add(text("exam.defence"));
        return lines;
    }

    private static MutableComponent text(String key, Object... words) {
        return Component.translatable("realhumancraft." + key, words);
    }

    private Journal() {}
}
