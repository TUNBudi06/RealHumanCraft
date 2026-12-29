package io.github.realhumancraft;

import java.io.IOException;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.TranslatableEnum;

/**
 * What this mod costs, in a log of its own, and a short story when one of its systems fails. The game only counts; a
 * thread of its own reads and writes. No names, chat, addresses, places or full paths go into either.
 */
final class PerfLog {
    enum Level implements TranslatableEnum {
        OFF, SHORT, DETAILED, VERY_DETAILED;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.perflog." + name().toLowerCase(Locale.ROOT));
        }
    }

    static final String NAME = "realhumancraft-perf";
    private static final long SECOND = 1_000_000_000L, LARGEST = 5 << 20;
    private static final int SESSIONS = 5, CRASHES = 10;
    /** Milliseconds of one server tick of this mod from which it counts as a spike. */
    private static final double SPIKE = 10;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final Queue<String> LINES = new ConcurrentLinkedQueue<>();
    private static volatile Path game;
    private static boolean started;

    // --- Counted by the game's threads ---------------------------------------

    private static volatile long tickSum, tickCount, tickWorst, spikes;
    private static volatile double gameTick, woundBytes;
    private static volatile int woundBodies;

    static void serverTick(long nanos, double game) {
        tickSum += nanos;
        tickCount++;
        if (nanos > tickWorst) tickWorst = nanos;
        if (nanos > SPIKE * 1e6) spikes++;
        gameTick = game;
        // Only the server's thread may look at the wounds.
        if (tickCount % 100 == 1) {
            woundBodies = Vitals.wounded().size();
            woundBytes = Vitals.memory();
        }
    }

    /** What a graphics card did, sampled once a second by whoever asked the card. */
    private static final class Card {
        String name, job;
        boolean integrated;
        double sum, worst, worked, megabytes, heat, others;
        int samples, batch, state;
    }

    private static final Map<Integer, Card> CARDS = new TreeMap<>();

    static void card(int number, String name, boolean integrated, int state, boolean cuda, double millis, int batch, double megabytes, int limit, float heat, float others, double worked) {
        synchronized (CARDS) {
            var card = CARDS.computeIfAbsent(number, n -> new Card());
            if (state == 3 && card.state != 3) warn("device error: " + (integrated ? "integrated" : "discrete") + " GPU " + name + " failed");
            if (!integrated && limit > 0 && megabytes > 0.9 * limit) warn("video memory almost full: " + (int) megabytes + " of " + limit + " MB");
            card.name = name;
            card.integrated = integrated;
            card.state = state;
            if (batch > 0) {
                card.job = "ragdolls (" + (cuda ? "CUDA" : "wgpu") + ")";
                card.sum += millis;
                card.worst = Math.max(card.worst, millis);
                card.samples++;
                card.batch = batch;
            }
            card.megabytes = megabytes;
            card.heat = heat;
            card.others = others;
            card.worked = worked;
        }
    }

    private static final Map<String, String[]> PLACES = new java.util.HashMap<>();

    /** Notes when a job moves, and why as far as it can be told from here. */
    static synchronized void moved(String job, String where, String mode, boolean cuda, boolean failed, boolean busy) {
        var last = PLACES.put(job, new String[] {where, mode, Boolean.toString(cuda)});
        if (last == null || last[0].equals(where) && last[2].equals(Boolean.toString(cuda))) return;
        String why = failed ? "a graphics card failed" : !last[1].equals(mode) ? "config" : !last[2].equals(Boolean.toString(cuda)) ? "benchmark (shader against CUDA)"
                : busy ? "the computer is busy" : "amount of work or heat";
        note(job + (last[0].equals(where) ? " on " + where + " now " + (cuda ? "through CUDA" : "through wgpu") : " moved from " + last[0] + " to " + where) + ": " + why);
    }

    private static volatile int bodyDrawn, handsDrawn;

    /** The most your own body, and Minecraft's hands, were drawn in one picture since the last report. */
    static void ownBody(int body, int hands) {
        bodyDrawn = Math.max(bodyDrawn, body);
        handsDrawn = Math.max(handsDrawn, hands);
    }

    static void note(String line) {
        LINES.add(LocalTime.now().format(CLOCK) + " " + line);
    }

    private static final Map<String, String> CONFIG = new java.util.HashMap<>();

    /** The settings of one config file, written again only when they differ; a preset saves several times over. */
    static synchronized void config(String file, String settings) {
        if (!settings.equals(CONFIG.put(file, settings))) note("config: " + settings);
    }

    static void warn(String line) {
        note("WARN " + line);
    }

    // --- The writer ------------------------------------------------------------

    static synchronized void start(Path gameDir) {
        game = gameDir.toAbsolutePath().normalize();
        if (started) return;
        started = true;
        var thread = new Thread(PerfLog::run, "rhc-perf");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static Level level() {
        return DeviceConfig.SPEC.isLoaded() ? DeviceConfig.PERF_LOG.get() : Level.OFF;
    }

    private static Path file(String name) {
        return game.resolve("logs").resolve(name);
    }

    private static void run() {
        Snapshot last = snapshot();
        while (true) {
            try {
                Thread.sleep(250);
                var level = level();
                long every = level == Level.VERY_DETAILED ? SECOND : 5 * SECOND;
                if (System.nanoTime() - last.time >= every) {
                    var now = snapshot();
                    if (level != Level.OFF) report(level, last, now);
                    last = now;
                }
                finishRecording();
                if (level != Level.OFF) flush();
                // Before the config is read, lines wait for it.
                else if (DeviceConfig.SPEC.isLoaded()) LINES.clear();
            } catch (InterruptedException e) {
                return;
            } catch (RuntimeException e) {
                RealHumanCraft.LOG.warn("The performance log stumbled", e);
            }
        }
    }

    private static long written;
    private static boolean open, broken;

    /** Each start of the game gets a file of its own; the older ones move along and the oldest goes. */
    private static synchronized void flush() {
        if (broken || LINES.isEmpty()) return;
        try {
            var now = file(NAME + ".log");
            if (!open) {
                Files.createDirectories(now.getParent());
                for (int i = SESSIONS - 1; i > 0; i--) {
                    var from = i == 1 ? now : file(NAME + "." + (i - 1) + ".log");
                    if (Files.exists(from)) Files.move(from, file(NAME + "." + i + ".log"), StandardCopyOption.REPLACE_EXISTING);
                }
                Files.writeString(now, head());
                open = true;
            }
            var text = new StringBuilder();
            for (String line; (line = LINES.poll()) != null; ) if (written < LARGEST) {
                line = clean(line) + "\n";
                text.append(line);
                written += line.length();
                if (written >= LARGEST) text.append("size limit reached, nothing more is written this time\n");
            }
            Files.writeString(now, text, StandardOpenOption.APPEND);
        } catch (IOException e) {
            broken = true;
            RealHumanCraft.LOG.warn("The performance log can't be written", e);
        }
    }

    private static String read(String path) {
        try {
            return Files.readString(Path.of(path)).trim();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Where Linux keeps the graphics cards. */
    private static List<Path> graphics() {
        try (var all = Files.list(Path.of("/sys/class/drm"))) {
            return all.filter(p -> p.getFileName().toString().matches("card\\d+")).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private static String driver(Path card) {
        try {
            return card.resolve("device/driver").toRealPath().getFileName().toString();
        } catch (IOException e) {
            return "unknown";
        }
    }

    private static String head() {
        var f = Device.facts();
        var cpu = read("/proc/cpuinfo");
        var model = cpu == null ? "unknown" : cpu.lines().filter(l -> l.startsWith("model name")).map(l -> l.substring(l.indexOf(':') + 2)).findFirst().orElse("unknown");
        var text = new StringBuilder("Real Human Craft performance log, " + LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS) + "\n");
        text.append("CPU: ").append(model).append(", ").append(f.cores()).append(" cores, ").append(f.threads()).append(" threads, ").append(f.workers()).append(" workers, ").append(Device.vectors())
                .append("\nkernel: ").append(read("/proc/sys/kernel/osrelease")).append(", engine: ").append(Engine.isRust() ? "Rust" : "Java fallback")
                .append(", graphics backends: wgpu on Vulkan, CUDA where an NVIDIA driver has it\n");
        for (var card : graphics()) text.append("GPU ").append(card.getFileName()).append(": vendor ").append(read(card + "/device/vendor")).append(", driver ").append(driver(card)).append('\n');
        var nvidia = read("/proc/driver/nvidia/version");
        if (nvidia != null) text.append(nvidia.lines().findFirst().orElse("")).append('\n');
        return clean(text.toString());
    }

    /** Megahertz from what Linux gives by itself; NVIDIA's driver gives none that way. */
    private static String clock(Path card) {
        var intel = read(card + "/gt_cur_freq_mhz");
        if (intel != null) return intel + " MHz";
        try (var chips = Files.list(card.resolve("device/hwmon"))) {
            var hertz = chips.map(c -> read(c + "/freq1_input")).filter(v -> v != null).findFirst();
            return hertz.map(v -> Long.parseLong(v) / 1_000_000 + " MHz").orElse("unknown");
        } catch (IOException | RuntimeException e) {
            return "unknown";
        }
    }

    // --- What happened between two looks -------------------------------------

    /**
     * @param total   nanoseconds and calls of every system so far
     * @param threads milliseconds of processor time of every thread of this mod, by thread
     */
    private record Snapshot(long time, long[] total, long[] calls, Map<String, Long> threads, Map<Integer, Double> cards, long ticks, long ticked) {}

    private static Snapshot snapshot() {
        var costs = Cost.values();
        long[] total = new long[costs.length], calls = new long[costs.length];
        for (int i = 0; i < costs.length; i++) {
            total[i] = costs[i].total;
            calls[i] = costs[i].calls;
        }
        Map<Integer, Double> cards = new TreeMap<>();
        synchronized (CARDS) {
            CARDS.forEach((n, c) -> cards.put(n, c.worked));
        }
        return new Snapshot(System.nanoTime(), total, calls, threads(), cards, tickCount, tickSum);
    }

    /** Rust's threads are none of Java's, so Linux is asked. */
    private static Map<String, Long> threads() {
        Map<String, Long> all = new TreeMap<>();
        try (var tasks = Files.list(Path.of("/proc/self/task"))) {
            tasks.forEach(task -> {
                var stat = read(task + "/stat");
                if (stat == null) return;
                int open = stat.indexOf('('), close = stat.lastIndexOf(')');
                var name = stat.substring(open + 1, close);
                if (!name.startsWith("rhc-")) return;
                var rest = stat.substring(close + 2).split(" ");
                // Hundredths of a second in user and system mode.
                all.merge(name, (Long.parseLong(rest[11]) + Long.parseLong(rest[12])) * 10, Long::sum);
            });
        } catch (IOException | RuntimeException e) {
            // Not Linux: unknown.
        }
        return all;
    }

    private static Map<String, Double> pools(Snapshot from, Snapshot to, boolean each) {
        Map<String, Double> pools = new TreeMap<>();
        to.threads.forEach((name, ms) -> pools.merge(each ? name : name.replaceAll("-\\d+$", ""), (double) Math.max(0, ms - from.threads.getOrDefault(name, 0L)), Double::sum));
        return pools;
    }

    private static double spent(Snapshot from, Snapshot to, Cost.Side side) {
        double ms = 0;
        for (var c : Cost.values()) if (c.side == side) ms += (to.total[c.ordinal()] - from.total[c.ordinal()]) / 1e6;
        return ms;
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static volatile List<String> lastReport = List.of();
    private static long spikesTold, costNanos;

    private static void report(Level level, Snapshot from, Snapshot to) {
        long began = System.nanoTime();
        double seconds = (to.time - from.time) / 1e9;
        long ticks = to.ticks - from.ticks;
        double worstTick = tickWorst / 1e6;
        tickWorst = 0;
        List<String> lines = new ArrayList<>();
        if (ticks > 0) lines.add("tick of the mod: mean " + num((to.ticked - from.ticked) / 1e6 / ticks) + " ms, worst " + num(worstTick) + " ms; whole server tick " + num(gameTick) + " ms");

        double server = spent(from, to, Cost.Side.SERVER), render = spent(from, to, Cost.Side.CLIENT);
        var cpu = new StringBuilder();
        double all = server + render;
        for (var pool : pools(from, to, level == Level.VERY_DETAILED).entrySet()) {
            all += pool.getValue();
            cpu.append(", ").append(pool.getKey()).append(' ').append(num(pool.getValue()));
        }
        lines.add("CPU of the mod in " + num(seconds) + " s: " + num(all) + " ms (server thread " + num(server) + ", render thread " + num(render) + cpu + ")");

        double video = 0;
        List<String> cards = new ArrayList<>();
        synchronized (CARDS) {
            var drm = graphics();
            for (var entry : CARDS.entrySet()) {
                var c = entry.getValue();
                video += c.megabytes;
                // The cards of the calculations and of Linux are matched by their kind: Intel and the rest.
                var sensors = drm.stream().filter(p -> "0x8086".equals(read(p + "/device/vendor")) == c.name.contains("Intel")).findFirst();
                cards.add((c.integrated ? "integrated" : "discrete") + " GPU " + c.name + ": "
                        + (c.state == 3 ? "failed" : c.samples == 0 ? "no job" : c.job + " mean " + num(c.sum / c.samples) + " ms, worst " + num(c.worst) + " ms, batch " + c.batch)
                        + "; busy by others " + (Double.isNaN(c.others) ? "unknown" : Math.round(c.others * 100) + "%") + ", " + (Double.isNaN(c.heat) ? "temperature unknown" : Math.round(c.heat) + " C")
                        + ", clock " + sensors.map(PerfLog::clock).orElse("unknown") + ", " + num(c.megabytes) + " MB");
                c.sum = c.worst = 0;
                c.samples = 0;
            }
        }
        long buffers = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream().filter(b -> b.getName().equals("direct")).mapToLong(BufferPoolMXBean::getMemoryUsed).sum();
        lines.add("memory: Rust " + (Engine.isRust() ? num(NativeEngine.memory(0) / 1048576.0) + " MB" : "unknown") + ", direct buffers of the whole game " + num(buffers / 1048576.0)
                + " MB, wounds of " + woundBodies + " bodies " + num(woundBytes / 1024) + " KB, video memory " + num(video) + " MB");

        var jobs = new StringBuilder();
        for (var c : Cost.values()) {
            long calls = to.calls[c.ordinal()] - from.calls[c.ordinal()];
            double worst = c.worst / 1e6;
            c.worst = 0;
            if (calls == 0) continue;
            var job = c.name().toLowerCase(Locale.ROOT) + " " + num((to.total[c.ordinal()] - from.total[c.ordinal()]) / 1e6 / calls) + "/" + num(worst) + " ms x" + calls + (c.batch > 0 ? " batch " + c.batch : "");
            if (level == Level.SHORT) jobs.append(jobs.isEmpty() ? "" : "; ").append(job);
            else lines.add("CPU job (" + c.side.name().toLowerCase(Locale.ROOT) + " thread): " + job);
        }
        if (!jobs.isEmpty()) lines.add("CPU jobs, mean/worst: " + jobs);
        lines.addAll(cards);
        if (bodyDrawn > 0 || handsDrawn > 0) lines.add("own body drawn at most " + bodyDrawn + " time(s) per picture, Minecraft's hands " + handsDrawn);
        bodyDrawn = handsDrawn = 0;
        if (level != Level.SHORT) for (var t : Net.Traffic.values()) lines.add("network " + t.name().toLowerCase(Locale.ROOT) + ": " + num(t.out / 1024) + " KB/s out");

        long now = spikes;
        if (now > spikesTold) lines.add("WARN " + (now - spikesTold) + " server ticks of the mod above " + num(SPIKE) + " ms, worst " + num(worstTick) + " ms");
        spikesTold = now;
        if (DeviceConfig.SPEC.isLoaded() && gameTick > DeviceConfig.TICK_LIMIT.get()) lines.add("WARN the server tick takes " + num(gameTick) + " ms");

        lastReport = List.copyOf(lines);
        if (level != Level.SHORT) lines.add("this report took " + num(costNanos / 1e6) + " ms last time, on the log's own thread");
        lines.forEach(PerfLog::note);
        costNanos = System.nanoTime() - began;
    }

    // --- For the commands -------------------------------------------------------

    /** The last report, about five seconds old at most. */
    static List<String> latest() {
        return lastReport;
    }

    /** The file it was copied to, relative to the game, or null when there is no log. */
    static synchronized String export() {
        flush();
        var now = file(NAME + ".log");
        if (!Files.exists(now)) return null;
        var copy = NAME + "-export-" + LocalDateTime.now().format(STAMP) + ".log";
        try {
            Files.copy(now, file(copy));
            prune(NAME + "-export-", CRASHES);
        } catch (IOException e) {
            RealHumanCraft.LOG.warn("The performance log can't be exported", e);
            return null;
        }
        return "logs/" + copy;
    }

    private static Snapshot recording;
    private static Consumer<List<Component>> wanted;

    private static long length;

    /** Watches for some seconds and then says what took the most. False while already watching. */
    static synchronized boolean record(int seconds, Consumer<List<Component>> done) {
        if (recording != null) return false;
        length = seconds * SECOND;
        recording = snapshot();
        wanted = done;
        return true;
    }

    private static synchronized void finishRecording() {
        if (recording == null || System.nanoTime() - recording.time < length) return;
        var from = recording;
        recording = null;
        wanted.accept(summary(from, snapshot()));
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("realhumancraft." + key, args);
    }

    private static List<Component> summary(Snapshot from, Snapshot to) {
        double seconds = Math.max(1e-3, (to.time - from.time) / 1e9);
        List<Component> lines = new ArrayList<>();
        lines.add(text("record.title", num(seconds)));
        java.util.function.ToDoubleFunction<Cost> ms = c -> (to.total[c.ordinal()] - from.total[c.ordinal()]) / 1e6;
        java.util.Arrays.stream(Cost.values()).filter(c -> ms.applyAsDouble(c) > 0).sorted(Comparator.comparingDouble(ms).reversed()).limit(6)
                .forEach(c -> lines.add(text("record.cpu", c.title(), num(ms.applyAsDouble(c)), num(ms.applyAsDouble(c) / seconds / 10))));
        pools(from, to, false).forEach((pool, used) -> lines.add(text("record.pool", pool, num(used))));
        synchronized (CARDS) {
            CARDS.forEach((n, c) -> lines.add(text("record.gpu", c.name, num(Math.max(0, c.worked - from.cards.getOrDefault(n, 0.0)) * 1000), num(c.megabytes))));
        }
        lines.add(text("record.memory", num(Engine.isRust() ? NativeEngine.memory(0) / 1048576.0 : 0), num(woundBytes / 1024), woundBodies));
        return lines;
    }

    // --- When something fails ----------------------------------------------------

    private static final String[] STEPS = new String[Engine.Part.values().length];
    private static final net.minecraft.world.entity.EntityType<?>[] KINDS = new net.minecraft.world.entity.EntityType<?>[STEPS.length];

    /** What a system is busy with, told to nobody unless it fails. Costs two assignments. */
    static void doing(Engine.Part part, String step, Entity who) {
        STEPS[part.ordinal()] = step;
        KINDS[part.ordinal()] = who == null ? null : who.getType();
    }

    private static final Pattern ENTITY = Pattern.compile("[A-Za-z]+\\['.*?\\]");

    /** Takes out what says who plays and where: paths of the home folder and the descriptions entities give of themselves. */
    static String clean(String text) {
        text = ENTITY.matcher(text).replaceAll("an entity");
        if (game != null) text = text.replace(game.toString(), ".");
        var home = System.getProperty("user.home");
        return home == null || home.length() < 2 ? text : text.replace(home, "~");
    }

    /**
     * One short line in the log of the game, and everything in a file of its own.
     *
     * @param part or null for what is no part of Rust
     * @param detail what Rust said, or null
     */
    static void failed(String system, Engine.Part part, String detail, Throwable error) {
        var step = part == null || STEPS[part.ordinal()] == null ? "unknown" : STEPS[part.ordinal()];
        var kind = part == null || KINDS[part.ordinal()] == null ? "unknown" : BuiltInRegistries.ENTITY_TYPE.getKey(KINDS[part.ordinal()]).toString();
        var summary = clean("System " + system + " failed. Kind of entity: " + kind + ". Last step: " + step + (error == null ? "" : ". " + error));
        warn(summary);
        var full = new StringBuilder(summary).append("\n\n");
        if (detail != null) full.append(detail).append('\n');
        if (error != null) for (Throwable e = error; e != null; e = e.getCause()) {
            full.append(e).append('\n');
            for (var at : e.getStackTrace()) full.append("    at ").append(at).append('\n');
        }
        lastReport.forEach(line -> full.append(line).append('\n'));
        String where = "not written";
        if (game != null) try {
            var name = "realhumancraft-crash-" + LocalDateTime.now().format(STAMP) + ".txt";
            Files.createDirectories(file(name).getParent());
            Files.writeString(file(name), clean(full.toString()), StandardCharsets.UTF_8);
            prune("realhumancraft-crash-", CRASHES);
            where = "logs/" + name;
        } catch (IOException e) {
            RealHumanCraft.LOG.warn("The report of the failure can't be written", e);
        }
        RealHumanCraft.LOG.error("{}. Full report: {}", summary, where);
    }

    private static void prune(String start, int kept) throws IOException {
        try (var all = Files.list(game.resolve("logs"))) {
            for (var old : all.filter(f -> f.getFileName().toString().startsWith(start)).sorted(Comparator.reverseOrder()).skip(kept).toList()) Files.delete(old);
        }
    }

    private PerfLog() {}
}
