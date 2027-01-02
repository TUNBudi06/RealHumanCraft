package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ShortOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sends bodies to the players who see them: only what changed, as half-precision numbers under short key numbers.
 * Others learn less than the owner, and far away only what is visible from there. Minecraft compresses the packets.
 */
final class Net {
    /** What costs bandwidth, for /bodysim net and the panel. */
    enum Traffic {
        BODIES, SKIN, ARROWS, WATCHES, REACTIONS, DEATHS;

        final LongAdder sent = new LongAdder(), received = new LongAdder();
        /** Bytes per second, smoothed. */
        double out, in;
        private long sentBefore, receivedBefore;

        /** Counts what really goes over the network; a world of your own sends some things without packing them. */
        <B extends ByteBuf, T> StreamCodec<B, T> counted(StreamCodec<? super B, T> codec) {
            return StreamCodec.of((buf, value) -> {
                int from = buf.writerIndex();
                codec.encode(buf, value);
                sent.add(buf.writerIndex() - from);
            }, buf -> {
                int from = buf.readerIndex();
                T value = codec.decode(buf);
                received.add(buf.readerIndex() - from);
                return value;
            });
        }
    }

    /** New names, in the order of their numbers. */
    record Keys(int from, List<String> names) implements CustomPacketPayload {
        static final Type<Keys> TYPE = new Type<>(Injuries.id("keys"));
        static final StreamCodec<ByteBuf, Keys> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Keys::from,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Keys::names, Keys::new);

        @Override
        public Type<Keys> type() {
            return TYPE;
        }
    }

    /** @param whole forget what was known before; data holds pairs of key number and value, where 0 means healthy */
    record Change(int entity, boolean whole, byte[] data) implements CustomPacketPayload {
        static final Type<Change> TYPE = new Type<>(Injuries.id("change"));
        static final StreamCodec<ByteBuf, Change> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Change::entity,
                ByteBufCodecs.BOOL, Change::whole, ByteBufCodecs.BYTE_ARRAY, Change::data, Change::new);

        @Override
        public Type<Change> type() {
            return TYPE;
        }
    }

    /** Blocks from which only the visible things are sent, and how often in ticks. */
    static final int FAR_AWAY = 48;
    private static final int FAR_EVERY = 40;
    private static final int OWN = 0, NEAR = 1, FAR = 2, UNKNOWN = -1;
    /** Packet header, entity number and lengths. */
    private static final int WRAPPING = 24;
    /** Nobody but the owner has any use for these. */
    private static final List<String> PRIVATE = List.of("vital.protein", "vital.carbs", "vital.vitamins", "vital.water", "vital.pulse",
            "vital.pressure", "vital.bites", "vital.trauma", "vital.zombie",
            "vital.numb", "vital.boost", "vital.saline", "vital.transfused",
            "vital.stinger", "vital.throat", "vital.allergy", "vital.anaphylaxis",
            "vital.anaesthesia", "vital.inhaled", "vital.immune", "vital.sepsis");

    /** What limbs look like that are not whole. */
    private static final List<String> SHAPE = List.of("at", "digits", "hang", "prosthetic");

    /** How each key travels. Exact ones decide about rules that both sides must agree on. */
    private record Key(int number, boolean mine, boolean visible, boolean exact) {}

    /** What the watchers of one body know, for each distance. */
    private static final class Body {
        final LivingEntity entity;
        final Map<ServerPlayer, Integer> watchers = new IdentityHashMap<>();
        final Int2ShortOpenHashMap[] known = {new Int2ShortOpenHashMap(0), new Int2ShortOpenHashMap(0), new Int2ShortOpenHashMap(0)};
        final Object[] from = new Object[3];

        Body(LivingEntity entity) {
            this.entity = entity;
            if (entity.level() instanceof ServerLevel level) level.getChunkSource().chunkMap.getPlayersWatching(entity).forEach(p -> watchers.put(p, UNKNOWN));
            if (entity instanceof ServerPlayer p) watchers.put(p, UNKNOWN);
        }
    }

    private static final class Receiver {
        int keys;
        double budget;
    }

    private static final Map<String, Key> KEYS = new HashMap<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static final Int2ObjectOpenHashMap<Body> BODIES = new Int2ObjectOpenHashMap<>();
    private static final Map<Object, Receiver> RECEIVERS = new WeakHashMap<>();
    /** Updates held back because a player's share was used up. */
    static int late;
    private static int ticks;

    // --- Server -------------------------------------------------------------

    static void tick(MinecraftServer server) {
        ticks++;
        for (var player : server.getPlayerList().getPlayers()) {
            var receiver = receiver(player);
            double limit = ServerConfig.BANDWIDTH.get() * 1024.0;
            receiver.budget = Math.min(limit * 2, receiver.budget + limit / 20);
            body(player);
        }
        for (var e : Vitals.wounded()) body(e);
        // Those close by first, in case there is not enough for all.
        for (int level = OWN; level <= FAR; level++) for (var body : BODIES.values()) publish(body, level);
        BODIES.values().removeIf(b -> b.entity.isRemoved() || !(b.entity instanceof Player) && Injuries.of(b.entity).isEmpty() && idle(b));
        if (ticks % 20 == 0) for (var t : Traffic.values()) {
            long sent = t.sent.sum(), received = t.received.sum();
            t.out += (sent - t.sentBefore - t.out) * 0.3;
            t.in += (received - t.receivedBefore - t.in) * 0.3;
            t.sentBefore = sent;
            t.receivedBefore = received;
        }
    }

    /** At once, for what must arrive before the next packet. */
    static void now(LivingEntity entity) {
        if (Injuries.of(entity).isEmpty() && !BODIES.containsKey(entity.getId())) return;
        var body = body(entity);
        for (int level = OWN; level <= FAR; level++) publish(body, level);
    }

    /** The player's game has just made this creature and knows nothing about it. */
    static void onSeen(ServerPlayer player, LivingEntity entity) {
        var body = BODIES.get(entity.getId());
        if (body != null && body.entity == entity) body.watchers.put(player, UNKNOWN);
    }

    /** To everyone who sees this body, and to itself. */
    static void tell(LivingEntity body, CustomPacketPayload what) {
        PacketDistributor.sendToPlayersTrackingEntity(body, what);
        if (body instanceof ServerPlayer p && listens(p, what.type())) PacketDistributor.sendToPlayer(p, what);
    }

    /**
     * The same, but only to players with a game behind them that takes it, among those who have the body's chunk: for
     * what happens to mobs often, around the made-up players of the tests too.
     */
    static void tellNear(LivingEntity body, CustomPacketPayload what) {
        if (!(body.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        for (var p : level.getChunkSource().chunkMap.getPlayers(new net.minecraft.world.level.ChunkPos(body.blockPosition()), false)) {
            if (listens(p, what.type())) PacketDistributor.sendToPlayer(p, what);
        }
    }

    /** Whether there is a game behind this player that takes it: those that other mods or the tests make up have none. */
    static boolean listens(ServerPlayer p, CustomPacketPayload.Type<?> type) {
        return p.connection != null && p.connection.getConnection().channel() != null && p.connection.hasChannel(type);
    }

    static void onLost(ServerPlayer player, LivingEntity entity) {
        var body = BODIES.get(entity.getId());
        if (body != null) body.watchers.remove(player);
    }

    static void clear() {
        BODIES.clear();
        RECEIVERS.clear();
        KEYS.clear();
        NAMES.clear();
        late = 0;
    }

    static int bodies() {
        return BODIES.size();
    }

    private static Body body(LivingEntity entity) {
        var body = BODIES.get(entity.getId());
        if (body == null || body.entity != entity) BODIES.put(entity.getId(), body = new Body(entity));
        return body;
    }

    private static Receiver receiver(ServerPlayer player) {
        return RECEIVERS.computeIfAbsent(player.connection, c -> new Receiver());
    }

    /** True when everyone knows that this creature is well. */
    private static boolean idle(Body body) {
        return body.watchers.values().stream().allMatch(level -> level != UNKNOWN && body.known[level].isEmpty());
    }

    private static int levelFor(ServerPlayer player, LivingEntity entity) {
        return player == entity ? OWN : player.distanceToSqr(entity) > FAR_AWAY * FAR_AWAY ? FAR : NEAR;
    }

    private static void publish(Body body, int level) {
        var state = Injuries.of(body.entity);
        boolean due = state != body.from[level] && (level != FAR || (ticks + body.entity.getId()) % Cost.NETWORK.pick(FAR_EVERY, 60, 80, 120) == 0), looked = false;
        // One new watcher brings the shared record up to date, so the others must hear of it too.
        for (var w : body.watchers.entrySet()) due |= w.getValue() != level && levelFor(w.getKey(), body.entity) == level;
        if (!due) return;
        Change part = null, whole = null;
        for (var watcher : body.watchers.entrySet()) {
            var player = watcher.getKey();
            if (levelFor(player, body.entity) != level || player.connection == null) continue;
            boolean fresh = watcher.getValue() != level;
            if (!looked) part = changes(body, level, state);
            looked = true;
            if (fresh && whole == null) whole = whole(body, level);
            // Nothing to tell about a creature that was always well.
            boolean dull = fresh && watcher.getValue() == UNKNOWN && whole.data.length == 0 && level != OWN;
            var message = fresh ? whole : part;
            if (message == null || dull) {
                watcher.setValue(level);
                continue;
            }
            var receiver = receiver(player);
            int size = message.data.length + WRAPPING;
            if (level != OWN && receiver.budget < size) {
                watcher.setValue(UNKNOWN);
                late++;
                continue;
            }
            receiver.budget -= size;
            Traffic.BODIES.sent.add(size);
            watcher.setValue(level);
            if (!listens(player, Change.TYPE)) continue;
            if (receiver.keys < NAMES.size()) {
                PacketDistributor.sendToPlayer(player, new Keys(receiver.keys, List.copyOf(NAMES.subList(receiver.keys, NAMES.size()))));
                receiver.keys = NAMES.size();
            }
            PacketDistributor.sendToPlayer(player, message);
        }
    }

    /** Brings what is known at that distance up to date and packs the difference; null when nobody would notice any. */
    private static Change changes(Body body, int level, Map<String, Float> state) {
        var known = body.known[level];
        body.from[level] = state;
        var out = Unpooled.buffer();
        for (var e : state.entrySet()) {
            var key = KEYS.computeIfAbsent(e.getKey(), Net::key);
            if (level != OWN && key.mine || level == FAR && !key.visible) continue;
            short now = Float.floatToFloat16(e.getValue());
            float was = Float.float16ToFloat(known.get(key.number)), value = Float.float16ToFloat(now);
            float slack = key.exact ? 0 : level == FAR ? 0.1f : 0.002f + 0.004f * Math.abs(was);
            if (value == was || value != 0 && was != 0 && Math.abs(value - was) <= slack) continue;
            write(out, key.number, now);
            if (value == 0) known.remove(key.number);
            else known.put(key.number, now);
        }
        known.keySet().removeIf((int number) -> {
            if (state.containsKey(NAMES.get(number))) return false;
            write(out, number, (short) 0);
            return true;
        });
        return out.isReadable() ? change(body, false, out) : null;
    }

    private static Change whole(Body body, int level) {
        var out = Unpooled.buffer();
        body.known[level].int2ShortEntrySet().fastForEach(e -> write(out, e.getIntKey(), e.getShortValue()));
        return change(body, true, out);
    }

    private static Change change(Body body, boolean whole, ByteBuf out) {
        byte[] data = new byte[out.readableBytes()];
        out.readBytes(data);
        return new Change(body.entity.getId(), whole, data);
    }

    private static void write(ByteBuf out, int number, short value) {
        VarInt.write(out, number);
        out.writeShort(value);
    }

    private static Key key(String name) {
        NAMES.add(name);
        boolean visible = name.endsWith(".lost") || name.equals("vital.out") || name.equals(Vitals.TUMBLE) || name.equals("vital.rigor") || name.equals(Rot.ROT) || name.equals("vital.zombie") || name.equals(Carry.BRACE) || name.equals(Actions.MEDIC) || name.equals(Pieces.PIECE) || SHAPE.contains(name.substring(name.indexOf('.') + 1)) || name.equals(Vitals.REST) || name.equals(Company.KEEPING) || Marks.KINDS.contains(name.substring(name.indexOf('.') + 1)) || name.endsWith(".muscle") || name.endsWith(".bone") || name.endsWith(".crooked") || name.endsWith(".dislocated") || name.endsWith(".loose");
        return new Key(NAMES.size() - 1, PRIVATE.contains(name), visible, name.startsWith("spine") || name.endsWith(".bone") || name.endsWith(".lost") || name.endsWith(".dislocated") || name.endsWith(".loose") || SHAPE.contains(name.substring(name.indexOf('.') + 1)));
    }

    // --- Client -------------------------------------------------------------

    /** Kept apart from the server's, because both run in one program in a world of your own. */
    private static final List<String> LEARNT = new ArrayList<>();

    static void receive(Keys keys) {
        LEARNT.subList(Math.min(keys.from, LEARNT.size()), LEARNT.size()).clear();
        LEARNT.addAll(keys.names);
    }

    static void receive(Level level, Change change) {
        Traffic.BODIES.received.add(change.data.length + WRAPPING);
        if (!(level.getEntity(change.entity) instanceof LivingEntity entity)) return;
        var after = apply(change.whole ? Map.of() : Injuries.of(entity), change.data, LEARNT);
        boolean lay = Vitals.limp(entity) || Vitals.crawls(entity);
        entity.setData(Injuries.STATE, after);
        if (lay != (Vitals.limp(entity) || Vitals.crawls(entity))) entity.refreshDimensions();
    }

    static Map<String, Float> apply(Map<String, Float> before, byte[] data, List<String> names) {
        Map<String, Float> after = Injuries.copy(before);
        var in = Unpooled.wrappedBuffer(data);
        while (in.isReadable()) {
            int number = VarInt.read(in);
            float value = Float.float16ToFloat(in.readShort());
            if (number >= names.size()) continue;
            if (value == 0) after.remove(names.get(number));
            else after.put(names.get(number), value);
        }
        return after;
    }

    private Net() {}
}
