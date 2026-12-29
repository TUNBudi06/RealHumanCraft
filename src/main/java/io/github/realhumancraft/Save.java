package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.apache.commons.io.output.CountingOutputStream;

/** Everything saved about bodies says which version of the mod's data it is, so old worlds can always be read. */
final class Save {
    /** 1 had no number at all; 2 only added it. A change of names or values needs a new number and a step in {@link #upgrade}. */
    static final int VERSION = 2;

    private record Numbered<T>(int version, T data) {}

    static <T> Codec<T> numbered(Codec<T> data) {
        Codec<Numbered<T>> now = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("version").forGetter(Numbered::version), data.fieldOf("data").forGetter(Numbered::data)).apply(i, Numbered::new));
        return Codec.withAlternative(now, data, old -> new Numbered<>(1, old)).xmap(Save::upgrade, d -> new Numbered<>(VERSION, d));
    }

    private static <T> T upgrade(Numbered<T> saved) {
        if (saved.version > VERSION) RealHumanCraft.LOG.warn("A body was saved by a newer version of the mod ({}); reading what is known", saved.version);
        return saved.data;
    }

    /** Everything the mod stores with a creature. */
    static final Supplier<List<AttachmentType<?>>> TYPES = () -> List.of(Injuries.STATE, Marks.MARKS, Stuck.STUCK, Exam.LAST, Watches.WORN, Bags.BACK, Care.FLAGS, Grafts.GRAFTS);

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
