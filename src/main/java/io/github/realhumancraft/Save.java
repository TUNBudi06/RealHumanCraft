package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.apache.commons.io.output.CountingOutputStream;

/**
 * What this mod writes into a world has one format number, so old worlds can always be read. Attachments carry it in
 * themselves, a creature in its own data, and the world in a file. Without a number means 0.
 */
final class Save {
    /** One step from each older format to the next; a change of names or values adds one. */
    private static final List<Consumer<LivingEntity>> STEPS = List.of(
            // Health points that are missing become harm to the body.
            Health::moveIn,
            // Attachments got a number of their own, which {@link #numbered} reads either way.
            body -> {});
    static final int VERSION = 2;

    private static final String FORMAT = RealHumanCraft.ID + ":format", KEPT = RealHumanCraft.ID + ":kept";
    private static final String MARKER = "data/realhumancraft_format.txt", BACKUPS = "realhumancraft-backups";
    private static final int BACKUPS_KEPT = 3;
    /** The backup of this world failed, so nothing that can't be undone happens to it. */
    static volatile boolean held;
    /** The format of the open world, if a newer version of the mod wrote it; else 0. */
    static volatile int newer;

    /** Brings a creature loaded from the world up to date, once. */
    static void migrate(LivingEntity body) {
        var data = body.getPersistentData();
        int have = data.getInt(FORMAT);
        if (held || have >= VERSION) return;
        for (int i = have; i < VERSION; i++) STEPS.get(i).accept(body);
        data.putInt(FORMAT, VERSION);
    }

    /** A new creature has nothing old to bring along. */
    static void stamp(LivingEntity body) {
        var data = body.getPersistentData();
        if (!held && data.getInt(FORMAT) < VERSION) data.putInt(FORMAT, VERSION);
    }

    /** True while this creature must stay as it was saved. */
    static boolean waits(LivingEntity body) {
        return held && body.getPersistentData().getInt(FORMAT) < VERSION;
    }

    /** Before anything of a world is loaded: makes a backup if its format is another one than ours. */
    private static final String TOLD = "data/realhumancraft_told.txt";
    /** The open world, and whether its players are yet to hear that its data grows. */
    private static volatile Path world;
    private static volatile boolean owed;

    static void open(Path world) {
        held = false;
        newer = 0;
        Save.world = world;
        owed = !Files.exists(world.resolve(TOLD));
        var marker = world.resolve(MARKER);
        int have = 0;
        try {
            if (Files.exists(marker)) have = Integer.parseInt(Files.readString(marker).trim());
        } catch (IOException | NumberFormatException e) {
            RealHumanCraft.LOG.warn("The format number of this world can't be read", e);
        }
        if (have == VERSION) return;
        if (have > VERSION) {
            newer = have;
            RealHumanCraft.LOG.warn("THIS WORLD WAS SAVED BY A NEWER VERSION OF REAL HUMAN CRAFT (format {}, this one knows {}). Data it does not know may be lost; go back to the newer version.", have, VERSION);
        }
        try {
            // A world that nobody has played yet has nothing to lose.
            if (Files.isDirectory(world.resolve("playerdata")) || Files.isDirectory(world.resolve("region"))) {
                var made = backup(world, have);
                RealHumanCraft.LOG.info("Backup of the world's data before format {} becomes {}: {}", have, VERSION, BACKUPS + "/" + made.getFileName());
            }
            if (have > VERSION) return;
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, Integer.toString(VERSION));
        } catch (IOException | RuntimeException e) {
            held = true;
            RealHumanCraft.LOG.error("THE BACKUP OF THIS WORLD FAILED, so its old data is not migrated; the next start tries again", e);
        }
    }

    /**
     * level.dat, the players, the creatures and everything of this mod in one compressed file; the last few are kept.
     * Terrain is not touched by a migration and stays out.
     */
    static Path backup(Path world, int from) throws IOException {
        var folder = Files.createDirectories(world.resolve(BACKUPS));
        var name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")) + "-format" + from + ".zip";
        var part = folder.resolve(name + ".part");
        List<Path> files;
        try (var all = Files.walk(world)) {
            files = all.filter(f -> Files.isRegularFile(f) && stored(world.relativize(f))).toList();
        }
        try (var zip = new ZipOutputStream(Files.newOutputStream(part))) {
            for (var file : files) {
                zip.putNextEntry(new ZipEntry(world.relativize(file).toString().replace('\\', '/')));
                Files.copy(file, zip);
                zip.closeEntry();
            }
        }
        var made = Files.move(part, folder.resolve(name));
        try (var all = Files.list(folder)) {
            var old = all.filter(f -> f.toString().endsWith(".zip")).sorted(Comparator.reverseOrder()).skip(BACKUPS_KEPT).toList();
            for (var f : old) Files.delete(f);
        }
        return made;
    }

    /** Bytes of this mod's own files in the open world, its backups included; -1 if it can't be read. */
    static long disk() {
        var at = world;
        if (at == null) return -1;
        try (var all = Files.walk(at)) {
            return all.filter(f -> Files.isRegularFile(f) && mine(at.relativize(f))).mapToLong(f -> {
                try {
                    return Files.size(f);
                } catch (IOException e) {
                    return 0;
                }
            }).sum();
        } catch (IOException | java.io.UncheckedIOException e) {
            return -1;
        }
    }

    private static boolean mine(Path file) {
        for (var part : file) if (part.toString().startsWith(RealHumanCraft.ID)) return true;
        return false;
    }

    /**
     * Once for each world, new or opened with this mod for the first time: whoever may run it hears that what the
     * mod keeps grows with time and no limit, and how big it is now.
     */
    static void warn(net.minecraft.server.level.ServerPlayer player) {
        if (!owed) return;
        if (!player.hasPermissions(2) && !player.server.isSingleplayerOwner(player.getGameProfile())) return;
        owed = false;
        long bytes = disk();
        player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realhumancraft.world.grows", String.format(java.util.Locale.ROOT, "%.1f", Math.max(0, bytes) / 1048576.0))
                .withStyle(net.minecraft.ChatFormatting.YELLOW));
        try {
            Files.createDirectories(world.resolve(TOLD).getParent());
            Files.writeString(world.resolve(TOLD), "told\n");
        } catch (IOException e) {
            RealHumanCraft.LOG.warn("Could not note that this world's players were told its data grows", e);
        }
    }

    private static boolean stored(Path file) {
        var first = file.getName(0).toString();
        if (first.equals(BACKUPS)) return false;
        if (file.toString().equals("level.dat") || first.equals("playerdata")) return true;
        for (var part : file) if (part.toString().equals("entities") || part.toString().startsWith(RealHumanCraft.ID)) return true;
        return false;
    }

    private record Numbered<T>(int version, T data) {}

    static <T> Codec<T> numbered(Codec<T> data) {
        Codec<Numbered<T>> now = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("version").forGetter(Numbered::version), data.fieldOf("data").forGetter(Numbered::data)).apply(i, Numbered::new));
        return Codec.withAlternative(now, data, old -> new Numbered<>(1, old)).xmap(Save::upgrade, d -> new Numbered<>(VERSION, d));
    }

    /** An attachment that loses nothing: what can't be read, or comes from a newer version, is also kept as it was. */
    static <T> IAttachmentSerializer<Tag, T> stored(String name, Codec<T> data) {
        var codec = numbered(data);
        return new IAttachmentSerializer<>() {
            @Override
            public T read(IAttachmentHolder holder, Tag tag, HolderLookup.Provider provider) {
                var result = codec.parse(provider.createSerializationContext(NbtOps.INSTANCE), tag);
                boolean later = tag instanceof CompoundTag c && c.getInt("version") > VERSION;
                if ((later || result.isError()) && holder instanceof Entity entity) keep(entity, name, tag);
                // What could be read stays in use. With nothing at all the game logs the error and skips it.
                return result.resultOrPartial(error -> RealHumanCraft.LOG.error("Saved {} is partly unreadable and kept aside: {}", name, error)).orElseThrow();
            }

            @Override
            public Tag write(T value, HolderLookup.Provider provider) {
                return codec.encodeStart(provider.createSerializationContext(NbtOps.INSTANCE), value).getOrThrow();
            }
        };
    }

    private static void keep(Entity entity, String name, Tag tag) {
        var kept = entity.getPersistentData().getCompound(KEPT);
        // The first copy is the one that still has everything.
        if (!kept.contains(name)) kept.put(name, tag.copy());
        entity.getPersistentData().put(KEPT, kept);
    }

    private static <T> T upgrade(Numbered<T> saved) {
        if (saved.version > VERSION) RealHumanCraft.LOG.warn("A body was saved by a newer version of the mod ({}); reading what is known", saved.version);
        return saved.data;
    }

    /** Everything the mod stores with a creature. */
    static final Supplier<List<AttachmentType<?>>> TYPES = () -> List.of(Injuries.STATE, Marks.MARKS, Stuck.STUCK, Exam.LAST, Watches.WORN, Bags.BACK, Care.FLAGS, Grafts.GRAFTS, Grapple.BOUND, Grapple.GIVEN);

    /** Bytes this creature takes in the save, before the world file is compressed. */
    static long size(LivingEntity entity) {
        var all = new CompoundTag();
        entity.saveWithoutId(all);
        var own = new CompoundTag();
        var stored = all.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        for (String key : stored.getAllKeys()) if (key.startsWith(RealHumanCraft.ID + ":")) own.put(key, stored.get(key));
        try (var out = new CountingOutputStream(OutputStream.nullOutputStream())) {
            NbtIo.write(own, new DataOutputStream(out));
            return out.getByteCount();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Save() {}
}
