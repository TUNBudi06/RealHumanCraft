package io.github.realhumancraft;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

/** Drives a real world for --screenshot and --self-test, then closes the game. Inactive in normal play. */
final class DevChecks {
    private static final String WORLD = "rhc-check";
    private static final Path SHOT = path("rhc.screenshot"), TEST = path("rhc.selftest");
    private static final JsonArray STEPS = new JsonArray();
    private static final String[] SCENE = System.getProperty("rhc.scene", "zombie,cow,villager,spider,skeleton,slime,chicken,iron_golem,creeper,horse").split(",");
    private static final int SCENE_PITCH = Integer.getInteger("rhc.scenePitch", 24), SCENE_KILL = Integer.getInteger("rhc.sceneKill", 85);

    /** Every kind of living creature, for the ragdoll check. */
    private static List<String> kinds;
    private static final List<String> TROUBLE = new ArrayList<>();
    private static final int EVERY = 3;

    private static boolean creating, finished;
    private static int age;
    private static Vec3 from;
    private static double top, peakSpeed, restSpeed;

    static void start() {
        if (SHOT == null && TEST == null) return;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(240_000);
            } catch (InterruptedException e) {
                return;
            }
            RealHumanCraft.LOG.error("Check did not finish in 4 minutes");
            Runtime.getRuntime().halt(1);
        }, "rhc-check-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private static void tick(Minecraft mc) {
        if (finished) return;
        if (mc.level == null || mc.player == null) {
            if (!creating && mc.getOverlay() == null && mc.screen != null) createWorld(mc);
            return;
        }
        // The death screen may be up during the last check.
        if (mc.screen != null && !(mc.screen instanceof DeathScreen)) return;
        age++;
        if (age == 1) {
            RealHumanCraftClient.panelOpen = true;
            mc.player.connection.sendCommand("time set 2000");
            mc.player.connection.sendCommand("gamerule doMobSpawning false");
            mc.player.connection.sendCommand("gamerule doMobLoot false");
            if (SHOT != null) mc.player.connection.sendCommand("gamerule sendCommandFeedback false");
            mc.player.connection.sendCommand("kill @e[type=!player]");
        }
        try {
            if (SHOT != null) shoot(mc);
            else test(mc);
        } catch (Exception e) {
            RealHumanCraft.LOG.error("Check failed", e);
            finished = true;
            mc.stop();
        }
    }

    private static void createWorld(Minecraft mc) {
        creating = true;
        mc.options.pauseOnLostFocus = false;
        mc.options.enableVsync().set(false);
        try {
            if (mc.getLevelSource().levelExists(WORLD)) {
                try (var old = mc.getLevelSource().createAccess(WORLD)) {
                    old.deleteLevel();
                }
            }
        } catch (Exception e) {
            RealHumanCraft.LOG.warn("Could not reset the check world", e);
        }
        mc.createWorldOpenFlows().createFreshLevel(WORLD,
                new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                new WorldOptions(1, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static void shoot(Minecraft mc) throws Exception {
        mc.player.setYRot(0);
        mc.player.setXRot(SCENE_PITCH);
        // Kills two rows of creatures shortly before the picture, so some are still falling.
        if (age == 2) for (int i = 0; i < SCENE.length; i++) {
            String gear = SCENE[i].equals("zombie") ? ",ArmorItems:[{},{},{id:\"minecraft:iron_chestplate\",count:1},{id:\"minecraft:iron_helmet\",count:1}]" : "";
            mc.player.connection.sendCommand("summon %s ~%s ~%s ~%s {NoAI:1b,Tags:[\"scene\"],Size:2,Rotation:[%sf,0f]%s}"
                    .formatted(SCENE[i], (i % 5 - 2) * 2.4, i / 5 * 0.8, 4.5 + i / 5 * 3, 150 + i * 20, gear));
        }
        if (age == SCENE_KILL) mc.player.connection.sendCommand("execute as @e[tag=scene] run damage @s 1000 minecraft:player_attack by @p");
        mc.gui.getChat().clearMessages(true);
        mc.getToasts().clear();
        if (age < 120) return;
        Files.createDirectories(SHOT.getParent());
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(SHOT);
        }
        finished = true;
        mc.stop();
    }

    /** Ticks 20-60 walk, 80-110 jump, then the panel, both engines and the command. */
    private static void test(Minecraft mc) throws Exception {
        var player = mc.player;
        var body = BodyBatch.CLIENT.read(player);
        if (body != null) peakSpeed = Math.max(peakSpeed, body.speed());
        switch (age) {
            case 20 -> {
                from = player.position();
                restSpeed = body == null ? -1 : body.speed();
                peakSpeed = 0;
                player.setYRot(180);
                mc.options.keyUp.setDown(true);
            }
            case 60 -> {
                mc.options.keyUp.setDown(false);
                double metres = player.position().distanceTo(from);
                step("move", metres > 5 && Math.abs(peakSpeed - 4.317) < 0.1 && restSpeed == 0,
                        "walked %.1f m, engine measured %.2f m/s walking and %.2f m/s standing".formatted(metres, peakSpeed, restSpeed));
            }
            case 80 -> {
                from = player.position();
                top = 0;
                mc.options.keyJump.setDown(true);
            }
            case 82 -> mc.options.keyJump.setDown(false);
            case 110 -> step("act", top > 1.1 && player.onGround(), "jumped %.2f blocks and landed".formatted(top));
            case 111 -> {
                step("hud", RealHumanCraftClient.linesDrawn >= 4 && !mc.options.hideGui,
                        RealHumanCraftClient.linesDrawn + " panel lines drawn: engine, body count, cost, own body");
                step("engine", Engine.isRust() && enginesAgree(), "Rust loaded and equal to the fallback");
                player.connection.sendCommand("bodysim engine java");
            }
            case 130 -> {
                step("fallback", !Engine.isRust() && body != null && Math.abs(body.mass() - 70) < 0.1,
                        "after /bodysim engine java the player still weighs " + (body == null ? "nothing" : body.mass() + " kg"));
                player.connection.sendCommand("bodysim engine rust");
                player.connection.sendCommand("bodysim bench");
                player.connection.sendCommand("bodysim status");
            }
            case 170 -> {
                kinds = BuiltInRegistries.ENTITY_TYPE.stream()
                        .filter(t -> t != EntityType.PLAYER && t != EntityType.ARMOR_STAND && t.create(mc.level) instanceof LivingEntity)
                        .map(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString()).toList();
                end = 171 + kinds.size() * EVERY + 60;

                step("command", Engine.isRust() && BodyBatch.SERVER.count() >= 1,
                        "server batch holds %d bodies, %.1f us per tick".formatted(BodyBatch.SERVER.count(), BodyBatch.SERVER.micros()));
            }
            default -> {
                if (age > 80 && age < 110) top = Math.max(top, player.getY() - from.y);
                if (kinds != null) ragdolls(mc);
            }
        }
    }

    private static int end;
    private static double worstMicros, serverTick, offView = 999;
    private static final Set<Integer> USED = new HashSet<>();
    private static final Set<String> SEEN = new HashSet<>();

    /** Kills one of every creature, watches them all settle, then the player dies too. */
    private static void ragdolls(Minecraft mc) throws Exception {
        var player = mc.player;
        int n = age - 171;
        if (n % EVERY == 0 && n / EVERY < kinds.size()) player.connection.sendCommand("bodysim ragdoll " + kinds.get(n / EVERY));
        for (var r : Ragdolls.ALL) {
            String kind = BuiltInRegistries.ENTITY_TYPE.getKey(r.entity.getType()).toString();
            if (SEEN.add(kind)) RealHumanCraft.LOG.info("Ragdoll {}: {} bodies", kind, r.bodies());
            // The floor is at the feet; no body centre may end up under it.
            if (r.age > 40 && r.lowest() < -0.1 - (r.origin.y - Math.floor(r.origin.y))) TROUBLE.add(kind + " sank to " + r.lowest());
        }
        worstMicros = Math.max(worstMicros, Ragdolls.micros);
        // A third of the creatures on the CPU, then on each kind of graphics card.
        var modes = List.of(ClientConfig.Compute.CPU, ClientConfig.Compute.DISCRETE_GPU, ClientConfig.Compute.INTEGRATED_GPU);
        if (age < end) ClientConfig.COMPUTE.set(modes.get(Math.min(2, n * 3 / (kinds.size() * EVERY))));
        USED.add(Ragdolls.card);
        if (age == end) {
            var missing = new ArrayList<>(kinds);
            missing.removeAll(SEEN);
            long asleep = Ragdolls.ALL.stream().filter(r -> r.asleep).count();
            var trouble = TROUBLE.stream().distinct().limit(5).toList();
            serverTick = mc.getSingleplayerServer().getAverageTickTimeNanos() / 1e6;
            step("ragdolls", missing.isEmpty() && trouble.isEmpty() && asleep > Ragdolls.ALL.size() * 0.7,
                    "%d of %d creatures fell as ragdolls, %d of the last %d lie still, at most %.2f ms per tick, server tick %.1f ms; missing %s, trouble %s"
                            .formatted(SEEN.size(), kinds.size(), asleep, Ragdolls.ALL.size(), worstMicros / 1000, serverTick, missing, trouble));
            step("graphics cards", USED.contains(-1) && USED.size() == 1 + Ragdolls.cards.length,
                    "ran on the CPU and on %d of %d cards: %s".formatted(USED.size() - 1, Ragdolls.cards.length, String.join(", ", Ragdolls.cards)));
            ClientConfig.COMPUTE.set(ClientConfig.Compute.AUTO);
            player.connection.sendCommand("bodysim gpu");
            from = mc.gameRenderer.getMainCamera().getPosition();
            player.connection.sendCommand("damage @s 1000 minecraft:generic");
        }
        var own = Ragdolls.of(player);
        if (own != null && own.age <= 1) {
            // Right after death the head must still look where the player looked, the right way up.
            var angles = new Vector3f();
            own.headView(0, angles);
            offView = Math.abs(Mth.wrapDegrees(angles.x - player.getYRot())) + Math.abs(angles.y - player.getXRot()) + Math.abs(Mth.wrapDegrees(angles.z));
        }
        if (age == end + 30) {
            double fell = from.y - mc.gameRenderer.getMainCamera().getPosition().y;
            step("own death", own != null && fell > 0.8 && offView < 15,
                    "the view fell %.2f blocks with the head and started %.1f degrees off".formatted(fell, offView));
            player.connection.sendCommand("bodysim gpu bench");
        }
        // Leaves the benchmark time to print its table to the log.
        if (age == end + 130) {
            finish(mc);
        }
    }

    private static void finish(Minecraft mc) throws Exception {
        var result = new JsonObject();
        result.addProperty("version", 1);
        result.add("steps", STEPS);
        Files.createDirectories(TEST.getParent());
        Files.writeString(TEST, new GsonBuilder().setPrettyPrinting().create().toJson(result));
        finished = true;
        mc.stop();
    }

    /** Runs the same bodies through both engines. */
    static boolean enginesAgree() {
        int n = 1000;
        ByteBuffer in = Engine.buffer(n * Engine.INPUT);
        ByteBuffer rust = Engine.buffer(n * Engine.OUTPUT), java = Engine.buffer(n * Engine.OUTPUT);
        for (int i = 0; i < n * Engine.INPUT; i++) in.putFloat(i * 4, (i * 37 % 101) / 25f);
        if (NativeEngine.step(in, rust, n) != n) return false;
        JavaEngine.step(in, java, n);
        for (int i = 0; i < n * Engine.OUTPUT; i++) {
            float a = rust.getFloat(i * 4), b = java.getFloat(i * 4);
            if (Math.abs(a - b) > Math.abs(b) * 1e-5f) return false;
        }
        // A buffer that is too small must be refused, not written past.
        return NativeEngine.step(in, Engine.buffer(1), n) < 0;
    }

    private static void step(String name, boolean passed, String detail) {
        var step = new JsonObject();
        step.addProperty("step", name);
        step.addProperty("passed", passed);
        step.addProperty("detail", detail);
        STEPS.add(step);
    }

    private static Path path(String property) {
        String value = System.getProperty(property);
        return value == null ? null : Path.of(value).toAbsolutePath();
    }

    private DevChecks() {}
}
