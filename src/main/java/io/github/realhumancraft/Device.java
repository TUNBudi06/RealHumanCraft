package io.github.realhumancraft;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;

/** What this computer can do: looked up at every start, measured once, and kept in a small file. */
final class Device {
    /**
     * @param workers threads this mod keeps for itself
     * @param memory megabytes in all and still free; not a number where the system doesn't tell
     * @param heat degrees Celsius of the processor, or not a number
     * @param asked how often Rust asked for memory since the start
     */
    record Facts(int cores, int threads, int workers, float memory, float free, float heat, float asked) {}

    /** Systems in the order of bench::all in native/ffi, and what the profile calls them. */
    private static final List<String> MEASURED = List.of("ragdoll", "ragdolls", "vitals", "motion", "blood", "skin");
    /** A computer below any of these is a weak one: cores, megabytes, and microseconds for one ragdoll. */
    private static final int FEW_CORES = 4, LITTLE_MEMORY = 6000, SLOW_RAGDOLL = 170;
    /** A strong one needs at least this many cores and this speed, next to a strong graphics card. */
    private static final int MANY_CORES = 6, QUICK_RAGDOLL = 90;
    private static final int ROOM = 32;

    /** The profile, or null while there is none. */
    static volatile JsonObject profile;
    private static boolean opened;
    private static Facts last;

    static Facts facts() {
        ByteBuffer out = Engine.buffer(ROOM);
        if (Engine.Part.BUDGET.ready()) {
            int got = NativeEngine.device(out, ROOM);
            if (got == 7) return last = new Facts((int) out.getFloat(0), (int) out.getFloat(4), (int) out.getFloat(8), out.getFloat(12), out.getFloat(16), out.getFloat(20), out.getFloat(24));
            Engine.Part.BUDGET.failed(got);
        }
        // What it said last; before that, only what can't be missing.
        return last != null ? last : new Facts(Runtime.getRuntime().availableProcessors(), Runtime.getRuntime().availableProcessors(), 0, Float.NaN, Float.NaN, Float.NaN, 0);
    }

    static String vectors() {
        return NativeEngine.vectors();
    }

    /** Looks at what changes all the time, at most once a second. */
    private static void look(Facts now) {
        double seconds = (System.nanoTime() - looked) / 1e9;
        if (seconds < 1) return;
        looked = System.nanoTime();
        long worked = worked();
        inUse = (worked - before) / seconds / 1e9;
        before = worked;
        requests = Math.max(0, (now.asked - asked) / seconds);
        asked = now.asked;
    }

    private static long looked = System.nanoTime(), before = worked();
    /** Processor threads the whole game keeps busy, and how often Rust asks for memory each second. */
    private static double inUse, requests;
    private static float asked;

    /** Nanoseconds all threads of the game have worked since it started; -1 where Java can't tell. */
    private static long worked() {
        return ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean os ? os.getProcessCpuTime() : -1;
    }

    static void log() {
        var f = facts();
        RealHumanCraft.LOG.info("This computer: {} cores, {} threads, {} workers for this mod, {}, {} MB memory with {} MB free", f.cores, f.threads, f.workers, vectors(), (int) f.memory, (int) f.free);
    }

    private static Path file() {
        return FMLPaths.GAMEDIR.get().resolve("realhumancraft/device.json");
    }

    /** What would make an old profile wrong. */
    private static String key() {
        var f = facts();
        return f.cores + "/" + f.threads + " " + vectors() + " " + f.workers + " " + (int) (f.memory / 1000) + (Hardware.INTEGRATED ? "" : " " + Hardware.MEMORY);
    }

    /** The first time on this computer, or after it changed: measures beside the game, then chooses the preset. */
    static void ready() {
        if (opened) return;
        opened = true;
        try {
            if (Files.exists(file())) profile = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
        } catch (Exception e) {
            RealHumanCraft.LOG.warn("The profile of this computer can't be read and is made again", e);
        }
        if (profile == null || !profile.has("computer") || !profile.get("computer").getAsString().equals(key())) measure(() -> {});
    }

    /** Takes about a second, on a thread of its own. {@code done} runs on the game's thread. */
    static void measure(Runnable done) {
        var run = new Thread(() -> {
            var out = Engine.buffer(ROOM);
            int written = NativeEngine.deviceBench(out, ROOM);
            net.minecraft.client.Minecraft.getInstance().execute(() -> {
                if (written == MEASURED.size() * 2) keep(out);
                else RealHumanCraft.LOG.warn("This computer could not be measured ({})", written);
                done.run();
            });
        }, "rhc-device");
        run.setDaemon(true);
        run.start();
    }

    private static void keep(ByteBuffer out) {
        var fresh = new JsonObject();
        fresh.addProperty("computer", key());
        for (int i = 0; i < MEASURED.size(); i++) {
            fresh.addProperty(MEASURED.get(i), Math.round(out.getFloat(i * 8) * 10) / 10f);
            fresh.addProperty(MEASURED.get(i) + "_narrow", Math.round(out.getFloat(i * 8 + 4) * 10) / 10f);
        }
        var fits = suits(facts(), out.getFloat(0), !Hardware.INTEGRATED && Hardware.MEMORY >= ClientConfig.STRONG_MEMORY.get());
        fresh.addProperty("preset", fits.name());
        // Only a choice that was ours, or nobody's yet, may be changed.
        var ours = profile != null && profile.has("preset") ? profile.get("preset").getAsString() : ClientConfig.Preset.LAPTOP_MEDIUM.name();
        ClientConfig.followPreset();
        if (ClientConfig.PRESET.get() != fits && ClientConfig.PRESET.get().name().equals(ours)) {
            ClientConfig.PRESET.set(fits);
            ClientConfig.followPreset();
        }
        profile = fresh;
        RealHumanCraft.LOG.info("Profile of this computer: {}", fresh);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(fresh));
        } catch (java.io.IOException e) {
            RealHumanCraft.LOG.warn("The profile of this computer can't be saved", e);
        }
    }

    static ClientConfig.Preset suits(Facts f, float ragdoll, boolean strongCard) {
        if (f.cores < FEW_CORES || f.memory < LITTLE_MEMORY || ragdoll > SLOW_RAGDOLL) return ClientConfig.Preset.LAPTOP_LOW;
        return strongCard && f.cores >= MANY_CORES && ragdoll < QUICK_RAGDOLL ? ClientConfig.Preset.STRONG_PC : ClientConfig.Preset.LAPTOP_MEDIUM;
    }

    /** For the panel and the command. */
    static List<Component> lines() {
        var f = facts();
        List<Component> lines = new ArrayList<>();
        look(f);
        lines.add(Component.translatable("realhumancraft.device.processor", f.cores, f.threads, f.workers, vectors(), before < 0 ? "?" : String.format(Locale.ROOT, "%.1f", inUse), Float.isNaN(f.heat) ? "?" : Math.round(f.heat)));
        var java = Runtime.getRuntime();
        lines.add(Component.translatable("realhumancraft.device.memory", (java.totalMemory() - java.freeMemory()) >> 20, java.maxMemory() >> 20,
                NativeEngine.memory(0) >> 10, Math.round(requests), Float.isNaN(f.free) ? "?" : Math.round(f.free)));
        return lines;
    }

    /** What was measured, one line per system. */
    static List<Component> measured() {
        List<Component> lines = new ArrayList<>();
        var p = profile;
        if (p == null) return List.of(Component.translatable("realhumancraft.device.unknown"));
        for (String name : MEASURED) {
            float wide = p.get(name).getAsFloat(), narrow = p.get(name + "_narrow").getAsFloat();
            lines.add(Component.translatable("realhumancraft.device.measured", Component.translatable("realhumancraft.device." + name), wide, narrow));
        }
        lines.add(Component.translatable("realhumancraft.device.preset", ClientConfig.Preset.valueOf(p.get("preset").getAsString()).getTranslatedName()));
        return lines;
    }

    private Device() {}
}
