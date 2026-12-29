package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/** Where each wound and scar is on the skin. How bad it still is follows from the damage of its region. */
final class Marks {
    /** Channels that show on the skin; the order matches the kinds in native/src/skin.rs. */
    static final List<String> KINDS = List.of("bruise", "cut", "hole", "burn", "bite");
    /** Parts of a player's skin, in the order of PARTS in native/src/skin.rs. */
    static final List<String> PARTS = List.of("head", "body", "left_arm", "right_arm", "left_leg", "right_leg");
    /** Regions of the humanoid template. */
    static final List<String> USUAL = List.of("head", "neck", "chest", "belly", "left_upper_arm", "right_upper_arm", "left_forearm",
            "right_forearm", "left_thigh", "right_thigh", "left_shin", "right_shin");
    private static final int MOST = 48;
    /** In a seed: a torn way out; must match native/wounds/src/skin.rs. */
    private static final int TORN = 1 << 20;
    /** In a seed: the clothes over it are torn; must match the same file. */
    private static final int BARES = 1 << 21;
    /** In a seed: scratched by a paw. */
    static final int CLAWS = 1 << 22;
    /** A stitched cut; must match the same file. A new bit, so older saves read as they are. */
    static final int SEWN = 1 << 23;
    /** How near two wounds are that grow into one. */
    private static final double SAME = 0.2;
    /** Hands stick out of the sleeves, up to this share of an arm. */
    private static final float SLEEVE = 0.3f;

    /**
     * @param spot place on the part of the skin, 0 to 1: x to the left, y up, z to the front
     * @param peak damage of that kind in the region when it was fresh; 0 for a scar
     */
    record Mark(String region, int part, int kind, Vec3 spot, float size, float peak, int seed) {
        static final Codec<Mark> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("region").forGetter(Mark::region), Codec.INT.fieldOf("part").forGetter(Mark::part),
                Codec.INT.fieldOf("kind").forGetter(Mark::kind), Vec3.CODEC.fieldOf("spot").forGetter(Mark::spot),
                Codec.FLOAT.fieldOf("size").forGetter(Mark::size), Codec.FLOAT.fieldOf("peak").forGetter(Mark::peak),
                Codec.INT.fieldOf("seed").forGetter(Mark::seed)).apply(i, Mark::new));

        /** About ten bytes: one for each fraction, and the usual regions by number. */
        static final StreamCodec<ByteBuf, Mark> PACKED = StreamCodec.of((buf, m) -> {
            int usual = USUAL.indexOf(m.region);
            buf.writeByte(usual);
            if (usual < 0) ByteBufCodecs.STRING_UTF8.encode(buf, m.region);
            buf.writeByte(m.part * KINDS.size() + m.kind);
            for (double share : new double[] {m.spot.x, m.spot.y, m.spot.z, m.size, m.peak}) buf.writeByte((int) Math.ceil(Math.clamp(share, 0, 1) * 255));
            VarInt.write(buf, m.seed);
        }, buf -> {
            int usual = buf.readByte();
            String region = usual < 0 ? ByteBufCodecs.STRING_UTF8.decode(buf) : USUAL.get(usual);
            int what = buf.readByte();
            var spot = new Vec3(buf.readUnsignedByte() / 255.0, buf.readUnsignedByte() / 255.0, buf.readUnsignedByte() / 255.0);
            return new Mark(region, what / KINDS.size(), what % KINDS.size(), spot, buf.readUnsignedByte() / 255f, buf.readUnsignedByte() / 255f, VarInt.read(buf));
        });

        String key() {
            return region + "." + KINDS.get(kind);
        }

        /** There is a hole in the clothes. */
        boolean bares() {
            return (seed & BARES) != 0;
        }

        /** Threads hold a cut until it has closed. */
        boolean stitched() {
            return (seed & SEWN) != 0 && peak > 0;
        }

        Mark sewn() {
            return new Mark(region, part, kind, spot, size, peak, seed & ~BARES);
        }

        /** 1 for a fresh wound, 0 for a scar. */
        float left(Map<String, Float> state) {
            return peak <= 0 ? 0 : Math.clamp(state.getOrDefault(key(), 0f) / peak, 0, 1);
        }
    }

    static final AttachmentType<List<Mark>> MARKS = AttachmentType.<List<Mark>>builder(() -> List.of())
            .serialize(Save.stored("marks", Mark.CODEC.listOf())).sync(Net.Traffic.SKIN.counted(Mark.PACKED.apply(ByteBufCodecs.list()))).build();

    /** Tells clients which piece of a player's skin each region covers. */
    record Layout(List<Area> areas) implements CustomPacketPayload {
        record Area(String region, int part, float bottom, float top) {
            static final StreamCodec<ByteBuf, Area> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Area::region, ByteBufCodecs.VAR_INT, Area::part,
                    ByteBufCodecs.FLOAT, Area::bottom, ByteBufCodecs.FLOAT, Area::top, Area::new);
        }

        static final Type<Layout> TYPE = new Type<>(Injuries.id("skin"));
        static final StreamCodec<ByteBuf, Layout> CODEC = Area.CODEC.apply(ByteBufCodecs.list()).map(Layout::new, Layout::areas);

        @Override
        public Type<Layout> type() {
            return TYPE;
        }

        static Layout of(Anatomy anatomy) {
            List<Area> areas = new ArrayList<>();
            for (int i = 0; anatomy != null && i < anatomy.regions().size(); i++) {
                int part = part(anatomy.parts().get(i));
                if (part < 0) continue;
                float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
                for (int j = 0; j < anatomy.regions().size(); j++) {
                    if (part(anatomy.parts().get(j)) != part) continue;
                    low = Math.min(low, anatomy.box(j)[1]);
                    high = Math.max(high, anatomy.box(j)[4]);
                }
                areas.add(new Area(anatomy.regions().get(i), part, (anatomy.box(i)[1] - low) / (high - low), (anatomy.box(i)[4] - low) / (high - low)));
            }
            return new Layout(areas);
        }
    }

    private static int part(String name) {
        return PARTS.indexOf(name.equals("chest") || name.equals("belly") ? "body" : name);
    }

    static List<Mark> of(LivingEntity body) {
        return body.getExistingData(MARKS).orElse(List.of());
    }

    /** A mark for everything a blow did to the skin. */
    static void add(LivingEntity body, Anatomy anatomy, Injuries.Result result, boolean claws, Map<String, Float> before, Map<String, Float> after) {
        List<Mark> marks = new ArrayList<>(of(body));
        var random = body.getRandom();
        for (var area : Layout.of(anatomy).areas) {
            boolean aimed = area.region.equals(result.region());
            for (int kind = 0; kind < KINDS.size(); kind++) {
                String key = area.region + "." + KINDS.get(kind);
                float now = after.getOrDefault(key, 0f), fresh = now - before.getOrDefault(key, 0f);
                if (fresh > (aimed ? 0.02f : 0.08f)) {
                    var mark = mark(area, kind, aimed ? result.entry() : anywhere(random), Math.max(fresh, 0.15f), now, random);
                    // Scratches go with the bruise or the bite of the paw.
                    if (claws && aimed && (kind == 0 || kind == 4)) mark = new Mark(mark.region, mark.part, kind, mark.spot, mark.size, mark.peak, mark.seed | CLAWS);
                    grow(marks, mark);
                }
                // The way out is torn wider than the way in.
                if (kind == 2 && result.exitRegion() != null && area.region.equals(result.exitRegion())) {
                    var out = mark(area, kind, result.exit(), Math.min(1, Math.max(fresh, 0.3f) * 1.5f), Math.max(now, 0.05f), random);
                    marks.add(new Mark(out.region, out.part, out.kind, out.spot, out.size, out.peak, out.seed | TORN));
                }
            }
        }
        if (marks.equals(of(body))) return;
        while (marks.size() > MOST) {
            // Scars make room before open wounds do.
            var oldest = marks.stream().filter(m -> m.peak <= 0).findFirst().orElse(marks.getFirst());
            marks.remove(oldest);
        }
        body.setData(MARKS, List.copyOf(marks));
    }

    /** A wound on top of an open one of its kind makes that one bigger. */
    private static void grow(List<Mark> marks, Mark fresh) {
        for (int i = 0; i < marks.size(); i++) {
            var old = marks.get(i);
            if (old.peak <= 0 || old.kind != fresh.kind || !old.region.equals(fresh.region) || old.spot.distanceTo(fresh.spot) > SAME) continue;
            marks.set(i, new Mark(old.region, old.part, old.kind, old.spot, Math.min(1, old.size + fresh.size / 2), Math.max(old.peak, fresh.peak), old.seed & ~SEWN | fresh.seed & (CLAWS | BARES)));
            return;
        }
        marks.add(fresh);
    }

    /** Puts threads in every open cut of a region, before the cut is closed to a trace. */
    static void stitch(LivingEntity body, String region, Map<String, Float> state) {
        stitch(body, region, state, 1);
    }

    /** @param scar how big the scar gets, compared to the wound */
    static void stitch(LivingEntity body, String region, Map<String, Float> state, float scar) {
        List<Mark> marks = new ArrayList<>(of(body));
        int cut = KINDS.indexOf("cut");
        boolean found = false;
        for (int i = 0; i < marks.size(); i++) {
            var m = marks.get(i);
            if (m.kind != cut || m.peak <= 0 || !m.region.equals(region)) continue;
            marks.set(i, new Mark(region, m.part, cut, m.spot, Math.min(1, m.size * scar), m.peak, m.seed | SEWN));
            found = true;
        }
        // A cut without a mark, from a command or after many other wounds, gets one in front.
        if (!found) for (var m : front(body, region, state.getOrDefault(region + ".cut", 0f))) {
            marks.add(new Mark(region, m.part, cut, m.spot, Math.min(1, m.size * scar), m.peak, m.seed | SEWN));
        }
        if (!marks.equals(of(body))) body.setData(MARKS, List.copyOf(marks));
    }

    /** An open cut down the front of a region, as a surgeon makes it. */
    static void cut(LivingEntity body, String region, float peak) {
        List<Mark> marks = new ArrayList<>(of(body));
        front(body, region, peak).forEach(m -> grow(marks, m));
        body.setData(MARKS, List.copyOf(marks));
    }

    private static List<Mark> front(LivingEntity body, String region, float peak) {
        return Layout.of(Anatomy.of(body)).areas.stream().filter(a -> a.region.equals(region))
                .map(a -> mark(a, KINDS.indexOf("cut"), new Vec3(0.5, 0.5, 1), 0.5f, peak, body.getRandom())).toList();
    }

    static Mark mark(Layout.Area area, int kind, Vec3 spot, float size, float peak, RandomSource random) {
        double y = area.bottom + Math.clamp(spot.y, 0.05, 0.95) * (area.top - area.bottom);
        boolean clothed = kind > 0 && area.part > 0 && !(PARTS.get(area.part).endsWith("arm") && y < SLEEVE);
        return new Mark(area.region, area.part, kind, new Vec3(spot.x, y, spot.z), Math.min(size, 1), peak, random.nextInt(1 << 20) | (clothed ? BARES : 0));
    }

    /** Somewhere on the four sides. */
    private static Vec3 anywhere(RandomSource random) {
        double along = random.nextDouble(), y = random.nextDouble();
        return switch (random.nextInt(4)) {
            case 0 -> new Vec3(0, y, along);
            case 1 -> new Vec3(1, y, along);
            case 2 -> new Vec3(along, y, 0);
            default -> new Vec3(along, y, 1);
        };
    }

    /** Stitches that gave way: the cut is open again. */
    private static boolean torn(Mark m, Map<String, Float> state) {
        return m.stitched() && state.getOrDefault(m.region + ".cut", 0f) > 0.3f;
    }

    /** Healed wounds become scars, or nothing when they were small. */
    static void heal(LivingEntity body, Map<String, Float> after, float seconds) {
        var marks = of(body);
        if (marks.isEmpty()) return;
        boolean fade = ServerConfig.SCARS_FADE.get() && marks.stream().anyMatch(m -> m.peak <= 0);
        if (!fade && marks.stream().noneMatch(m -> m.peak > 0 && !after.containsKey(m.key()) || after.containsKey(m.region + ".lost") || torn(m, after))) return;
        List<Mark> kept = new ArrayList<>();
        for (var m : marks) {
            float size = m.size, peak = m.peak;
            if (after.containsKey(m.region + ".lost")) continue;
            if (peak <= 0 && fade) size -= seconds / 3600;
            else if (peak > 0 && !after.containsKey(m.key())) {
                if (m.kind == 0) continue;
                peak = 0;
            }
            if (peak > 0 || size >= 0.12f) kept.add(new Mark(m.region, m.part, m.kind, m.spot, size, peak, torn(m, after) ? m.seed & ~SEWN : m.seed));
        }
        if (kept.isEmpty()) body.removeData(MARKS);
        else body.setData(MARKS, List.copyOf(kept));
    }

    static void keepScars(LivingEntity from, LivingEntity to) {
        var scars = of(from).stream().map(m -> new Mark(m.region, m.part, m.kind, m.spot, m.size, 0, m.seed & ~(BARES | SEWN))).filter(m -> m.kind > 0 && m.size >= 0.12f).toList();
        if (!scars.isEmpty()) to.setData(MARKS, scars);
    }

    private Marks() {}
}
