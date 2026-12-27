package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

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

    private Save() {}
}
