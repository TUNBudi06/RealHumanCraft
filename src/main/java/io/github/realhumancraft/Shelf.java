package io.github.realhumancraft;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

/**
 * One kind of JSON file from data packs. They are compiled once into a single file on disk, which Rust maps into memory,
 * and a page becomes an object only when something needs it. Other files, or another version of the mod, make a new one.
 */
abstract class Shelf<T> extends SimplePreparableReloadListener<Map<ResourceLocation, byte[]>> {
    /** Goes up whenever the compiled form of any page changes. */
    private static final int FORMAT = 3;
    /** Compiled files kept for each kind, so worlds with different data packs don't rebuild each other's. */
    private static final int KEPT = 4;
    private static ByteBuffer room = bytes(1 << 16);

    private final String folder;
    private final int number;
    private Set<ResourceLocation> names = Set.of();
    /** Everything, when it can't be kept on disk; otherwise null. */
    private Map<ResourceLocation, byte[]> held = Map.of();
    private final Map<ResourceLocation, Optional<T>> used = new ConcurrentHashMap<>();

    Shelf(String folder, int number) {
        this.folder = folder;
        this.number = number;
    }

    abstract byte[] compile(JsonElement json, Function<ResourceLocation, JsonElement> files);

    abstract T read(byte[] page);

    /** Null when there is no usable file for it. */
    T get(ResourceLocation id) {
        var known = used.get(id);
        if (known != null) return known.orElse(null);
        byte[] page = page(id);
        // After an error it is worth trying again.
        if (page == null && names.contains(id)) return null;
        used.put(id, Optional.ofNullable(page).map(this::read));
        return get(id);
    }

    Set<ResourceLocation> names() {
        return names;
    }

    /** Everything, to send it to someone who has no files. */
    Map<ResourceLocation, byte[]> pages() {
        Map<ResourceLocation, byte[]> all = new HashMap<>();
        for (var id : names) if (page(id) instanceof byte[] page) all.put(id, page);
        return all;
    }

    /** What the server has holds until this game reads files of its own. */
    void receive(Map<ResourceLocation, byte[]> pages) {
        used.clear();
        held = pages;
        names = pages.keySet();
    }

    int inUse() {
        return used.size();
    }

    byte[] page(ResourceLocation id) {
        if (!names.contains(id)) return null;
        if (held != null) return held.get(id);
        synchronized (Shelf.class) {
            int length = NativeEngine.cacheRead(number, id.toString(), room, room.capacity());
            // Asked once more at once: a page is only read.
            if (length == Engine.PANICKED) {
                Engine.Part.CACHE.failed(length);
                length = NativeEngine.cacheRead(number, id.toString(), room, room.capacity());
            }
            if (length > room.capacity()) {
                room = bytes(length);
                length = NativeEngine.cacheRead(number, id.toString(), room, length);
            }
            if (length < 0) {
                RealHumanCraft.LOG.error("{} {} could not be read from the cache ({})", folder, id, length);
                return null;
            }
            byte[] page = new byte[length];
            room.get(0, page);
            return page;
        }
    }

    @Override
    protected Map<ResourceLocation, byte[]> prepare(ResourceManager manager, ProfilerFiller profiler) {
        var paths = FileToIdConverter.json(folder);
        Map<ResourceLocation, byte[]> files = new TreeMap<>();
        paths.listMatchingResources(manager).forEach((path, resource) -> {
            try (var in = resource.open()) {
                files.put(paths.fileToId(path), in.readAllBytes());
            } catch (IOException e) {
                RealHumanCraft.LOG.error("{} can't be read", path, e);
            }
        });
        return files;
    }

    @Override
    protected void apply(Map<ResourceLocation, byte[]> files, ResourceManager manager, ProfilerFiller profiler) {
        used.clear();
        held = null;
        try {
            Path dir = FMLPaths.GAMEDIR.get().resolve("realhumancraft/cache"), file = dir.resolve(folder + "-" + hash(files) + ".bin");
            boolean known = Files.exists(file) && NativeEngine.cacheOpen(number, file.toString()) >= 0;
            if (!known) {
                held = compile(files);
                // Something wrong in a file must be in the log every time, so then nothing is kept.
                if (held.size() == files.size() && write(dir, file) && NativeEngine.cacheOpen(number, file.toString()) == held.size()) held = null;
            }
            names = held != null ? held.keySet() : NativeEngine.cacheNames(number).lines().map(ResourceLocation::parse).collect(Collectors.toUnmodifiableSet());
            RealHumanCraft.LOG.info("{} {} files {}", names.size(), folder, known ? "found in the cache" : held == null ? "compiled into the cache" : "kept in memory");
        } catch (IOException | LinkageError e) {
            RealHumanCraft.LOG.warn("No cache for {}, it stays in memory: {}", folder, e.toString());
            held = compile(files);
            names = held.keySet();
        }
    }

    private Map<ResourceLocation, byte[]> compile(Map<ResourceLocation, byte[]> files) {
        Map<ResourceLocation, JsonElement> json = new HashMap<>();
        Map<ResourceLocation, byte[]> pages = new HashMap<>();
        files.forEach((id, text) -> {
            try {
                json.put(id, JsonParser.parseString(new String(text, StandardCharsets.UTF_8)));
            } catch (RuntimeException e) {
                RealHumanCraft.LOG.error("{} file {} is not JSON: {}", folder, id, e.getMessage());
            }
        });
        json.forEach((id, element) -> {
            try {
                pages.put(id, compile(element, json::get));
            } catch (RuntimeException e) {
                RealHumanCraft.LOG.error("{} file {} is not usable, that creature gets an automatic one: {}", folder, id, e.getMessage());
            }
        });
        return pages;
    }

    private boolean write(Path dir, Path file) throws IOException {
        Files.createDirectories(dir);
        int size = 0;
        for (var e : held.entrySet()) size += 8 + e.getKey().toString().length() + e.getValue().length;
        var out = bytes(size);
        held.forEach((id, page) -> {
            byte[] name = id.toString().getBytes(StandardCharsets.UTF_8);
            out.putInt(name.length).putInt(page.length).put(name).put(page);
        });
        if (NativeEngine.cacheWrite(file.toString(), out, size) != held.size()) return false;
        List<Path> old;
        try (var all = Files.list(dir)) {
            old = all.filter(p -> p.getFileName().toString().matches(folder + "-[0-9a-f]{16}\\.bin")).sorted((a, b) -> Long.compare(changed(b), changed(a))).skip(KEPT).toList();
        }
        for (Path p : old) Files.deleteIfExists(p);
        return true;
    }

    private static long changed(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String hash(Map<ResourceLocation, byte[]> files) {
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            sha.update((FORMAT + " " + ModList.get().getModContainerById(RealHumanCraft.ID).orElseThrow().getModInfo().getVersion()).getBytes(StandardCharsets.UTF_8));
            files.forEach((id, text) -> {
                sha.update((id + " " + text.length + "\n").getBytes(StandardCharsets.UTF_8));
                sha.update(text);
            });
            return HexFormat.of().formatHex(sha.digest(), 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ByteBuffer bytes(int size) {
        return ByteBuffer.allocateDirect(size).order(ByteOrder.LITTLE_ENDIAN);
    }
}
