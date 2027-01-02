package io.github.realhumancraft;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.zip.CRC32;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;

/**
 * What each village keeps of its people, one file per village (its meeting place): who lives there, with their
 * name, age, traits and needs as last seen, so that a village can be known while nobody is near it. A file is written
 * to a temporary one and swapped in, carries a version and a checksum, and the last five are kept; a file that does
 * not read is left for its newest good copy, without touching any other village.
 */
final class Villages {
    static final int VERSION = 1;
    private static final int MAGIC = 0x52484356, COPIES = 5;
    /** By village, then by villager. */
    private static final Map<String, Map<UUID, CompoundTag>> ALL = new HashMap<>();
    private static final java.util.Set<String> CHANGED = new java.util.HashSet<>();
    private static Path folder;

    static synchronized void open(Path world) {
        ALL.clear();
        CHANGED.clear();
        folder = world.resolve("data/realhumancraft/villages");
    }

    /** The village of a villager: the meeting place it knows, or null. */
    static String of(Villager v) {
        return v.getBrain().getMemory(MemoryModuleType.MEETING_POINT).map(Villages::name).orElse(null);
    }

    static String name(GlobalPos at) {
        return at.dimension().location().toString().replace(':', '_') + "_" + at.pos().getX() + "_" + at.pos().getY() + "_" + at.pos().getZ();
    }

    /** Notes who this villager is now, in its village's record. */
    static synchronized void seen(Villager v) {
        var village = of(v);
        var who = v.hasData(Identity.IDENTITY) ? v.getData(Identity.IDENTITY) : null;
        if (village == null || who == null || folder == null) return;
        var tag = new CompoundTag();
        tag.putString("name", who.name());
        tag.putInt("age", who.age());
        var traits = new ListTag();
        who.traits().forEach(t -> traits.add(IntTag.valueOf(t)));
        tag.put("traits", traits);
        var needs = new ListTag();
        v.getData(Identity.NEED).forEach(n -> needs.add(FloatTag.valueOf(n)));
        tag.put("needs", needs);
        tag.putLong("seen", v.level().getGameTime());
        var people = people(village);
        // Who moved to another village is no longer here.
        ALL.forEach((other, there) -> {
            if (!other.equals(village) && there.remove(v.getUUID()) != null) CHANGED.add(other);
        });
        people.put(v.getUUID(), tag);
        CHANGED.add(village);
    }

    /** The people of a village as last recorded, read from its file the first time. */
    static synchronized Map<UUID, CompoundTag> people(String village) {
        return ALL.computeIfAbsent(village, Villages::read);
    }

    /** Writes every village that changed; at a world save and when the server stops. */
    static synchronized void save() {
        if (folder == null) return;
        for (var village : CHANGED) {
            try {
                write(village, ALL.getOrDefault(village, Map.of()));
            } catch (IOException e) {
                RealHumanCraft.LOG.warn("The record of village {} could not be written; the old one stays", village, e);
            }
        }
        CHANGED.clear();
    }

    private static Path file(String village, int copy) {
        return folder.resolve(village + (copy == 0 ? ".dat" : ".dat." + copy));
    }

    private static void write(String village, Map<UUID, CompoundTag> people) throws IOException {
        var root = new CompoundTag();
        root.putInt("version", VERSION);
        var list = new ListTag();
        people.forEach((id, tag) -> {
            var one = tag.copy();
            one.putUUID("id", id);
            list.add(one);
        });
        root.put("people", list);
        var packed = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, packed);
        byte[] body = packed.toByteArray();
        var crc = new CRC32();
        crc.update(body);
        var all = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(all)) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeLong(crc.getValue());
            out.write(body);
        }
        Files.createDirectories(folder);
        var part = folder.resolve(village + ".part");
        Files.write(part, all.toByteArray());
        // The older copies move down one, the oldest goes.
        for (int copy = COPIES - 1; copy >= 1; copy--) {
            var from = file(village, copy - 1);
            if (Files.exists(from)) Files.move(from, file(village, copy), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(part, file(village, 0), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /** The newest copy that reads and checks out; an empty village if none does. */
    private static Map<UUID, CompoundTag> read(String village) {
        for (int copy = 0; copy < COPIES; copy++) {
            var file = file(village, copy);
            if (folder == null || !Files.exists(file)) continue;
            try {
                var people = decode(Files.readAllBytes(file));
                if (copy > 0) RealHumanCraft.LOG.warn("The record of village {} was damaged; copy {} back is used", village, copy);
                return people;
            } catch (IOException | RuntimeException e) {
                RealHumanCraft.LOG.warn("Copy {} of village {}'s record does not read: {}", copy, village, e.toString());
            }
        }
        return new HashMap<>();
    }

    static Map<UUID, CompoundTag> decode(byte[] bytes) throws IOException {
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readInt() != MAGIC) throw new IOException("not a village record");
            int version = in.readInt();
            if (version > VERSION) throw new IOException("made by a newer version (" + version + ")");
            long sum = in.readLong();
            byte[] body = in.readAllBytes();
            var crc = new CRC32();
            crc.update(body);
            if (crc.getValue() != sum) throw new IOException("checksum does not match");
            var root = NbtIo.readCompressed(new ByteArrayInputStream(body), NbtAccounter.unlimitedHeap());
            Map<UUID, CompoundTag> people = new HashMap<>();
            for (Tag t : root.getList("people", Tag.TAG_COMPOUND)) {
                var one = (CompoundTag) t;
                people.put(one.getUUID("id"), one);
            }
            return people;
        }
    }

    private Villages() {}
}
