package io.github.realhumancraft;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Drives a real world for --screenshot and --self-test, then closes the game. Inactive in normal play. */
final class DevChecks {
    private static final String WORLD = "rhc-check";
    private static final Path SHOT = path("rhc.screenshot"), TEST = path("rhc.selftest");
    private static final JsonArray STEPS = new JsonArray();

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
        if (mc.screen != null) return;
        age++;
        if (age == 1) {
            RealHumanCraftClient.panelOpen = true;
            mc.player.connection.sendCommand("time set 2000");
            mc.player.connection.sendCommand("summon cow ~3 ~ ~6 {NoAI:1b}");
            mc.player.connection.sendCommand("summon zombie ~-3 ~ ~6 {NoAI:1b,ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}");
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
        mc.player.setXRot(8);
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
                step("command", Engine.isRust() && BodyBatch.SERVER.count() >= 3,
                        "server batch holds %d bodies, %.1f us per tick".formatted(BodyBatch.SERVER.count(), BodyBatch.SERVER.micros()));
                var result = new JsonObject();
                result.addProperty("version", 1);
                result.add("steps", STEPS);
                Files.createDirectories(TEST.getParent());
                Files.writeString(TEST, new GsonBuilder().setPrettyPrinting().create().toJson(result));
                finished = true;
                mc.stop();
            }
            default -> {
                if (age > 80 && age < 110) top = Math.max(top, player.getY() - from.y);
            }
        }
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
