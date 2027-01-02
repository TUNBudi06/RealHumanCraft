package io.github.realhumancraft;

import net.minecraft.core.Direction;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import java.io.IOException;
import net.minecraft.Util;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** Drives a real world for --screenshot and --self-test, then closes the game; or the demo. Inactive in normal play. */
final class DevChecks {
    private static final String WORLD = "rhc-check";
    private static final Path SHOT = path("rhc.screenshot"), TEST = path("rhc.selftest"), POSES = path("rhc.poses");
    private static final JsonArray STEPS = new JsonArray();
    private static final String[] SCENE = System.getProperty("rhc.scene", "zombie,cow,villager,spider,skeleton,slime,chicken,iron_golem,creeper,horse").split(",");
    private static final int SCENE_PITCH = Integer.getInteger("rhc.scenePitch", 24), SCENE_KILL = Integer.getInteger("rhc.sceneKill", 85);

    /** Photographs every scene again and again, so many ticks apart. */
    private static final int FILM = Integer.getInteger("rhc.film", 0);

    /** Every kind of living creature, for the ragdoll check. */
    private static List<String> kinds;
    private static final List<String> TROUBLE = new ArrayList<>();
    private static final int EVERY = 3;

    private static boolean creating, finished;
    private static int age;
    private static Vec3 from;
    private static double top, peakSpeed, restSpeed;

    static void start() {
        if (TEST != null) {
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> frameStart = System.nanoTime());
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> {
                frameSum += System.nanoTime() - frameStart;
                frames++;
            });
        }
        if (DEMO) demo();
        if (System.getProperty("rhc.world") != null) NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> playWorld(Minecraft.getInstance()));
        if (SHOT == null && TEST == null && POSES == null) return;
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
        // The death screen may be up during the last check, and another one while in bed.
        if (mc.screen != null && !(mc.screen instanceof DeathScreen) && !(mc.screen instanceof InBedChatScreen) && !(mc.screen instanceof InventoryScreen) && !(mc.screen instanceof DeathView.Notes) && !(mc.screen instanceof BodyScreen) && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen)) return;
        // The server may be behind: what it was to put in the hand has to be there before the hints are asked about it.
        // A bandage also needs the cut that it is for.
        if (awaited != null && mc.player != null && (!mc.player.getMainHandItem().is(awaited) || awaited == Things.BANDAGE && Vitals.get(mc.player, "left_forearm.cut") == 0) && late++ < 60) return;
        awaited = null;
        age++;
        if (age == 1) {
            RealHumanCraftClient.panelOpen = true;
            mc.player.connection.sendCommand("time set 2000");
            mc.player.connection.sendCommand("gamerule doMobSpawning false");
            mc.player.connection.sendCommand("gamerule doMobLoot false");
            if (TEST == null) mc.player.connection.sendCommand("gamerule sendCommandFeedback false");
            mc.player.connection.sendCommand("kill @e[type=!player]");
        }
        try {
            if (POSES != null) poses(mc);
            else if (SHOT != null) shoot(mc);
            else test(mc);
        } catch (Exception e) {
            RealHumanCraft.LOG.error("Check failed", e);
            finished = true;
            mc.stop();
        }
    }

    // --- Demo: ./gradlew runClientPlain -Prhc.demo=1 -------------------------

    private static final boolean DEMO = System.getProperty("rhc.demo") != null;
    /** The scene being set up, how far it is, and which one /demo next takes. */
    private static Scene demo;
    private static int demoAt, demoNext;
    /** Played one after another from the start, until /demo picks something else; the words stand on the screen. */
    private static final String[][] TOUR = {{"fight_bed_bite", "Husk menggigit villager yang tidur, lalu ia bangun dan lari"}, {"fight_turn", "Villager mati kehabisan darah, lalu bangkit jadi zombie"},
            {"fight_folk_live", "Villager manusia: bekerja sendiri, lalu lari dari zombie"}, {"fight_ai_barter", "Piglin mengamati emas, lalu melempar barang"},
            {"fight_ai_bear", "Induk beruang melindungi anaknya dan menyerang kamu"}, {"fight_ai_snowman", "Golem salju melempari husk"}, {"fight_ai_cat", "Kucing liar mendekati ikan di tanganmu"},
            {"fight_ai_fox", "Rubah berburu ayam"}, {"fight_ai_horse", "Kuda mendatangi wortel emas"}, {"fight_ai_bee", "Lebah ke bunga, lalu ke sarang"}, {"fight_ai_guardian", "Guardian membakar cumi di akuarium"},
            {"fight_ai_archer", "Skeleton menjaga jarak dan memanah"}, {"fight_ai_warden", "Warden memburu kamu"}};
    private static final Map<String, Double> demoMoved = new java.util.TreeMap<>();
    /** Where the tour is, -1 when it is off, and the ticks until its next scene. */
    private static int tour, tourWait = 60;

    /** The throwaway check world with the player in charge: /demo sets up a scene of {@link GoreScenes} around them. */
    private static void demo() {
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent e) -> e.getDispatcher().register(Commands.literal("demo")
                .then(Commands.literal("next").executes(c -> picked(GoreScenes.ALL.get(demoNext))))
                .then(Commands.literal("tour").executes(c -> {
                    demo = null;
                    tour = 0;
                    tourWait = 20;
                    return 1;
                }))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(GoreScenes.ALL.stream().map(Scene::name), b))
                        .executes(c -> {
                            String name = StringArgumentType.getString(c, "name");
                            var found = GoreScenes.ALL.stream().filter(s -> s.name.equals(name)).findFirst();
                            if (found.isPresent()) return picked(found.get());
                            c.getSource().sendFailure(Component.literal("No scene " + name));
                            return 0;
                        }))));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> demoTick(Minecraft.getInstance()));
    }

    // --- An ordinary world to play the whole mod in, kept between starts: ./gradlew runClientPlain -Prhc.world=1 ---

    private static final String PLAY = "Coba RealHumanCraft";
    private static boolean fresh;

    private static void playWorld(Minecraft mc) {
        if (!creating && mc.level == null && mc.getOverlay() == null && mc.screen instanceof TitleScreen) {
            creating = true;
            if (mc.getLevelSource().levelExists(PLAY)) {
                mc.createWorldOpenFlows().openWorld(PLAY, () -> mc.setScreen(new TitleScreen()));
                return;
            }
            fresh = true;
            mc.createWorldOpenFlows().createFreshLevel(PLAY,
                    new LevelSettings(PLAY, GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions, new TitleScreen());
        } else if (fresh && mc.player != null && mc.getSingleplayerServer() != null) {
            fresh = false;
            var server = mc.getSingleplayerServer();
            var id = mc.player.getUUID();
            // A village has most of what there is to try: people, animals, beds.
            server.execute(() -> {
                var level = server.overworld();
                var player = server.getPlayerList().getPlayer(id);
                var village = level.findNearestMapStructure(net.minecraft.tags.StructureTags.VILLAGE, level.getSharedSpawnPos(), 100, false);
                if (player == null || village == null) return;
                level.getChunk(village);
                var at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, village);
                level.setDefaultSpawnPos(at, 0);
                player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                RealHumanCraft.LOG.info("Play world: village at {}", at);
            });
        }
    }

    private static int picked(Scene scene) {
        tour = -1;
        return demo(scene);
    }

    /** The next scene of the tour once the last is over; its words stay above the hotbar while it plays. */
    private static void guide(Minecraft mc) {
        if (tour < 0) return;
        if (demo == null && --tourWait <= 0) {
            var name = TOUR[tour][0];
            demo(GoreScenes.ALL.stream().filter(s -> s.name.equals(name)).findFirst().orElseThrow());
            tour = (tour + 1) % TOUR.length;
            tourWait = 60;
        }
        if (age % 20 != 0) return;
        int shown = Math.floorMod(tour - 1, TOUR.length);
        mc.player.displayClientMessage(Component.literal(age < 60 ? "Demo mulai sebentar lagi. Lihat ke depan saja." : (shown + 1) + "/" + TOUR.length + "  " + TOUR[shown][1]), true);
    }

    private static int demo(Scene scene) {
        demo = scene;
        demoAt = 0;
        demoNext = (GoreScenes.ALL.indexOf(scene) + 1) % GoreScenes.ALL.size();
        var player = Minecraft.getInstance().player;
        // The scenes are laid out to the south.
        player.setYRot(0);
        player.setXRot(scene.name.startsWith("fight_") ? 8 : 10);
        Wedged.roll = scene.name.startsWith("fight_wedge") ? 0 : -1;
        Grapple.roll = scene.name.startsWith("fight_free") ? 0 : scene.name.startsWith("fight_") ? 0.99f : -1;
        player.displayClientMessage(Component.literal(scene.name), false);
        return 1;
    }

    private static void demoTick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            if (!creating && mc.getOverlay() == null && mc.screen != null) createWorld(mc);
            return;
        }
        if (++age == 1) for (String command : List.of("time set 2000", "gamerule doMobSpawning false", "gamerule doMobLoot false", "gamerule sendCommandFeedback false", "kill @e[type=!player]"))
            mc.player.connection.sendCommand(command);
        guide(mc);
        if (demo == null) return;
        int n = demoAt++;
        play(mc, demo, n);
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof net.minecraft.world.entity.Mob && e.distanceToSqr(mc.player) < 400) demoMoved.merge(e.getType().toShortString() + "#" + e.getId(), e.position().distanceTo(new Vec3(e.xo, e.yo, e.zo)), Double::sum);
        }
        if (demo.name.startsWith("step_") && n >= PAUSE + 10) drawStep(mc, demo, n - PAUSE - 10);
        if (n < PAUSE + settle(demo) + demo.ticks) return;
        // So that the log tells an empty scene from one where things moved.
        RealHumanCraft.LOG.info("Demo {}: blocks moved {}", demo.name, demoMoved);
        demoMoved.clear();
        // The keys are the player's again.
        demo = null;
        var keys = mc.options;
        for (var key : List.of(keys.keyUse, keys.keyUp, keys.keyLeft, keys.keyDown, keys.keyShift, keys.keyAttack, keys.keyJump)) key.setDown(false);
        FightingView.raised = false;
        Wedged.roll = Grapple.roll = -1;
    }

    private static void createWorld(Minecraft mc) {
        creating = true;
        mc.options.pauseOnLostFocus = false;
        if (!DEMO) {
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
        }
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
        // A hand taken to a block through Rust, as mining, placing and a villager at work do: it once overran its buffer.
        if (age == 60 && mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> r
                && r.getModel() instanceof net.minecraft.client.model.HumanoidModel<?> model) {
            var spot = mc.player.position().add(0, 1, 1);
            for (float t = 0; t <= 1; t += 0.25f) ToolView.reach(mc.player, model, spot, t, true, 1, 0);
            RealHumanCraft.LOG.info("Self check: a hand reached a block through Rust");
            // As when a world opens: the first ticks come before the first frame, with no camera yet.
            var dispatcher = mc.getEntityRenderDispatcher();
            var camera = dispatcher.camera;
            dispatcher.camera = null;
            try {
                for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.LivingEntity body && body != mc.player) Ragdoll.standing(body);
                Embedded.tick(mc);
            } finally {
                dispatcher.camera = camera;
            }
            RealHumanCraft.LOG.info("Self check: creatures were read before the first frame");
        }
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

    /** Photographs every reaction at its peak, from your own eyes and from the front. */
    private static void poses(Minecraft mc) throws Exception {
        var names = new ArrayList<>(REACTIONS.keySet());
        names.add("burning");
        int n = age - 60, step = 30, i = n / step / 2;
        if (n < 0) return;
        if (System.getProperty("rhc.scenes") != null) {
            scenes(mc, n);
            return;
        }
        mc.gui.getChat().clearMessages(true);
        mc.getToasts().clear();
        RealHumanCraftClient.panelOpen = false;
        if (i >= names.size()) {
            finished = true;
            mc.stop();
            return;
        }
        boolean outside = n / step % 2 == 1;
        String name = names.get(i);
        mc.options.setCameraType(outside ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        mc.player.setYRot(0);
        mc.player.setXRot(outside ? 0 : 10);
        if (n % step == 0) {
            if (name.equals("burning")) mc.getSingleplayerServer().execute(() -> mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst().igniteForSeconds(3));
            else Reactions.play(mc.player, name, 1);
        }
        if (n % step == (name.equals("hard_fall") ? 8 : name.equals("burning") ? 18 : 4)) {
            Files.createDirectories(POSES);
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(POSES.resolve(name + (outside ? "_tpp.png" : "_fpp.png")));
            }
        }
    }

    /** Photographs every scene, from your own eyes, or from the front for -Prhc.scenes=tpp. */
    private static void scenes(Minecraft mc, int n) throws Exception {
        mc.gui.getChat().clearMessages(true);
        mc.getToasts().clear();
        RealHumanCraftClient.panelOpen = false;
        boolean outside = System.getProperty("rhc.scenes").equals("tpp");
        if (n >= sceneTicks()) {
            finished = true;
            mc.stop();
            return;
        }
        mc.options.setCameraType(outside ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        for (var scene : scenes()) {
            if (n >= length(scene)) {
                n -= length(scene);
                continue;
            }
            // The camera in front would be inside a stretcher, and a bag is on the back.
            if (outside && (scene.name.startsWith("stretcher") || scene.name.equals("medical_bag_worn") || scene.name.equals("crowd_items"))) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (n == 0 && !Vitals.down(mc.player)) {
                mc.player.setYRot(0);
                mc.player.setXRot(outside ? 20 : 10);
            }
            // Looking up lifts the camera over the table.
            if (outside && List.of("table", "treat_saw", "treat_tweezers").contains(scene.name)) mc.player.setXRot(-8);
            // Hands at a table are below the usual view.
            if (!outside && List.of("treat_saw", "treat_tweezers").contains(scene.name)) mc.player.setXRot(35);
            if (scene.name.startsWith("saw_") && !scene.name.equals("saw_self_leg")) {
                // From the side, over the table; in your own eyes, down at the hands.
                // Turned away from a body on the ground the hands could not be at it.
                if (outside) mc.player.setYRot(scene.name.equals("saw_corpse") ? 0 : 65);
                mc.player.setXRot(outside ? (scene.name.equals("saw_film") ? -40 : -28) : 35);
            }
            // A film of a treatment: from the front on oneself, from the side on someone else.
            if (scene.name.startsWith("work_")) {
                if (outside) mc.player.setYRot(scene.name.endsWith("_own") ? 50 : 65);
                mc.player.setXRot(outside ? -38 : 35);
            }
            // The hot bar would cover what is done low down.
            mc.options.hideGui = scene.name.startsWith("saw_") || scene.name.startsWith("work_") || outside && scene.name.startsWith("film_");
            if (outside && List.of("saw_self_leg", "saw_body", "saw_corpse").contains(scene.name)) mc.player.setXRot(-55);
            // Whoever gets help would stand in the way of the camera.
            if (outside && List.of("treat_other", "treat_low", "wash").contains(scene.name)) mc.player.setYRot(50);
            if (outside && List.of("faint", "wake", "dies").contains(scene.name) && Ragdolls.of(mc.player) != null) {
                // From the side and above: straight ahead the body falls into the camera.
                mc.player.setYRot(75);
                mc.player.setXRot(-25);
            }
            if (!outside && scene.name.startsWith("cut_")) mc.player.setXRot(scene.name.startsWith("cut_self") ? 25 : 32);
            if (scene.name.startsWith("blood")) {
                // The floor is what matters.
                mc.player.setXRot(outside ? -30 : scene.name.equals("blood_wall") ? 55 : 28);
                if (outside) mc.player.setYRot(45);
            }
            // Seen from the side once the blow is under way, the body staying as it stood.
            if (outside && scene.name.startsWith("film_")) {
                // A push to the side shows from the front.
                mc.player.setYRot(!scene.name.equals("film_side") && (n > PAUSE + 1 || scene.name.endsWith("_then")) ? 72 : 0);
                mc.player.yHeadRot = mc.player.yHeadRotO = mc.player.getYRot();
                mc.player.yBodyRot = mc.player.yBodyRotO = 0;
                mc.player.setXRot(8);
            }
            if (scene.name.startsWith("own_")) {
                // From the front and a little above, to see the same body as others do.
                if (n == 0) mc.player.setXRot(0);
                // Sitting down and lying down turn the head, so look again after.
                if (n == PAUSE + 8 && !outside && scene.name.endsWith("_down") || n == PAUSE + 20 && scene.name.equals("own_stretcher")) mc.player.setXRot(scene.name.equals("own_stretcher") ? 80 : 60);
                if (scene.name.contains("swing") && n == PAUSE + scene.ticks - 3) mc.player.swing(InteractionHand.MAIN_HAND);
                if (outside) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            var camera = (Entity) mc.player;
            if (scene.name.startsWith("fight_")) {
                // Until it goes beside who lies, the lying scene looks the usual way; then the teleport's way holds.
                // The server turns whoever ties or finishes towards the other one.
                if (Posture.move(mc.player) >= Posture.CLINCH) {
                    mc.player.yBodyRot = mc.player.yHeadRot = mc.player.getYRot();
                } else if (!scene.name.equals("fight_wedge_lying") || n <= PAUSE + DRAWN + 70) {
                    mc.player.setYRot(0);
                    mc.player.yHeadRot = mc.player.yBodyRot = 0;
                } else {
                    // A body turns after the head only when it walks.
                    mc.player.yBodyRot = mc.player.yHeadRot = mc.player.getYRot();
                }
                if (n <= PAUSE + DRAWN || scene.name.equals("fight_kick") || scene.name.startsWith("fight_wedge")) mc.player.setXRot(scene.name.equals("fight_kick") ? 40 : scene.name.equals("fight_wedge_lying") && n > PAUSE + DRAWN + 20 ? 45 : 8);
                Wedged.roll = scene.name.startsWith("fight_wedge") ? 0 : -1;
                Grapple.roll = scene.name.startsWith("fight_free") ? 0 : 0.99f;
                if (outside) {
                    // Seen from the side by a stand, so that the blow goes on as aimed.
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.decoration.ArmorStand) camera = e;
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    mc.options.hideGui = true;
                }
            }
            if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
            // With another's camera Minecraft tells the server nothing of where the player is, and a ledge is judged there.
            if (camera != mc.player && scene.name.matches("fight_(climb|hang|grab|sit).*")) {
                mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                        mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYRot(), mc.player.getXRot(), mc.player.onGround()));
            }
            // Minecraft takes no steps from the keys while the camera is another's: the film moves them itself.
            if (camera != mc.player && scene.name.startsWith("fight_") && mc.options.keyUp.isDown() && !scene.name.startsWith("fight_wedge")) {
                double pace = Prone.down(mc.player) ? 0.035 : mc.player.isShiftKeyDown() ? 0.065 : mc.player.isSprinting() ? 0.28 : 0.2;
                mc.player.setDeltaMovement(0, mc.player.getDeltaMovement().y, pace);
            }
            mc.options.fov().set(outside && (scene.name.startsWith("gore") || scene.name.startsWith("saw_")) ? (List.of("saw_self_leg", "saw_body", "saw_corpse").contains(scene.name) ? 55 : 35) : outside && scene.name.startsWith("work_") ? 62 : outside && scene.name.startsWith("transplant_") ? 25 : 70);
            play(mc, scene, n);
            if (scene.name.startsWith("step_") && n >= PAUSE + 10) drawStep(mc, scene, n - PAUSE - 10);
            RealHumanCraftClient.panelOpen = scene.name.equals("blind_eye") || scene.name.equals("hud_hurt") && !outside;
            if (outside && scene.name.equals("leg_lost")) {
                // Crawling towards the camera would put it inside the body.
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.player.setXRot(50);
            }
            // Waking takes long enough for two pictures.
            // Twelve pictures of a treatment from its first tick to its last.
            int from = scene.name.startsWith("work_") ? PAUSE + settle(scene) : scene.name.startsWith("fight_") ? PAUSE + DRAWN - 2 : FILM > 0 ? PAUSE : 0, every = from > 0 ? FILM > 0 ? FILM : Math.max(1, (PAUSE + scene.ticks - from) / 12) : FILM;
            boolean early = every > 0 ? n >= from && n < PAUSE + scene.ticks && (n - from) % every == 0 : scene.name.equals("wake") && n == PAUSE + 10;
            boolean narrow = Arrays.asList(scene.commands).contains("narrow");
            // Every tick, or a change of the window would undo it before the picture.
            size(mc, narrow ? 960 : 1280, 720);
            if (n == PAUSE + scene.ticks || early) {
                Files.createDirectories(POSES);
                if (scene.name.startsWith("crowd")) {
                    RealHumanCraft.LOG.info("{}: {} FPS on {}, detail {}, server tick {} ms, {} stains and {} drops {} us, {} ragdolls {} ms, motion {} us, mod on the server {} us, Java {} MB, Rust {} KB", scene.name, mc.getFps(), Hardware.RENDERER, Cost.Side.CLIENT.level, BodySimCommand.num(mc.getSingleplayerServer().getAverageTickTimeNanos() / 1e6), Blood.STAINS.size(), Blood.drops, (int) Blood.micros,
                            Ragdolls.ALL.size(), Ragdolls.micros / 1000, (int) Motion.micros, (int) RealHumanCraft.tickMicros,
                            (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20, NativeEngine.memory(0) >> 10);
                }
                var file = POSES.resolve(scene.name + (every > 0 ? "_%03d".formatted(n) : early ? "0" : "") + (outside ? "_tpp.png" : "_fpp.png"));
                var image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
                if (image.getWidth() * 9 != image.getHeight() * (narrow ? 12 : 16)) RealHumanCraft.LOG.error("Picture {} is {} x {}", scene.name, image.getWidth(), image.getHeight());
                // Writing on this thread would make the next ticks of a film run without a picture drawn between them.
                Util.ioPool().execute(() -> {
                    try (image) {
                        image.writeToFile(file);
                    } catch (IOException e) {
                        RealHumanCraft.LOG.error("Check failed", e);
                    }
                });
            }
            return;
        }
    }

    /** Reactions and the command that causes each. */
    private static final Map<String, String> REACTIONS = new LinkedHashMap<>();
    /** Ticks between two reactions. */
    private static final int REACTION_TICKS = 22, HARD_FALL_TICKS = 36;
    private static final List<String> PARTS = List.of("head", "chest", "belly", "left_arm", "right_arm", "left_leg", "right_leg");

    static {
        for (String part : PARTS) {
            REACTIONS.put("hit_" + part, "bodysim hit " + part + " blunt 1");
        }
        REACTIONS.put("hard_fall", "bodysim hit left_leg fall 4");
        // Last, because nothing interrupts it for longer than REACTION_TICKS.
        REACTIONS.put("stagger", "bodysim hit chest blast 1");
    }

    private static final Set<String> PLAYED = new HashSet<>(), VIEWED = new HashSet<>();

    /** The reaction or check the wounds are at, and since which tick. */
    private static int wound, woundSince;
    /** The checks after the reactions, and how long each waits at most for what it looks at. */
    private static final int WOUND_CHECKS = 7;

    /** Causes every reaction by command, then burns, stabs and heals the player. */
    private static void wounds(Minecraft mc, int n) throws Exception {
        var player = mc.player;
        var names = new ArrayList<>(REACTIONS.keySet());
        int waited = n - woundSince;
        String now = Reactions.playing(player);
        PLAYED.add(now);
        var turned = new Vector3f();
        Reactions.view(player, 0, player.getEyePosition(), turned);
        // A light blow only jolts the view by little.
        if (turned.length() > 0.5) VIEWED.add(now);
        if (wound < names.size()) {
            // A hard fall can't be interrupted, so it gets all of its time.
            if (wound > 0 || n > 0) {
                String last = names.get(wound);
                // A hit on top of another one goes onto a layer of its own, so the one before has to end first.
                if (waited < REACTION_TICKS && now.startsWith("hit_") && PLAYED.contains(last)) return;
                if (waited < (last.equals("hard_fall") ? HARD_FALL_TICKS : REACTION_TICKS) && (last.equals("hard_fall") || !PLAYED.contains(last) || !VIEWED.contains(last))) return;
                wound++;
                woundSince = n;
            }
            if (wound < names.size()) {
                player.connection.sendCommand("bodysim heal");
                player.connection.sendCommand(REACTIONS.get(names.get(wound)));
                return;
            }
            waited = 0;
        }
        var state = Injuries.of(player);
        var server = mc.getSingleplayerServer();
        int check = wound - names.size();
        if (check >= WOUND_CHECKS) return;
        boolean ready = switch (check) {
            case 0 -> true;
            // Two seconds on fire.
            case 1 -> waited >= 40 || waited >= 20 && PLAYED.contains("burning") && VIEWED.contains("burning") && state.keySet().stream().filter(k -> k.endsWith(".burn")).count() >= 5;
            case 2 -> waited >= 20 || waited >= 2 && Injuries.describe(state).isEmpty();
            case 3 -> waited >= 10 || waited >= 2 && state.getOrDefault("chest.bone", 0f) > 0;
            case 4 -> waited >= 6;
            case 5 -> waited >= 5;
            default -> waited >= 1;
        };
        if (!ready) return;
        wound++;
        woundSince = n;
        switch (check) {
            case 0 -> {
                player.connection.sendCommand("bodysim heal");
                server.execute(() -> server.getPlayerList().getPlayers().getFirst().igniteForSeconds(3));
            }
            case 1 -> {
                names.add("burning");
                step("reactions", PLAYED.containsAll(names) && VIEWED.containsAll(names),
                        "%d of %d reactions moved the body, %d of them the own view".formatted(PLAYED.stream().filter(names::contains).count(), names.size(), VIEWED.stream().filter(names::contains).count()));
                step("burns", state.keySet().stream().filter(k -> k.endsWith(".burn")).count() >= 5, "after 2 seconds on fire: " + state.size() + " wounds");
                server.execute(() -> server.getPlayerList().getPlayers().getFirst().clearFire());
                player.connection.sendCommand("bodysim heal");
            }
            case 2 -> {
                step("heal", Injuries.describe(state).isEmpty(), "wounds after /bodysim heal: " + state);
                player.connection.sendCommand("bodysim hit chest pierce 6");
            }
            case 3 -> {
                boolean organ = state.keySet().stream().anyMatch(k -> !k.contains("."));
                step("layers", state.getOrDefault("chest.hole", 0f) > 0 && state.getOrDefault("chest.muscle", 0f) > 0 && state.getOrDefault("chest.bone", 0f) > 0,
                        "stab in the chest" + (organ ? " reached an organ: " : " passed between the organs: ") + state + ", %.1f us per hit, panel shows %d lines".formatted(Injuries.micros, RealHumanCraftClient.linesDrawn));
                // The stab may reach an organ by chance, and whoever is knocked out by it feels nothing.
                step("feelings", Vitals.out(player) || Feelings.sore >= 1 && Feelings.lines(player).size() >= 1, "instead of hearts, the figure shows %d sore parts".formatted(Feelings.sore));
                player.connection.sendCommand("bodysim status");
                player.connection.sendCommand("bodysim embed arrow left_arm");
            }
            // The body's page of the panel has been looked at; now what everything costs.
            case 4 -> RealHumanCraftClient.turnPage();
            case 5 -> {
                photograph(mc, "performance");
                step("performance", RealHumanCraftClient.linesDrawn >= Cost.values().length + 5 && Device.profile != null && Cost.WEIGHT.micros > 0 && Cost.POSES.micros > 0 && Engine.Part.BUDGET.ready(),
                        "%d lines, detail %d of the client and %d of the server, profile %s".formatted(RealHumanCraftClient.linesDrawn, Cost.Side.CLIENT.level, Cost.Side.SERVER.level, Device.profile));
                RealHumanCraftClient.turnPage();
                step("panel pages", !RealHumanCraftClient.panelOpen, "the key shows the body, the costs, then nothing");
                RealHumanCraftClient.turnPage();
            }
            case 6 -> step("skin and arrows", Skin.shows(player) && Embedded.placed(player),
                    "%d wounds, painted on the skin: %s, in %.0f us; %d arrow in the arm, shown: %s".formatted(Marks.of(player).size(), Skin.shows(player), Skin.micros, Stuck.of(player).size(), Embedded.placed(player)));
            default -> {}
        }
    }

    /** One state of the body: the animation it must show, the ticks until it is in full swing, and how to get there. */
    record Scene(String name, int ticks, String... commands) {}

    static final String ARM_OFF = "bodysim amputate left_forearm", CUT = "bodysim bleed belly", CLOSE = "bodysim stabilize", USE = "use ", REACT = "react ", ARROW = "bodysim embed arrow chest", WEAR = "wear ", TREAT = "treat ", DRAW = "draw ", STRIKE = "strike ";
    /** Ticks before a fight scene strikes, so that the weapon is out, and between the blows asked for. */
    private static final int DRAWN = 20, AGAIN = 6;
    private static final List<Scene> SCENES = List.of(
            new Scene("watch_left_look", 22, WEAR + "smartwatch left", WEAR + "watch right", "look"),
            new Scene("dizzy", 24, "bodysim set blood 85"),
            new Scene("shiver_shock", 14, "bodysim set blood 75"),
            new Scene("kneel", 24, "bodysim set blood 64"),
            new Scene("breathless", 14, "bodysim set oxygen 45"),
            new Scene("shiver_tired", 24, "bodysim set sleep 5"),
            new Scene("hold_wound", 24, CUT),
            new Scene("limb_lost", 10, ARM_OFF),
            new Scene("arm_lost", 24, ARM_OFF, CLOSE),
            new Scene("leg_lost", 24, "item replace entity @s armor.legs with minecraft:iron_leggings", "item replace entity @s armor.chest with minecraft:iron_chestplate", "bodysim amputate left_shin", "bodysim amputate right_upper_arm", CLOSE),
            new Scene("blind_eye", 14, "bodysim bleed eye_right"),
            new Scene("cough_blood", 9, REACT + "cough_blood"),
            new Scene("eat_hurt", 17, CUT, CLOSE, USE + "minecraft:golden_apple"),
            new Scene("eat_one_hand", 26, ARM_OFF, CLOSE, USE + "minecraft:golden_apple"),
            new Scene("drink_hurt", 17, CUT, CLOSE, USE + "minecraft:potion"),
            new Scene("drink_one_hand", 26, ARM_OFF, CLOSE, USE + "minecraft:potion"),
            new Scene("drink_antidote", 17, USE + "realhumancraft:antidote"),
            new Scene("hold_stuck", 24, ARROW),
            new Scene("snap", 13, ARROW, "snap"),
            new Scene("fever", 14, "bodysim infect left_forearm"),
            new Scene("sick_belly", 24, "bodysim poison food 60"),
            new Scene("poisoned", 24, "bodysim poison venom 60"),
            new Scene("lie_bed", 14, CUT, CLOSE, "time set 12600", "bed"),
            new Scene("lie_floor", 50, "time set 2000", "lie"),
            new Scene("get_up", 20, "rise"),
            new Scene("treat_body", 125, CUT, TREAT + "bandage"),
            new Scene("treat_arm", 125, "bodysim hit left_forearm cut 5", TREAT + "bandage"),
            new Scene("treat_other", 100, "summon villager ~ ~ ~1.1 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[180f,0f]}", TREAT + "painkiller other"),
            new Scene("treat_leg", 125, "kill @e[tag=d]", "bodysim hit right_shin cut 5", TREAT + "bandage"),
            // The faint, seen as it happens.
            new Scene("collapse", 34, "bodysim faint 4"),
            new Scene("faint", 44, "bodysim faint 3"),
            new Scene("wake", 110));
    /** Only for pictures: wounds and what sticks in them. */
    private static final List<Scene> SKIN = List.of(
            new Scene("blood_vein", 90, "bodysim hit left_forearm cut 6", "bodysim hit right_thigh cut 6"),
            new Scene("blood_artery", 90, "item replace entity @s weapon.mainhand with minecraft:stick", "bodysim bleed artery_thigh_left"),
            new Scene("blood_stump", 60, ARM_OFF),
            new Scene("blood_mob", 60, "summon cow ~ ~ ~3 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[90f,0f]}", "damage @e[tag=d,limit=1] 4 minecraft:arrow", "bodysim hit chest cut 5 @e[tag=d,limit=1]"),
            new Scene("blood_pig", 10, "time set 2000", "kill @e[tag=d]", "summon pig ~ ~ ~2.5 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[90f,0f]}", "bodysim hit chest cut 5 @e[tag=d,limit=1]"),
            new Scene("blood_dies", 160, "bodysim hit chest cut 8 @e[tag=d,limit=1]", "damage @e[tag=d,limit=1] 1000 minecraft:player_attack"),
            new Scene("blood_wall", 60, "kill @e[tag=d]", "execute align xyz run fill ~-1 ~ ~1 ~1 ~1 ~1 minecraft:smooth_quartz", "item replace entity @s weapon.mainhand with minecraft:stick", "bodysim bleed artery_neck"),
            new Scene("blood_rain", 200, "execute align xyz run fill ~-1 ~ ~1 ~1 ~1 ~1 minecraft:air", "weather rain"),
            new Scene("skin_kinds", 20, "weather clear", "bodysim hit chest burn 9", "bodysim hit left_upper_arm burn 2", "bodysim hit right_upper_arm blunt 5", "bodysim hit belly pierce 9", "bodysim hit left_thigh burn 5"),
            new Scene("bandaged", 20, "bodysim hit left_forearm cut 5", "old bandage", "bodysim hit belly cut 3", TREAT + "bandage"),
            new Scene("wounds_fresh", 20, "kill @e[tag=d]", "bodysim hit chest cut 5", "bodysim hit left_forearm cut 4", "bodysim hit right_forearm cut 4", "bodysim hit left_thigh pierce 3", "bodysim hit belly burn 4"),
            new Scene("wounds_closed", 20, "bodysim hit chest cut 5", "bodysim hit left_forearm cut 4", "bodysim hit right_forearm cut 4", "bodysim hit belly burn 4", "bodysim pass 150"),
            new Scene("scars", 20, "bodysim hit chest cut 5", "bodysim hit left_forearm cut 4", "bodysim hit right_forearm cut 4", "bodysim hit belly burn 4", CLOSE, "bodysim pass 400", CLOSE, "bodysim pass 400", CLOSE, "bodysim pass 400"),
            new Scene("infected", 20, "bodysim infect right_forearm", "bodysim infect chest"),
            new Scene("wither", 20, "bodysim hit right_forearm blunt 1", "bodysim poison wither 60"),
            new Scene("stuck", 20, "bodysim embed arrow chest", "bodysim embed arrow left_thigh", "bodysim embed trident belly", "bodysim embed arrow right_forearm"),
            new Scene("stuck_arm", 20, "bodysim embed arrow right_forearm", CLOSE),
            new Scene("snapped", 45, "bodysim embed arrow chest", "snap"),
            new Scene("pull", 74, ARROW, CLOSE, TREAT + "pull"),
            new Scene("pull_tool", 74, "bodysim embed arrow left_thigh", CLOSE, TREAT + "pull forceps"),
            new Scene("treat_painkiller", 100, TREAT + "painkiller"),
            new Scene("treat_booster", 100, TREAT + "booster"),
            new Scene("treat_epinephrine", 70, TREAT + "epinephrine"),
            new Scene("treat_saline", 195, TREAT + "saline"),
            new Scene("treat_again", 70, "bodysim hit left_forearm cut 5", "old bandage", TREAT + "bandage"),
            new Scene("treat_low", 60, "kill @e[tag=d]", "summon sheep ~ ~ ~1.2 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[90f,0f]}", TREAT + "saline other"),
            new Scene("stuck_chest", 6, REACT + "stuck_chest"),
            new Scene("stuck_left_arm", 7, REACT + "stuck_left_arm"),
            new Scene("stuck_right_leg", 6, REACT + "stuck_right_leg"),
            new Scene("stuck_head", 6, REACT + "stuck_head"),
            new Scene("stuck_belly", 6, REACT + "stuck_belly"),
            new Scene("stuck_right_arm", 6, REACT + "stuck_right_arm"),
            new Scene("stuck_left_leg", 6, REACT + "stuck_left_leg"),
            new Scene("eat_charcoal", 8, USE + "realhumancraft:activated_charcoal"),
            new Scene("husk", 12, "time set 2000", "summon husk ~1.3 ~ ~-0.3 {Silent:1b,attributes:[{id:\"minecraft:generic.movement_speed\",base:0d},{id:\"minecraft:generic.follow_range\",base:0d}],Tags:[\"d\"],Rotation:[0f,0f]}"),
            new Scene("die_husk", 40, "damage @e[tag=d,limit=1] 1000 minecraft:generic"),
            new Scene("weak_wall", 60, "time set 2000", "kill @e[tag=d]", "execute align xyz run fill ~-1 ~ ~-9 ~-1 ~2 ~14 minecraft:oak_planks", "bodysim set weak 30", "forward"),
            new Scene("vomit", 12, REACT + "vomit"),
            new Scene("stuck_mobs", 20, "summon zombie ~-1 ~ ~3 {NoAI:1b,Tags:[\"m\"],Rotation:[180f,0f]}", "summon cow ~1.5 ~ ~3.5 {NoAI:1b,Tags:[\"m\"],Rotation:[120f,0f]}",
                    "bodysim embed arrow chest @e[tag=m,type=zombie,limit=1]", "bodysim embed trident belly @e[tag=m,type=zombie,limit=1]", "bodysim embed arrow left_thigh @e[tag=m,type=zombie,limit=1]", "bodysim embed arrow chest @e[tag=m,type=cow,limit=1]"),
            new Scene("stuck_dead", 40, "kill @e[tag=m]"),
            new Scene("watch_time", 22, WEAR + "watch left", "look"),
            new Scene("watch_digital", 22, WEAR + "digital_watch right", "look"),
            new Scene("watch_warns", 14, "bodysim set oxygen 70", WEAR + "smartwatch left", REACT + "watch_left_buzz"),
            new Scene("watch_put_on", 12, WEAR + "smartwatch left", REACT + "watch_left_on"),
            new Scene("watch_take_off", 14, REACT + "watch_left_off"),
            new Scene("watch_worn", 10, "item replace entity @s weapon.mainhand with realhumancraft:smartwatch", "item replace entity @s weapon.offhand with realhumancraft:watch", WEAR + "watch right", WEAR + "smartwatch left"),
            new Scene("watch_slots", 10, "give @s realhumancraft:digital_watch", WEAR + "watch right", WEAR + "smartwatch left", "inventory"),
            new Scene("bodies_whole", 25, "time set 13500", "summon zombie ~-3 ~ ~6 {NoAI:1b,Tags:[\"k\"],Fire:0s,Rotation:[180f,0f]}", "summon skeleton ~-1.6 ~ ~6 {NoAI:1b,Tags:[\"k\"],Fire:0s,Rotation:[180f,0f]}", "summon iron_golem ~0.2 ~ ~6.5 {NoAI:1b,Tags:[\"k\"],Fire:0s,Rotation:[180f,0f]}", "summon blaze ~2 ~ ~6 {NoAI:1b,Tags:[\"k\"],Fire:0s,Rotation:[180f,0f]}", "summon slime ~3.8 ~ ~6.5 {NoAI:1b,Size:2,Tags:[\"k\"],Fire:0s,Rotation:[180f,0f]}"),
            new Scene("bodies_hurt", 4, "bodysim amputate left_forearm @e[tag=k,type=zombie,limit=1]", "bodysim amputate right_upper_arm @e[tag=k,type=skeleton,limit=1]", "bodysim amputate left_upper_arm @e[tag=k,type=iron_golem,limit=1]", "damage @e[tag=k,type=blaze,limit=1] 15 minecraft:player_attack", "bodysim hit body blunt 12 @e[tag=k,type=slime,limit=1]"),
            new Scene("bodies_later", 20),
            new Scene("hud_hurt", 20, "time set 2000", "bodysim hit left_forearm cut 5", "bodysim hit right_shin blunt 3", "bodysim hit chest burn 6", "bodysim amputate right_forearm", "bodysim embed arrow left_thigh"),
            new Scene("walk", 14, "time set 2000", "kill @e[type=!player]", "walk"),
            new Scene("run", 30, "run"),
            new Scene("land", 12, "tp @s ~ ~2.4 ~"),
            new Scene("hold_arm", 20, "bodysim embed arrow right_upper_arm", CLOSE),
            new Scene("hold_leg", 20, "bodysim embed arrow left_thigh", CLOSE),
            new Scene("hold_belly", 20, "bodysim embed arrow belly", CLOSE),
            new Scene("limp_arm", 12, "bodysim hit left_upper_arm blunt 14", CLOSE, "walk"),
            new Scene("mobs_stairs", 30, "time set 13500", "fill ~-3 ~ ~5 ~-3 ~ ~5 minecraft:smooth_stone_slab", "fill ~ ~ ~5 ~ ~ ~5 minecraft:smooth_stone_slab",
                    "execute align xyz run summon zombie ~-2 ~0.5 ~5.5 {Silent:1b,Tags:[\"m\"],attributes:[{id:\"minecraft:generic.movement_speed\",base:0d}],Rotation:[180f,0f]}", "execute align xyz run summon husk ~1 ~0.5 ~5.5 {Silent:1b,Tags:[\"m\"],attributes:[{id:\"minecraft:generic.movement_speed\",base:0d}],Rotation:[180f,0f]}"),
            new Scene("stairs", 25, "time set 2000", "kill @e[tag=m]", "fill ~-9 ~ ~-9 ~9 ~ ~9 minecraft:air", "execute align xyz run setblock ~-1 ~ ~ minecraft:smooth_stone_slab", "execute align xyz run tp @s ~ ~0.5 ~0.5"),
            new Scene("dies", 44, "damage @s 1000 minecraft:generic"),
            // How fast it is with a hundred creatures, and when forty of them fall.
            new Scene("crowd", 70, "kill @e[type=!player]", "crowd"),
            new Scene("crowd_blood", 150, "execute as @e[tag=c] run bodysim hit chest cut 5"),
            new Scene("crowd_dead", 30, "kill @e[type=!player]"),
            // The chat must tell what failed; the parts are reset and go on.
            new Scene("rust_error", 20, "bodysim panic skin", "bodysim hit chest cut 5", "summon zombie ~1 ~ ~3 {NoAI:1b,Tags:[\"m\"]}", "bodysim panic ragdolls", "kill @e[tag=m]"));
    /** Bodies nothing holds up any more; only for pictures. */
    private static final List<Scene> LIMP = List.of(
            new Scene("corpse_stairs", 60, "kill @e[type=!player]", "fill ~-1 ~ ~3 ~1 ~ ~6 minecraft:stone", "fill ~-1 ~1 ~4 ~1 ~1 ~6 minecraft:stone", "fill ~-1 ~ ~2 ~1 ~ ~2 minecraft:oak_stairs[facing=south]",
                    "fill ~-1 ~1 ~3 ~1 ~1 ~3 minecraft:oak_stairs[facing=south]", "summon villager ~ ~2 ~4 {Silent:1b,NoAI:1b,Tags:[\"d\"],Rotation:[180f,0f]}", "damage @e[tag=d,limit=1] 1000 minecraft:arrow"),
            new Scene("corpse_fence", 60, "kill @e[type=!player]", "bodysim corpses clear", "fill ~-4 ~ ~1 ~4 ~3 ~7 minecraft:air", "fill ~-2 ~ ~3 ~2 ~ ~3 minecraft:oak_fence",
                    "summon villager ~ ~1.5 ~3.4 {Silent:1b,NoAI:1b,Tags:[\"d\"],Rotation:[180f,0f]}", "damage @e[tag=d,limit=1] 1000 minecraft:generic"),
            new Scene("corpse_near", 40, "kill @e[type=!player]", "bodysim corpses clear", "fill ~-4 ~ ~1 ~4 ~3 ~7 minecraft:air", "summon villager ~ ~ ~1.3 {Silent:1b,Tags:[\"d\"],Rotation:[180f,0f]}", "damage @e[tag=d,limit=1] 1000 minecraft:generic"),
            new Scene("drag", 30, "carry", "back"),
            new Scene("shoulder", 30, "carry"),
            new Scene("toss", 5, "toss"),
            new Scene("kick", 5, REACT + "kick"),
            new Scene("shove", 5, REACT + "shove"),
            new Scene("armor_hit", 3, REACT + "armor_hit"),
            new Scene("shield_hit", 3, REACT + "shield_left_hit"),
            new Scene("kneel_husk", 6, "kill @e[type=!player]", "bodysim corpses clear", "summon husk ~1.4 ~ ~-0.2 {Silent:1b,Tags:[\"d\"],Rotation:[0f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0d},{id:\"minecraft:generic.follow_range\",base:0d}]}"),
            new Scene("die_kneel", 24, CLOSE, "manner KNEEL", "damage @e[tag=d,limit=1] 1000 minecraft:generic"),
            new Scene("stagger_husk", 6, "kill @e[type=!player]", "bodysim corpses clear", "summon husk ~1.4 ~ ~-0.2 {Silent:1b,Tags:[\"d\"],Rotation:[0f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0d},{id:\"minecraft:generic.follow_range\",base:0d}]}"),
            new Scene("die_stagger", 14, CLOSE, "manner STAGGER", "damage @e[tag=d,limit=1] 1000 minecraft:generic"),
            new Scene("legs_husk", 6, "kill @e[type=!player]", "bodysim corpses clear", "summon husk ~1.4 ~ ~-0.2 {Silent:1b,Tags:[\"d\"],Rotation:[0f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0d},{id:\"minecraft:generic.follow_range\",base:0d}]}"),
            new Scene("die_legs", 5, CLOSE, "manner LEGS", "damage @e[tag=d,limit=1] 1000 minecraft:generic"),
            new Scene("trip_husk", 6, "kill @e[type=!player]", "bodysim corpses clear", "summon husk ~1.4 ~ ~-0.2 {Silent:1b,Tags:[\"d\"],Rotation:[0f,0f],attributes:[{id:\"minecraft:generic.movement_speed\",base:0d},{id:\"minecraft:generic.follow_range\",base:0d}]}"),
            new Scene("die_trip", 6, CLOSE, "manner TRIP", "damage @e[tag=d,limit=1] 1000 minecraft:generic"),
            new Scene("limp", 24, "time set 2000", "kill @e[type=!player]", "bodysim corpses clear", "fill ~-9 ~ ~-9 ~9 ~4 ~9 minecraft:air", "bodysim hit left_thigh blunt 16", "walk"),
            new Scene("hop", 25, "bodysim amputate left_shin", "bodysim stabilize", "walk"),
            new Scene("crutch", 26, "bodysim amputate left_shin", "bodysim stabilize", "item replace entity @s weapon.mainhand with realhumancraft:crutch", "walk"),
            new Scene("crawl", 34, "bodysim amputate left_shin", "bodysim amputate right_thigh", "bodysim stabilize", "low", "walk"),
            new Scene("crawl_husk", 30, "kill @e[type=!player]", "tp @s ~ ~ ~ ~ 0", "summon husk ~1 ~ ~3 {Silent:1b,Tags:[\"d\"],Rotation:[90f,0f],attributes:[{id:\"minecraft:generic.follow_range\",base:0d}]}", "bodysim amputate left_shin @e[tag=d,limit=1]", "summon husk ~-1 ~ ~3 {Silent:1b,Tags:[\"k\"],Rotation:[-90f,0f],attributes:[{id:\"minecraft:generic.follow_range\",base:0d}]}", "bodysim hit left_thigh blunt 16 @e[tag=k,limit=1]"),
            new Scene("push", 34, "kill @e[type=!player]", "bodysim amputate left_shin", "bodysim amputate right_shin", "bodysim amputate left_forearm", "bodysim amputate right_forearm", "bodysim stabilize", "low", "walk"),
            new Scene("pale", 20, "time set 2000", "kill @e[type=!player]", "bodysim corpses clear", "fill ~-9 ~ ~-9 ~9 ~4 ~9 minecraft:air", "bodysim set blood 72"),
            new Scene("examine", 60, "kill @e[type=!player]", "bodysim hit chest cut 5", TREAT + "stethoscope"),
            new Scene("examine_corpse", 60, "summon villager ~ ~ ~1.1 {Silent:1b,Tags:[\"d\"],Rotation:[180f,0f]}", "damage @e[tag=d,limit=1] 1000 minecraft:arrow", TREAT + "stethoscope other"),
            new Scene("examined", 56),
            new Scene("cpr", 60, "kill @e[type=!player]", "bodysim corpses clear", "summon villager ~ ~ ~1.1 {Silent:1b,Tags:[\"d\"],Rotation:[180f,0f]}", "damage @e[tag=d,limit=1] 1000 minecraft:generic", TREAT + "cpr other"),
            new Scene("death", 60, "kill @e[type=!player]", "bodysim corpses clear", CUT, "give @s minecraft:diamond 5", "bodysim hit left_thigh cut 6", "bodysim bleed artery_thigh_left", "damage @s 1000 realhumancraft:bled_out"),
            new Scene("notes", 8, "notes"),
            new Scene("ghost", 24, "stay"),
            new Scene("ghost_floats", 40, "back"),
            new Scene("ghost_back", 12, "bodysim revive @s"),
            new Scene("ghost_done", 30),
            new Scene("vapour", 150, "time set 2000", "kill @e[type=!player]", "bodysim corpses clear", "fill ~-9 ~ ~-9 ~9 ~4 ~9 minecraft:air", "fillbiome ~-12 ~-2 ~-12 ~12 ~10 ~12 minecraft:snowy_plains",
                    "summon villager ~-0.7 ~ ~1.6 {Silent:1b,NoAI:1b,Tags:[\"d\"],Rotation:[90f,0f]}"),
            new Scene("wear_on", 40, "time set 2000", "tp @e[type=villager] ~ -200 ~", "bodysim corpses clear", "item replace entity @s armor.chest with minecraft:iron_chestplate"),
            new Scene("wear_done", 50),
            new Scene("wear_head", 16, "item replace entity @s armor.head with minecraft:iron_helmet"),
            new Scene("wear_legs", 30, "item replace entity @s armor.legs with minecraft:iron_leggings"),
            new Scene("wear_feet", 26, "item replace entity @s armor.feet with minecraft:iron_boots"),
            new Scene("clothes", 20, "bodysim hit chest cut 6", "bodysim hit left_forearm cut 5", "bodysim hit left_upper_arm pierce 4", "bodysim hit right_thigh cut 6", "bodysim pass 25"),
            new Scene("wash", 40, "bodysim hit chest cut 6", "bodysim hit left_forearm cut 5", "bodysim pass 25", CLOSE, "wash"),
            new Scene("sew", 50, "fill ~-2 ~ ~-2 ~2 ~ ~2 minecraft:air", "bodysim hit chest cut 6", "bodysim pass 25", CLOSE, "sew"),
            new Scene("sewn", 90),
            new Scene("tumble", 16, "kill @e[type=!player]", "tumble"),
            new Scene("boxes", 12, "time set 13500", "kill @e[type=!player]", "bodysim corpses clear", "boxes", "summon zombie ~-2 ~ ~4 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[150f,0f]}", "summon cow ~ ~ ~4.5 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[110f,0f]}",
                    "summon spider ~2.6 ~ ~5 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[150f,0f]}", "summon villager ~0.6 ~ ~2.6 {Silent:1b,Tags:[\"k\"],Rotation:[90f,0f]}"),
            new Scene("die_boxes", 40, "damage @e[tag=k,limit=1] 1000 minecraft:generic"),
            new Scene("dents", 20, "time set 2000", "kill @e[type=!player]", "bodysim corpses clear", "boxes off", "armor"));

    /** Ticks for the previous scene to fade. */
    private static final int PAUSE = POSES == null && System.getProperty("rhc.demo") == null ? 3 : 10;
    private static final Set<String> SHOWN = new HashSet<>();
    private static double lowest = 9;

    /** Takes something into the hand and starts to use it, on the creature with the tag "d" if the last word is "other". */
    private static void treat(MinecraftServer server, String[] words) {
        server.execute(() -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            String item = words[words.length > 2 && !words[2].equals("other") ? 2 : 1];
            p.setItemInHand(InteractionHand.MAIN_HAND, item.equals("pull") || item.equals("cpr") ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(Injuries.id(item))));
            var kind = item.equals("cpr") ? Actions.Kind.CPR : item.equals("stethoscope") ? Actions.Kind.EXAMINE : p.getMainHandItem().getItem() instanceof Things.Treatment t ? t.kind : Actions.Kind.PULL;
            LivingEntity target = !words[words.length - 1].equals("other") ? p
                    : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> (e.isAlive() || kind.forDead()) && e.getTags().contains("d")).getFirst();
            // A saw asks for the limb.
            if (kind == Actions.Kind.SAW) Actions.ask(p, new Actions.Ask(false, target.getId(), "left_forearm", -1, false));
            else Actions.start(p, target, kind, InteractionHand.MAIN_HAND);
        });
    }

    /** A limb freshly cut off a creature of this type, as one holds it. */
    private static ItemStack donorLimb(ServerPlayer p, String type, String region) {
        var level = p.serverLevel();
        var donor = (LivingEntity) EntityType.byString(type).orElseThrow().create(level);
        donor.moveTo(p.position().add(0, 0, 6));
        if (donor instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);
        level.addFreshEntity(donor);
        Injuries.hit(donor, new Injuries.Blow(Injuries.Kind.SEVER, 0, region, null, null));
        var piece = level.getEntitiesOfClass(LivingEntity.class, donor.getBoundingBox().inflate(3), e -> e != donor && Pieces.is(e)).getFirst();
        var stack = Pieces.stack(piece, 2);
        level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16), e -> e != p && Pieces.is(e)).forEach(Entity::discard);
        donor.discard();
        Grafts.sterilise(stack, level);
        return stack;
    }

    /** Takes the player's own limb off and sews another one on. */
    private static void graftSelf(ServerPlayer p, String type, String region) {
        Injuries.hit(p, new Injuries.Blow(Injuries.Kind.SEVER, 0, region, null, null));
        p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3), Pieces::is).forEach(Entity::discard);
        // Operating on oneself may fail; the photo wants it to have worked.
        for (int i = 0; i < 30 && Vitals.get(p, region + ".lost") > 0; i++) {
            var kit = new ItemStack(Things.SURGICAL_KIT);
            Grafts.sterilise(kit, p.serverLevel());
            p.setItemInHand(InteractionHand.MAIN_HAND, kit);
            p.setItemInHand(InteractionHand.OFF_HAND, donorLimb(p, type, region));
            Grafts.join(p, InteractionHand.MAIN_HAND, p, region, 1);
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        Vitals.stabilise(p);
    }

    /** Three of a box side by side ahead: empty and open, filled, and at work. */
    private static void clinic(ServerPlayer p, boolean cool) {
        var level = p.serverLevel();
        var limb = donorLimb(p, "minecraft:zombie", "left_forearm");
        for (int i = 0; i < 3; i++) {
            var at = p.blockPosition().offset(1 - i, 0, 2);
            level.setBlockAndUpdate(at.below(), i == 2 && !cool ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(at, (cool ? Clinic.COOLER : Clinic.AUTOCLAVE).defaultBlockState());
            var store = (Clinic.Store) level.getBlockEntity(at);
            if (i == 2) {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(cool ? Items.PACKED_ICE : Items.WATER_BUCKET));
                store.use(p, InteractionHand.MAIN_HAND);
            }
            if (i > 0 && !(cool && i == 2)) {
                var copy = limb.copy();
                copy.remove(Grafts.STERILE);
                p.setItemInHand(InteractionHand.MAIN_HAND, copy);
                store.use(p, InteractionHand.MAIN_HAND);
            }
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static int drawTicks, drawnClicks;
    private static float[] drawnFrom;
    private static Steps drawn;
    private static int drawnAt;

    /**
     * Opens the body screen on the patient ahead in the step of "draw item region phase", and works half of that phase
     * by hand so that the photo shows it.
     */
    private static void drawStep(Minecraft mc, Scene scene, int t) {
        var words = Stream.of(scene.commands).filter(c -> c.startsWith(DRAW)).findFirst().orElseThrow().split(" ");
        var server = mc.getSingleplayerServer();
        int phase = Integer.parseInt(words[3]);
        if (t == 0) {
            drawTicks = drawnClicks = 0;
            mc.setScreen(null);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                Actions.clear();
                boolean graft = words[1].equals("transplant");
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(Injuries.id(graft ? "surgical_kit" : words[1]))));
                p.setItemInHand(InteractionHand.OFF_HAND, graft ? donorLimb(p, "minecraft:zombie", words[2]) : ItemStack.EMPTY);
                for (var body : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> e.getTags().contains("d"))) {
                    var state = Injuries.copy(Injuries.of(body));
                    if (words[1].equals("surgical_kit")) state.putAll(Map.of(Anatomy.of(body).organsIn(words[2]).getFirst(), 0.8f, "vital.out", 1000f));
                    body.setData(Injuries.STATE, state);
                    if (graft) {
                        Injuries.hit(body, new Injuries.Blow(Injuries.Kind.SEVER, 0, words[2], null, null));
                        p.serverLevel().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(3), Pieces::is).forEach(Entity::discard);
                        Vitals.stabilise(body);
                    }
                    if (words[1].equals("tweezers")) Stuck.set(body, List.of(new Stuck(new ItemStack(Items.ARROW), words[2], Vec3.ZERO, new Vec3(0, 0, 1), 0.3f, false, false)));
                }
            });
            return;
        }
        var near = mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(4), e -> e != mc.player && !Pieces.is(e));
        if (mc.screen instanceof BodyScreen open && open.step == null && drawTicks == 0 && t % 4 == 0 && !near.isEmpty()) {
            // The screen offers an organ only after an examination; as if there had been one.
            if (words[1].equals("surgical_kit")) BodyScreen.EXAMINED.put(near.getFirst().getUUID(), Map.of(Anatomy.of(near.getFirst()).organsIn(words[2]).getFirst(), 0.8f));
            open.choices().stream().filter(c -> c.region().equals(words[2])).findFirst().ifPresent(open::choose);
        }
        if (!(mc.screen instanceof BodyScreen screen)) {
            if (words[1].equals("transplant") && phase == 2 && drawTicks > 0 && t % 100 == 0 && !near.isEmpty()) {
                int id = near.getFirst().getId();
                server.execute(() -> RealHumanCraft.LOG.info("Transplant played: {}, {}", Grafts.of((LivingEntity) server.overworld().getEntity(id)), Injuries.of((LivingEntity) server.overworld().getEntity(id))));
            }
            if (t < 6 || t % 4 != 0 || near.isEmpty() || mc.player.getMainHandItem().isEmpty() || words[1].equals("transplant") && mc.player.getOffhandItem().isEmpty()) return;
            if (words[1].equals("transplant") && phase == 2) {
                // Played from the click to the end; then it says what came of it.
                if (drawTicks == 0) {
                    if (!mc.options.keyUse.isDown()) KeyMapping.click(mc.options.keyUse.getKey());
                    mc.options.keyUse.setDown(true);
                }
                return;
            }
            var open = new BodyScreen(near.getFirst(), InteractionHand.MAIN_HAND, mc.player.getMainHandItem());
            mc.setScreen(open);
            return;
        }
        var step = screen.step;
        if (step == null || !step.placed) return;
        mc.options.keyUse.setDown(false);
        int now = drawTicks++;
        if (step != drawn) {
            if (drawn != null) RealHumanCraft.LOG.info("Step {} after {} ticks, the last one was worth {}", step.kind, now, drawn.quality);
            drawn = step;
            drawnAt = now;
        }
        now -= drawnAt;
        switch (step.kind) {
            case MASK -> {
                if (now == 0) screen.mouseClicked(step.cx, step.cy, 0);
            }
            case SAW -> {
                if (now == 0) screen.mouseClicked(step.cx, step.cy, 0);
                else if (step.progress < 0.5f) screen.mouseMoved(step.cx + step.reach() * Math.clamp(2 * Math.sin(now * 0.5), -1, 1), step.cy + 2);
            }
            case PULL -> {
                if (now == 0) {
                    drawnFrom = new float[] {step.tipX(), step.tipY()};
                    screen.mouseClicked(drawnFrom[0], drawnFrom[1], 0);
                } else if (step.progress < 0.5f) {
                    float x = drawnFrom[0] - step.cx, y = drawnFrom[1] - step.cy, far = (float) Math.hypot(x, y);
                    screen.mouseMoved(drawnFrom[0] + x / far * 2 * now, drawnFrom[1] + y / far * 2 * now);
                }
            }
            case SURGERY -> {
                if (step.phase == 0) {
                    if (now == 0) screen.mouseClicked(step.at(0)[0], step.at(0)[1], 0);
                    else if (step.progress < (phase == 0 ? 0.5f : 1)) {
                        var next = step.at(Math.min(1, step.progress + 0.08f));
                        screen.mouseMoved(next[0], next[1]);
                    }
                } else if (step.phase == 1 && phase > 0) {
                    float x = step.cx + step.spotX + 2, y = step.cy + step.spotY;
                    screen.mouseMoved(x, y);
                    if (phase == 2 || step.progress < 0.5f) screen.mouseClicked(x, y, 0);
                    else screen.mouseReleased(x, y, 0);
                } else if (step.phase == 2 && phase == 2 && drawnClicks < (words[1].equals("transplant") ? 5 : 2) && now % 4 == 0) {
                    var spot = step.ideal(drawnClicks++);
                    screen.mouseClicked(spot[0], spot[1], 0);
                    screen.mouseReleased(spot[0], spot[1], 0);
                }
            }
            // Of a transplant the cleaning, half done.
            case ANTISEPTIC -> {
                if (now == 0) screen.mouseClicked(step.cx - 14, step.cy - 20, 0);
                else if (phase == 0 && now < 12) screen.mouseMoved(step.cx - 14 + now, step.cy - 20 + 3 * now);
                else if (phase == 2 && now < 60) screen.mouseMoved(step.cx + 25 * Math.sin(now * 1.3), step.cy - 40 + now * 1.35);
                else if (phase == 2) screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
            }
            case SPLINT -> {
                float y = step.cy + step.h * 0.38f;
                if (now == 0) screen.mouseClicked(step.cx + 30, y, 0);
                else if (now < 31) screen.mouseMoved(step.cx + 30 - now, y);
                else screen.mouseReleased(step.cx, y, 0);
            }
            default -> {}
        }
    }

    /** Puts the player into a scene; {@code n} counts from its start. */
    private static void play(Minecraft mc, Scene scene, int n) {
        var player = mc.player;
        var server = mc.getSingleplayerServer();
        // These two go on from the scene before them.
        boolean follows = List.of("get_up", "wake", "bodies_later", "crowd_blood", "crowd_java", "crowd_dead", "drag", "shoulder", "toss", "caught", "examined", "notes", "ghost", "ghost_floats", "ghost_back", "ghost_done", "wear_done", "sewn", "saw_corpse").contains(scene.name) || scene.name.startsWith("die_") || scene.name.endsWith("_then");
        if (n == 0 && !follows) {
            if (mc.screen instanceof DeathView.Notes || mc.screen instanceof BodyScreen || mc.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen) mc.setScreen(null);
            mc.options.keyUse.setDown(false);
            mc.options.keyUp.setDown(false);
            mc.options.keyLeft.setDown(false);
            mc.options.keyDown.setDown(false);
            mc.options.keyShift.setDown(false);
            mc.options.keyAttack.setDown(false);
            mc.options.keyJump.setDown(false);
            FightingView.raised = false;
            if (Prone.down(player)) PacketDistributor.sendToServer(new Prone.Ask(0));
            player.connection.sendCommand("bodysim heal");
            player.connection.sendCommand("clear");
            server.execute(() -> {
                Actions.clear();
                var p = server.getPlayerList().getPlayers().getFirst();
                if (p.isSleeping()) p.stopSleepInBed(false, true);
                p.removeData(Watches.WORN);
                p.removeData(Bags.BACK);
                p.closeContainer();
                Company.clear();
                Company.stop(p);
                p.serverLevel().getEntitiesOfClass(Stretcher.class, p.getBoundingBox().inflate(12)).forEach(Stretcher::discard);
                // A killed stand-in would stay on as a corpse in the next picture.
                p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(12), e -> e.getTags().contains("d")).forEach(Entity::discard);
            });
        }
        for (String command : scene.commands) {
            if (!command.startsWith(STRIKE)) continue;
            String[] words = command.split(" ");
            int since = n - PAUSE - DRAWN, at = 1 + since / AGAIN;
            if (since < 0 || since % AGAIN != 0 || at >= words.length) continue;
            // "w" waits, "grab" takes hold of what is stuck, "kill" drops whoever carries it.
            if (words[at].equals("w")) continue;
            if (hands(mc, server, words[at])) continue;
            if (folk(server, words[at])) continue;
            // "near" goes beside whoever fell with it; the client has to have got there before "grab".
            if (words[at].equals("near")) {
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    for (var body : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6), e -> Wedged.in(e) != null && Fallen.of(e) != null)) {
                        var spot = Fallen.of(body).at(Anatomy.of(body).regions().indexOf(Wedged.in(body).region()));
                        // On the side the handle points to, facing it.
                        var out = spot.subtract(Fallen.of(body).at(Anatomy.of(body).regions().indexOf(Wedged.in(body).region().replace("forearm", "upper_arm")))).multiply(1, 0, 1).normalize();
                        var stand = spot.subtract(out.scale(1.2));
                        float yaw = (float) Math.toDegrees(Math.atan2(-out.x, out.z));
                        p.connection.teleport(stand.x, p.getY(), stand.z, yaw, 55);
                        // Seen from the side of that line.
                        for (var seen : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, p.getBoundingBox().inflate(8)))
                            seen.moveTo(spot.x - out.z * 2.4, p.getY() + 1.6, spot.z + out.x * 2.4, (float) Math.toDegrees(Math.atan2(-out.z, -out.x)) - 90, 28);
                    }
                });
                continue;
            }
            if (words[at].equals("grab")) {
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    for (var in : p.serverLevel().getEntitiesOfClass(Lodged.class, p.getBoundingBox().inflate(4))) p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, in.position().add(0, 0.2, 0));
                    for (var body : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> Wedged.in(e) != null && Fallen.of(e) != null)) p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, body.getBoundingBox().getCenter());
                    Wedged.grab(p);
                });
                continue;
            }
            if (words[at].equals("kill")) {
                player.connection.sendCommand("kill @e[type=husk]");
                continue;
            }
            // "h3" gathers a heavy one, "go" lets it loose.
            if (words[at].startsWith("h") || words[at].equals("go")) {
                PacketDistributor.sendToServer(new Fighting.Press(words[at].equals("go") ? Fighting.LET_GO : Integer.parseInt(words[at].substring(1))));
                continue;
            }
            PacketDistributor.sendToServer(new Fighting.Press(Integer.parseInt(words[at])));
            PacketDistributor.sendToServer(new Fighting.Press(Fighting.LET_GO));
        }
        int start = follows ? 0 : PAUSE;
        if (n != start && (settle(scene) == 0 || n != start + settle(scene))) return;
        for (String command : scene.commands) {
            if (settle(scene) > 0 && command.startsWith(TREAT) != (n != start)) continue;
            if (command.startsWith(USE)) {
                player.connection.sendCommand("item replace entity @s weapon.mainhand with " + command.substring(USE.length()));
                mc.options.keyUse.setDown(true);
                continue;
            }
            if (command.startsWith(WEAR)) {
                String[] words = command.split(" ");
                server.execute(() -> Watches.put(server.getPlayerList().getPlayers().getFirst(), words[2].equals("left") ? HumanoidArm.LEFT : HumanoidArm.RIGHT,
                        new ItemStack(BuiltInRegistries.ITEM.get(Injuries.id(words[1])))));
                continue;
            }
            if (command.startsWith("stretcher ") || command.startsWith("bag ") || command.startsWith("react ") || command.equals("company")) {
                server.execute(() -> medic(server.getPlayerList().getPlayers().getFirst(), command.split(" ")));
                continue;
            }
            if (command.startsWith("graft ")) {
                String[] words = command.split(" ");
                server.execute(() -> graftSelf(server.getPlayerList().getPlayers().getFirst(), words[1], words[2]));
                continue;
            }
            if (command.startsWith("saw ")) {
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var target = command.equals("saw leg") ? p : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> e.getTags().contains("d")).getFirst();
                    // Kneel right beside the forearm, wherever the body came to lie.
                    if (target != p && Fallen.of(target) instanceof Fallen lies) {
                        var arm = lies.at(Anatomy.of(target).regions().indexOf("left_forearm"));
                        p.connection.teleport(arm.x, p.getY(), arm.z - 0.7, 0, p.getXRot());
                    }
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BONE_SAW));
                    Actions.ask(p, new Actions.Ask(false, target.getId(), command.equals("saw leg") ? "left_thigh" : "left_forearm", -1, false));
                });
                continue;
            }
            if (command.equals("autoclaves") || command.equals("coolers")) {
                server.execute(() -> clinic(server.getPlayerList().getPlayers().getFirst(), command.equals("coolers")));
                continue;
            }
            // Opened by drawStep, once the patient has arrived on this side.
            if (command.startsWith(DRAW) || command.startsWith(STRIKE)) continue;
            if (command.startsWith(TREAT)) {
                treat(server, command.split(" "));
                continue;
            }
            if (command.startsWith(REACT)) {
                server.execute(() -> Vitals.react(server.getPlayerList().getPlayers().getFirst(), command.substring(REACT.length())));
                continue;
            }
            // "peg left_shin 1" straps a prosthetic of that grade on.
            if (command.startsWith("peg ")) {
                String[] words = command.split(" ");
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var state = Injuries.copy(Injuries.of(p));
                    // Healed over, as it has to be.
                    state.replaceAll((key, value) -> key.endsWith(".lost") ? Vitals.GROWN_OVER : value);
                    state.keySet().removeIf(key -> key.endsWith(".bleed"));
                    state.put(words[1] + Prosthetics.KEY, Float.parseFloat(words[2]));
                    state.put(Prosthetics.ADAPT, 1f);
                    p.setData(Injuries.STATE, state);
                    Vitals.watch(p);
                });
                continue;
            }
            // "chair sit iron" seats the player, "chair push wood" hands them the handles with a husk in it.
            if (command.startsWith("chair ")) {
                String[] words = command.split(" ");
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var chair = Wheelchair.TYPE.create(p.serverLevel());
                    boolean push = words[1].equals("push");
                    var at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(push ? 0.95 : 0));
                    chair.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
                    var tag = chair.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    tag.putBoolean("Iron", words[2].equals("iron"));
                    chair.load(tag);
                    p.serverLevel().addFreshEntity(chair);
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    if (!push) p.startRiding(chair);
                    else {
                        var patient = EntityType.HUSK.create(p.serverLevel());
                        patient.moveTo(chair.position());
                        patient.setNoAi(true);
                        patient.setSilent(true);
                        p.serverLevel().addFreshEntity(patient);
                        patient.startRiding(chair);
                        chair.grab(p);
                    }
                });
                continue;
            }
            if (command.startsWith("gore ")) {
                ClientConfig.GORE.set(ClientConfig.Gore.valueOf(command.substring(5)));
                continue;
            }
            if (command.startsWith("manner ")) {
                server.execute(() -> Dying.forced = DeathPayload.Manner.valueOf(command.substring(7)));
                continue;
            }
            switch (command) {
                case "look" -> KeyMapping.click(WatchView.LOOK.getKey());
                case "down" -> player.setXRot(mc.options.getCameraType().isFirstPerson() ? 55 : 30);
                case "feet" -> player.setXRot(mc.options.getCameraType().isFirstPerson() ? 85 : -12);
                case "low" -> player.setXRot(mc.options.getCameraType().isFirstPerson() ? 5 : -28);
                case "forward" -> mc.options.keyUp.setDown(true);
                case "level" -> player.setXRot(0);
                case "narrow" -> {}
                case "up" -> player.setXRot(-40);
                case "sneak" -> mc.options.keyShift.setDown(true);
                // Water around, and along it as one swims.
                case "swim" -> {
                    server.execute(() -> {
                        var p = server.getPlayerList().getPlayers().getFirst();
                        server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(), "fill ~-3 ~ ~-2 ~3 ~3 ~12 minecraft:water");
                    });
                    mc.options.keyUp.setDown(true);
                    player.setSprinting(true);
                }
                case "walk", "run" -> {
                    mc.options.keyUp.setDown(true);
                    // Turns the body away from the camera a little.
                    mc.options.keyLeft.setDown(true);
                    player.setSprinting(command.equals("run"));
                }
                case "crowd" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    for (int i = 0; i < 100; i++) {
                        var kind = List.of("husk", "cow", "villager", "sheep").get(i % 4);
                        server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                                "summon %s ~%d ~ ~%d {Silent:1b,Tags:[\"c\"]}".formatted(kind, i % 10 * 2 - 9, 5 + i / 10 * 2));
                    }
                });
                case "wash" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var at = p.blockPosition().south();
                    p.serverLevel().setBlockAndUpdate(at, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    Clothes.wash(p, InteractionHand.MAIN_HAND, at);
                });
                case "sew" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STRING));
                    Clothes.sew(p, InteractionHand.MAIN_HAND);
                });
                // A villager asleep on an operating table that stands across the way ahead.
                case "patient", "patient piglin" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var foot = p.blockPosition().offset(0, 0, 1);
                    var table = OperatingTable.BLOCK.defaultBlockState().setValue(OperatingTable.FACING, net.minecraft.core.Direction.EAST);
                    p.serverLevel().setBlockAndUpdate(foot, table);
                    p.serverLevel().setBlockAndUpdate(foot.east(), table.setValue(OperatingTable.PART, BedPart.HEAD));
                    // A villager's arms are one piece across the chest; where a limb has to be seen, take someone with two.
                    var villager = (command.endsWith("piglin") ? EntityType.PIGLIN : EntityType.VILLAGER).create(p.serverLevel());
                    if (villager instanceof net.minecraft.world.entity.monster.piglin.Piglin piglin) piglin.setImmuneToZombification(true);
                    villager.moveTo(Vec3.atBottomCenterOf(foot).add(0.5, 0.82, 0), 90, 0);
                    villager.setNoAi(true);
                    villager.setSilent(true);
                    villager.addTag("d");
                    villager.setData(Injuries.STATE, new HashMap<>(Map.of("vital.out", 1000f)));
                    p.serverLevel().addFreshEntity(villager);
                });
                // Close up to the table, with the patient's left arm on this side.
                case "near" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    p.connection.teleport(p.getX(), p.getY(), p.blockPosition().getZ() + 0.7, p.getYRot(), p.getXRot());
                    for (var body : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> e.getTags().contains("d"))) {
                        // Their left side is turned to the player.
                        body.moveTo(body.getX(), body.getY(), body.getZ(), 90, 0);
                        body.setYBodyRot(90);
                    }
                });
                case "tip" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    for (var body : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> e.getTags().contains("d")))
                        Stuck.set(body, List.of(new Stuck(new ItemStack(Items.ARROW), "left_thigh", Vec3.ZERO, new Vec3(0, 0, 1), 0.3f, false, false)));
                });
                case "pick up" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6), Pieces::is).stream().min(Comparator.comparingDouble(p::distanceToSqr)).ifPresent(e -> Pieces.take(p, e));
                });
                case "throw" -> server.execute(() -> server.getPlayerList().getPlayers().getFirst().drop(true));
                case "close" -> mc.setScreen(null);
                // Gone without dying: a killed mob leaves its body to lie in the next scene.
                case "wipe" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var all = new ArrayList<net.minecraft.world.entity.Entity>();
                    p.serverLevel().getAllEntities().forEach(e -> { if (!(e instanceof net.minecraft.world.entity.player.Player)) all.add(e); });
                    all.forEach(net.minecraft.world.entity.Entity::discard);
                    Fallen.sweep(p.serverLevel());
                });
                case "respawn" -> { if (!mc.player.isAlive()) mc.player.respawn(); }
                case "stay" -> GhostView.stay();
                case "notes" -> mc.setScreen(new DeathView.Notes(mc.screen, DeathView.last));
                case "inventory" -> mc.setScreen(new InventoryScreen(player));
                case "snap", "pull" -> server.execute(() -> Actions.grab(server.getPlayerList().getPlayers().getFirst(), command.equals("snap")));
                case "bed" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var foot = p.blockPosition().offset(2, 0, 2);
                    var bed = Blocks.RED_BED.defaultBlockState();
                    p.serverLevel().setBlockAndUpdate(foot, bed);
                    p.serverLevel().setBlockAndUpdate(foot.north(), bed.setValue(BedBlock.PART, BedPart.HEAD));
                    p.startSleeping(foot.north());
                });
                case "old bandage" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var state = Injuries.copy(Injuries.of(p));
                    state.put("left_forearm.bandage", 0.4f);
                    p.setData(Injuries.STATE, state);
                });
                case "boxes", "boxes off" -> mc.getEntityRenderDispatcher().setRenderHitBoxes(command.equals("boxes"));
                case "armor" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                    var husk = EntityType.HUSK.create(p.serverLevel());
                    husk.moveTo(p.position().add(look.scale(3.2)).add(1.2, 0, 0), 205, 0);
                    husk.setNoAi(true);
                    p.serverLevel().addFreshEntity(husk);
                    var whole = Injuries.of(p);
                    // As if just come into the world, with everything on.
                    p.tickCount = 0;
                    for (var body : List.of(p, husk)) {
                        for (int i = 0; i < 4; i++) body.setItemSlot(Armor.SLOTS.get(i), new ItemStack(List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS).get(i)));
                        for (var kind : List.of(Injuries.Kind.CUT, Injuries.Kind.PROJECTILE, Injuries.Kind.BLUNT, Injuries.Kind.CUT, Injuries.Kind.BLUNT, Injuries.Kind.BLAST)) for (String region : List.of("head", "chest", "left_thigh", "right_shin", "right_upper_arm")) {
                            var result = Injuries.hit(body, new Injuries.Blow(kind, 3, region, null, null));
                            Armor.afterHit(body, p.damageSources().generic(), kind, result, 12);
                        }
                    }
                    p.setData(Injuries.STATE, whole);
                });
                case "back" -> mc.options.keyDown.setDown(true);
                case "carry", "toss" -> server.execute(() -> Carry.ask(server.getPlayerList().getPlayers().getFirst(), command.equals("toss")));
                case "tumble" -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    Fallen.tumble(p, DeathPayload.quiet(p, DeathPayload.Manner.TRIP).pushed(p.getLookAngle().scale(0.2), DeathPayload.NONE, p.position(), Vec3.ZERO, 0)
                            .acting(DeathPayload.Manner.TRIP, Orders.Act.GUARD, "", 0.8f, 1.5f));
                });
                case "lie" -> KeyMapping.click(Senses.LIE.getKey());
                case "rise" -> KeyMapping.click(Senses.LIE.getKey());
                // Not as a packet: those arrive after what comes next.
                default -> server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(), command);
                });
            }
        }
    }

    /** Loops show at once; only pictures wait until they are in full swing. */
    /** The stretcher, the medical bag, company and the gestures, for their pictures. */
    private static void medic(ServerPlayer p, String[] words) {
        var level = p.serverLevel();
        switch (words[0]) {
            case "react" -> Vitals.react(p, words[1]);
            case "bag" -> {
                var bag = new ItemStack(words[1].equals("cloth") ? Bags.CLOTH : words[1].equals("leather") ? Bags.LEATHER : Bags.PARAMEDIC);
                bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Things.BANDAGE, 8), new ItemStack(Things.TOURNIQUET),
                        new ItemStack(Things.SPLINT, 2), new ItemStack(Things.PAINKILLER, 4), new ItemStack(Things.TWEEZERS), new ItemStack(Things.STETHOSCOPE))));
                if (words.length > 2) {
                    p.setItemInHand(InteractionHand.MAIN_HAND, bag);
                    Bags.open(p, () -> p.getItemInHand(InteractionHand.MAIN_HAND), false);
                } else Bags.wear(p, bag);
            }
            case "stretcher" -> {
                var stretcher = Stretcher.TYPE.create(level);
                if (words[1].equals("lie")) {
                    var under = Vec3.atBottomCenterOf(p.blockPosition());
                    stretcher.moveTo(under.x, under.y, under.z, p.getYRot(), 0);
                    level.addFreshEntity(stretcher);
                    stretcher.lie(p);
                    return;
                }
                // Ahead and across the view.
                var at = Vec3.atBottomCenterOf(p.blockPosition()).add(0, 0, 2.8);
                stretcher.moveTo(at.x, at.y, at.z, 90, 0);
                var along = Conveyance.ahead(stretcher.getYRot());
                level.addFreshEntity(stretcher);
                var body = standIn(level, at.add(0, 0, 1.5), Map.of("vital.out", 1000f, "vital.anaesthesia", 1f));
                Carry.set(p, body, Carry.Mode.DRAG);
                stretcher.put(p);
                if (words[1].equals("carried")) {
                    stretcher.take(standIn(level, at.subtract(along.scale(1.3)), Map.of()), Stretcher.HEAD);
                    stretcher.take(standIn(level, at.add(along.scale(1.3)), Map.of()), Stretcher.FEET);
                }
            }
            default -> {
                var body = standIn(level, p.position().add(0, 0, 1.2), Map.of("vital.out", 1000f, "vital.anaesthesia", 1f));
                Company.hold(p, body);
                Fallen.mark(p, Company.KEEPING, 1);
            }
        }
    }

    private static Villager standIn(ServerLevel level, Vec3 at, Map<String, Float> state) {
        var villager = EntityType.VILLAGER.create(level);
        villager.moveTo(at.x, at.y, at.z, 90, 0);
        villager.setNoAi(true);
        villager.setSilent(true);
        villager.addTag("d");
        villager.setData(Injuries.STATE, new HashMap<>(state));
        level.addFreshEntity(villager);
        return villager;
    }

    private static final Set<String> LOOPS = Set.of("dizzy", "shiver_shock", "kneel", "breathless", "shiver_tired", "hold_wound", "eat_hurt", "drink_hurt", "lie_bed", "blind_eye", "collapse", "fever", "sick_belly", "poisoned", "hold_stuck", "drink_antidote", "treat_body", "treat_arm", "treat_other", "treat_leg");

    /** Ticks a patient has to lie still on the table before the saw is taken to them; the scene's own ticks include them. */
    private static int settle(Scene scene) {
        return (scene.name.startsWith("saw_") || scene.name.startsWith("work_")) && Arrays.asList(scene.commands).contains("near") ? 70 : 0;
    }

    /** Words of a film that go through the keys of the player, or that someone else does to them. */
    private static boolean hands(Minecraft mc, net.minecraft.server.MinecraftServer server, String word) {
        var keys = mc.options;
        switch (word) {
            case "aim" -> keys.keyUse.setDown(true);
            case "cancel" -> keys.keyUse.setDown(false);
            // Past the click itself: a film window has no mouse for vanilla to take one from.
            case "throw" -> {
                keys.keyAttack.setDown(true);
                HandsView.pressAttack(mc.player);
                keys.keyAttack.setDown(false);
            }
            case "use" -> net.minecraft.client.KeyMapping.click(keys.keyUse.getKey());
            case "hold" -> {
                keys.keyAttack.setDown(true);
                HandsView.pressAttack(mc.player);
            }
            case "off" -> {
                keys.keyAttack.setDown(false);
                keys.keyShift.setDown(false);
                keys.keyDown.setDown(false);
                keys.keyUp.setDown(false);
                keys.keyJump.setDown(false);
                keys.keyUse.setDown(false);
                keys.keyLeft.setDown(false);
                keys.keyRight.setDown(false);
            }
            case "walk" -> keys.keyDown.setDown(true);
            case "go" -> keys.keyUp.setDown(true);
            case "stance" -> FightingView.raised = true;
            case "look" -> mc.player.setXRot(65);
            case "sprint" -> {
                keys.keyUp.setDown(true);
                mc.player.setSprinting(true);
            }
            case "hop" -> {
                keys.keyJump.setDown(true);
                if (mc.getCameraEntity() != mc.player) mc.player.jumpFromGround();
            }
            case "sit" -> PacketDistributor.sendToServer(new Perch.Ask(Perch.ASK_SIT));
            case "stand" -> PacketDistributor.sendToServer(new Perch.Ask(Perch.ASK_STAND));
            // The jump key without the leap: sneaking at a drop it lets one down.
            case "lower" -> keys.keyJump.setDown(true);
            case "left" -> keys.keyLeft.setDown(true);
            case "right" -> keys.keyRight.setDown(true);
            case "prone" -> PacketDistributor.sendToServer(new Prone.Ask(0));
            case "rolls" -> {
                PacketDistributor.sendToServer(new Prone.Ask(1));
                mc.player.addDeltaMovement(net.minecraft.world.phys.Vec3.directionFromRotation(0, mc.player.getYRot() + 90).scale(0.25));
            }
            case "up2", "up5" -> server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                p.teleportTo(p.getX(), p.getY() + (word.equals("up2") ? 2 : 4.5), p.getZ());
            });
            case "stamp" -> PacketDistributor.sendToServer(new Grapple.Act(Grapple.STRUGGLE, Fighting.OVER));
            case "backbutt" -> PacketDistributor.sendToServer(new Grapple.Act(Grapple.STRUGGLE, Fighting.THRUST));
            case "sneak" -> keys.keyShift.setDown(true);
            case "butt" -> PacketDistributor.sendToServer(new Grapple.Act(Grapple.STRIKE, Fighting.OVER));
            case "g" -> PacketDistributor.sendToServer(new Grapple.Act(Grapple.GRAB, 0));
            // So that the scenes after do not start with tied hands.
            case "freeme" -> server.execute(() -> Grapple.freed(server.getPlayerList().getPlayers().getFirst()));
            case "tieme" -> server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                p.setData(Grapple.BOUND, new Grapple.Bound(0, "", new ItemStack(net.minecraft.world.item.Items.LEAD)));
                Grapple.settle(p);
            });
            case "lockme", "sqme", "drop", "yield", "tie", "bind", "weak", "roll", "ai" -> server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                for (var other : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(5), Mob::isAlive)) {
                    // From behind, which the one filmed cannot turn to.
                    if (word.equals("lockme")) {
                        other.moveTo(p.getX(), p.getY(), p.getZ() - 1, 0, 0);
                        other.yHeadRot = 0;
                        Grapple.grab(other, p);
                    }
                    if (word.equals("sqme")) Grapple.squeeze(other, true);
                    if (word.equals("bind")) {
                        other.setData(Grapple.BOUND, new Grapple.Bound(0, "", ItemStack.EMPTY));
                        Grapple.settle(other);
                    }
                    if (word.equals("roll")) Grapple.roll(p);
                    // Only one that may think follows a rope.
                    if (word.equals("ai")) other.setNoAi(false);
                    if (word.equals("drop")) Tumbles.fall(other, DeathPayload.Manner.LIMP, net.minecraft.world.phys.Vec3.ZERO, Orders.Act.GUARD, "");
                    if (word.equals("yield")) Grapple.giveUp(other);
                    if (word.equals("weak")) {
                        var state = Injuries.copy(Injuries.of(other));
                        // Harm to the whole body stays; the condition alone would be worked out again at once.
                        state.put("vital.trauma", 0.8f);
                        state.put("vital.hurt", 0.8f);
                        other.setData(Injuries.STATE, state);
                    }
                    // The right click itself would be picked from where the camera stands.
                    if (word.equals("tie")) Grapple.use(p, other, InteractionHand.MAIN_HAND);
                    break;
                }
            });
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Words of the villager films: "/cmd+with+spaces" for the server, and what commands cannot do to those tagged d. */
    private static boolean folk(net.minecraft.client.server.IntegratedServer server, String word) {
        if (!word.startsWith("/") && !List.of("goto", "idle", "work", "cheer", "sleep", "twin").contains(word)) return false;
        server.execute(() -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            if (word.startsWith("/")) {
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(), word.substring(1).replace('+', ' '));
                return;
            }
            var all = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(12), e -> e.getTags().contains("d"));
            for (var mob : all) {
                if (word.equals("goto")) mob.getNavigation().moveTo(mob.getX() - 8, mob.getY(), mob.getZ(), 0.5);
                else if (word.equals("sleep")) {
                    var foot = mob.blockPosition();
                    var bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.WEST);
                    p.serverLevel().setBlockAndUpdate(foot, bed);
                    p.serverLevel().setBlockAndUpdate(foot.west(), bed.setValue(BedBlock.PART, BedPart.HEAD));
                    mob.startSleeping(foot.west());
                } else if (word.equals("twin") && mob instanceof net.minecraft.world.entity.monster.ZombieVillager) {
                    all.stream().filter(v -> v instanceof Villager).findFirst().ifPresent(v -> {
                        mob.setData(FolkSync.SEED, FolkSync.seed(v));
                        Net.tell(mob, new FolkSync.Told(mob.getId(), FolkSync.seed(v), FolkSync.IDLE));
                    });
                } else if (!word.equals("twin")) Net.tell(mob, new FolkSync.Told(mob.getId(), 0, List.of("idle", "work", "cheer").indexOf(word)));
            }
        });
        return true;
    }

    private static int length(Scene scene) {
        return PAUSE + (POSES == null && LOOPS.contains(scene.name) ? 8 : scene.ticks) + (scene.name.equals("wake") ? 34 : POSES == null ? 4 : 6);
    }

    /** -Prhc.skin=true photographs the wounds instead of the states of the body, and -Prhc.only=a,b just these. */
    private static List<Scene> scenes() {
        var only = Set.of(System.getProperty("rhc.only", "").split(","));
        if (POSES != null && !only.contains("")) return Stream.of(SCENES, SKIN, LIMP, GoreScenes.ALL).flatMap(List::stream).filter(s -> only.contains(s.name)).toList();
        return POSES != null && Boolean.getBoolean("rhc.skin") ? SKIN : SCENES;
    }

    private static int sceneTicks() {
        return scenes().stream().mapToInt(DevChecks::length).sum();
    }

    private static int stains;
    private static boolean ragdolled, walked, kept, hopped, watched;

    /** The state of the body being played, and the tick it began. */
    private static int scene, sceneFrom;
    /** Scenes that are looked at to their end. */
    private static final Set<String> WHOLE = Set.of("watch_left_look", "arm_lost", "leg_lost", "hold_stuck", "faint", "wake",
            // Nothing interrupts it, so what follows would not get to play.
            "snap");

    /** Plays every scene, and checks that its animation really ran. */
    private static void life(Minecraft mc, int age) {
        var player = mc.player;
        if (sceneFrom == 0) sceneFrom = age;
        var scene = SCENES.get(DevChecks.scene);
        int n = age - sceneFrom;
        // Over when its time is up, or as soon as what it is for has been seen.
        double up = mc.gameRenderer.getMainCamera().getPosition().y - player.getY();
        // Pictures can lag behind the ticks, and the hand only moves in pictures.
        // The server may be slow to answer, too.
        boolean late = n < length(scene) + 60 && (scene.name.equals("hold_stuck") && !held || List.of(scene.commands).contains(REACT + scene.name) && !SHOWN.contains(scene.name));
        boolean over = !late && n >= length(scene) - 1 || (scene.name.equals("wake")
                ? n > PAUSE + 20 && (SHOWN.contains("wake") || SHOWN.contains("wake_front")) && Reactions.playing(player).isEmpty() && Ragdolls.of(player) == null && Math.abs(up - 1.62) < 0.05
                : !WHOLE.contains(scene.name) && n >= PAUSE + 5 && SHOWN.contains(scene.name));
        if (over) {
            DevChecks.scene++;
            sceneFrom = age + 1;
        }
        if (DevChecks.scene == SCENES.size()) {
            aidFrom = age + 1;
            END = aidFrom + AID + 25;
        }
        {
            play(mc, scene, n);
            SHOWN.add(Reactions.playing(player));
            SHOWN.add(Reactions.posture(player));
            double eyes = mc.gameRenderer.getMainCamera().getPosition().y - player.getY();
            if (scene.name.equals("faint") && n > PAUSE + 30 && n < PAUSE + 45) {
                lowest = Math.min(lowest, eyes);
                ragdolled |= Ragdolls.of(player) != null && player.getBbHeight() < 0.7f;
                // Nobody walks while unconscious, although the key is held.
                walked |= player.zza != 0;
                mc.options.keyUp.setDown(true);
            } else {
                mc.options.keyUp.setDown(false);
            }
            if (scene.name.equals("leg_lost") && over) hopped = Gait.of(player).way() == Gait.Way.HOP && player.getPose() != Pose.SWIMMING;
            if (scene.name.equals("faint") && n == PAUSE) from = player.position();
            if (scene.name.equals("arm_lost") && over) {
                kept = Injuries.of(player).containsKey("left_forearm.lost") && !Vitals.bleeding(player);
            }
            watched |= WatchView.shown;
            stains = Math.max(stains, Blood.STAINS.size());
            var moves = Motion.of(player);
            held |= scene.name.equals("hold_stuck") && moves != null && moves[20] > 0.3f;
            if (scene.name.equals("hold_stuck") && !held) arrowSeen = " (posture %s, playing %s, arrows %s, placed %s, grip %s, moves %s)".formatted(Reactions.posture(player), Reactions.playing(player), Stuck.of(player), Embedded.placed(player), Embedded.grip(player), moves == null ? "none" : moves[20]);
            if (scene.name.equals("wake") && over) {
                step("blood", stains > 3 && Engine.Part.BLOOD.ready(), "up to %d stains on the ground, %.0f us per tick".formatted(stains, Blood.micros));
                step("watch", watched, "looking at a smartwatch shows its face: " + watched);
                SHOWN.addAll(List.of("leg_lost", "blind_eye"));
                // A faint shows as Rust's ragdoll; the keyframes are only for a body without one, so just their file is looked for.
                if (ragdolled) SHOWN.addAll(List.of("faint", "collapse"));
                // Which one it is depends on how the body came to lie.
                if (SHOWN.contains("wake_front")) SHOWN.add("wake");
                var missing = new ArrayList<>(SCENES.stream().map(Scene::name).filter(s -> !SHOWN.contains(s)).toList());
                var noFile = Stream.of(Reactions.WORK.stream(), PARTS.stream().map(p -> "stuck_" + p), Stream.of("eat_charcoal", "faint")).flatMap(all -> all)
                        .filter(a -> PlayerAnimationRegistry.getAnimation(Injuries.id(a)) == null).toList();
                missing.addAll(noFile);
                step("motion", breath[1] - breath[0] > 0.01 && knee > 0.5 && dip > 0.3 && held,
                        "chest grew by %.1f %%, knee bent %.0f degrees while walking, body sank %.1f pixels on landing, hand on the arrow: %s%s; %.0f us per tick"
                                .formatted((breath[1] - breath[0]) * 100, Math.toDegrees(knee), dip, held, held ? "" : arrowSeen, Motion.micros));
                step("conditions", missing.isEmpty(), "%d body states each played their animation; missing %s".formatted(SCENES.size() - missing.size(), missing));
                step("lost limb", kept && hopped, "a severed forearm stays gone after the bleeding stops; hops on one leg: " + hopped);
                step("faint and wake", ragdolled && lowest < 0.8 && !walked
                        // Falling over alone moves a body by up to its own length.
                        && player.position().distanceTo(from) < 2.2 && Ragdolls.of(player) == null && Math.abs(eyes - 1.62) < 0.1,
                        "fell as a ragdoll: %s, eyes at %.2f blocks, walked: %s, ended %.2f blocks from where it began, stood up again with eyes at %.2f, ragdoll left: %s".formatted(ragdolled, lowest, walked, player.position().distanceTo(from), eyes, Ragdolls.of(player) != null));
                var truth = Injuries.of(mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst());
                var known = Injuries.of(player);
                var wrong = Stream.concat(truth.keySet().stream(), known.keySet().stream()).distinct()
                        .filter(k -> Math.abs(truth.getOrDefault(k, 0f) - known.getOrDefault(k, 0f)) > 0.03f + 0.03f * Math.abs(truth.getOrDefault(k, 0f))).toList();
                step("network", wrong.isEmpty() && !known.isEmpty(), "%d values arrived as changes only, %.1f KB for all scenes; wrong: %s"
                        .formatted(known.size(), Net.Traffic.BODIES.received.sum() / 1024.0, wrong));
                player.connection.sendCommand("bodysim heal");
                player.connection.sendCommand("bodysim status");
                player.connection.sendCommand("bodysim body");
            }
            return;
        }
    }

    private static boolean held;
    private static final float[] breath = {9, 0};
    private static float knee, dip;

    private static void photograph(Minecraft mc, String name) throws Exception {
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(TEST.resolveSibling(name + ".png"));
        }
    }

    /** Ticks 20-60 walk, 80-110 jump, then the panel, both engines and the command. */
    private static void test(Minecraft mc) throws Exception {
        var player = mc.player;
        var body = BodyBatch.CLIENT.read(player);
        var moves = Motion.of(player);
        if (moves != null && age > 20 && age < 112) {
            breath[0] = Math.min(breath[0], moves[0]);
            breath[1] = Math.max(breath[1], moves[0]);
            knee = Math.max(knee, moves[16]);
            dip = Math.max(dip, moves[24]);
        }
        if (body != null) peakSpeed = Math.max(peakSpeed, body.speed());
        // While the other engine and the presets are looked at, the keys get their turn.
        if (age >= 112 && age <= 170) hints(mc);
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
            // Holds the game up, which nothing measured here may notice.
            case 65 -> {
                if (Ragdolls.cards != null) RealHumanCraft.LOG.info("1000 ragdolls on the last card: {} ms", NativeEngine.graphicsSpeed(Ragdolls.cards.length - 1));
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
                step("engine", computes(), "Rust loaded and gives the expected numbers");
            }
            case 130 -> {
                player.connection.sendCommand("bodysim bench");
                player.connection.sendCommand("bodysim status");
            }
            case 140 -> ClientConfig.PRESET.set(ClientConfig.Preset.STRONG_PC);
            case 155 -> {
                step("presets", ClientConfig.ragdolls() == 150 && ClientConfig.VIDEO_MEMORY.get() == 4096,
                        "%s with %d MB: the strong preset gives %d ragdolls and %d MB".formatted(Hardware.RENDERER, Hardware.MEMORY, ClientConfig.ragdolls(), ClientConfig.VIDEO_MEMORY.get()));
                ClientConfig.PRESET.set(ClientConfig.Preset.LAPTOP_MEDIUM);
            }
            case 170 -> {
                kinds = BuiltInRegistries.ENTITY_TYPE.stream()
                        .filter(t -> t != EntityType.PLAYER && t != EntityType.ARMOR_STAND && t.create(mc.level) instanceof LivingEntity)
                        .map(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString()).toList();
                // Hostile leftovers would hit the player, and then nothing could be measured.
                player.connection.sendCommand("difficulty peaceful");
                step("command", BodyBatch.SERVER.count() >= 1,
                        "server batch holds %d bodies, %.1f us per tick".formatted(BodyBatch.SERVER.count(), BodyBatch.SERVER.micros()));
            }
            default -> {
                ownBody(mc);
                if (age > 80 && age < 110) top = Math.max(top, player.getY() - from.y);
                if (age < 171) return;
                // Creatures fall around the player while it is tested, to keep the whole check under 90 seconds.
                if (age < LIFE) ragdolls(mc, age - 171);
                if (lifeFrom == 0) {
                    wounds(mc, age - 171);
                    // After the blows, which would break a treatment off.
                    if (wound >= REACTIONS.size() + WOUND_CHECKS) {
                        if (screensFrom == 0) screensFrom = age;
                        bodyScreen(mc, age - screensFrom);
                    }
                    if (age >= LIFE - 1 && phase == 99) lifeFrom = age + 1;
                } else if (aidFrom == 0) {
                    life(mc, age);
                } else if (age < END - 25) {
                    firstAid(mc, age - aidFrom);
                } else if (cared < 99) {
                    care(mc);
                    END = age + 25;
                } else {
                    death(mc);
                }
            }
        }
    }

    /** Pictures compare only at one size. A window manager does as it likes with the window, so only what is drawn into is set. */
    private static void size(Minecraft mc, int width, int height) {
        var window = mc.getWindow();
        if (window.getWidth() == width && window.getHeight() == height) return;
        window.setWidth(width);
        window.setHeight(height);
        mc.resizeDisplay();
    }

    private static long frameStart, frameSum, frames;
    private static int fppDrawn, fppHands;

    /** Your body is drawn once from your own eyes and once from outside, with no hand of Minecraft's; runs beside the jump. */
    private static void ownBody(Minecraft mc) {
        // Turns of three ticks with the body and with Minecraft's hands, so that both see the same load; the first tick settles.
        int turn = age - 84;
        if (turn >= 0 && turn <= 18) {
            if (turn > 0 && turn % 3 == 0) {
                samples.get((turn / 3 - 1) % 2).add(frameSum / 1e6 / Math.max(1, frames));
                ClientConfig.FIRST_PERSON_BODY.set(turn / 3 % 2 == 0);
            }
            if (turn % 3 == 1) frameSum = frames = 0;
        }
        if (age == 86) {
            fppDrawn = OwnBody.drawn;
            fppHands = OwnBody.hands;
        }
        if (age == 102) {
            ClientConfig.FIRST_PERSON_BODY.set(true);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            fppDetail = "a frame %s ms with the body, %s ms with Minecraft's hands (median of %d each)".formatted(median(samples.get(0)), median(samples.get(1)), samples.get(0).size());
            RealHumanCraft.LOG.info("own body: {}; samples {}", fppDetail, samples);
        }
        if (age == 106) {
            step("own body", fppDrawn == 1 && fppHands == 0 && OwnBody.drawn == 1,
                    "drawn %d time(s) in first person and %d in third, %d arm(s) of Minecraft; %s".formatted(fppDrawn, OwnBody.drawn, fppHands, fppDetail));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    private static final List<List<Double>> samples = List.of(new ArrayList<>(), new ArrayList<>());

    private static String median(List<Double> of) {
        return BodySimCommand.num(of.stream().sorted().skip(of.size() / 2).findFirst().orElse(0.0));
    }

    private static String fppDetail = "";

    private static int phase, since, patient, frameSeen, closedFor;
    private static boolean frontRight, backRight, refused;

    /** The body screen: held open, pointed at from the front and the back, chosen from, tapped past, and your own. */
    private static void bodyScreen(Minecraft mc, int n) {
        var player = mc.player;
        var server = mc.getSingleplayerServer();
        if (n > 420 && phase < 99) {
            var p = mc.level.getEntity(patient) instanceof LivingEntity l ? l : null;
            step("body screen", false, "stuck in phase %d since %d, patient %s, player %s, hurt %d, busy %s, hand %s".formatted(phase, since, p == null ? null : Injuries.of(p), Injuries.of(player), player.hurtTime, Works.busy(player), player.getMainHandItem()));
            RealHumanCraftClient.panelOpen = true;
            mc.options.keyUse.setDown(false);
            if (mc.screen instanceof BodyScreen) mc.setScreen(null);
            server.execute(() -> {
                if (server.overworld().getEntity(patient) instanceof LivingEntity left) left.discard();
            });
            phase = 99;
        }
        java.util.function.Consumer<java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>> there = what -> server.execute(() -> what.accept(server.getPlayerList().getPlayers().getFirst()));
        var other = mc.level.getEntity(patient) instanceof LivingEntity l ? l : null;
        var screen = mc.screen instanceof BodyScreen open ? open : null;
        int waited = n - since, next = phase + 1;
        if (phase < 8) {
            player.setYRot(0);
            player.setXRot(24);
        }
        mc.getToasts().clear();
        // Ticks can outrun pictures, and what is looked at must have been drawn.
        boolean pictured = screen != null && screen.frames >= frameSeen + 2;
        try {
            switch (phase) {
                case 0 -> {
                    if (n < 2) return;
                    RealHumanCraftClient.panelOpen = false;
                    // Whatever the random blows before this did to the player, these hands must hold and work.
                    player.connection.sendCommand("bodysim heal");
                    there.accept(p -> {
                        var villager = EntityType.VILLAGER.create(p.serverLevel());
                        villager.moveTo(p.position().add(0, 0, 1.7), 180, 0);
                        villager.setNoAi(true);
                        villager.setSilent(true);
                        p.serverLevel().addFreshEntity(villager);
                        villager.setData(Injuries.STATE, new HashMap<>(Map.of("left_thigh.bleed", 0.3f, "left_thigh.cut", 0.6f, "left_forearm.bruise", 0.8f)));
                        Vitals.watch(villager);
                        Stuck.set(villager, List.of(new Stuck(new ItemStack(Items.ARROW), "chest", new Vec3(0.05, 1.2, 0.2), new Vec3(0, 0, -1), 0.12f, true, false)));
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.TOURNIQUET));
                        patient = villager.getId();
                    });
                }
                case 1 -> {
                    if (other == null || Vitals.get(other, "left_thigh.bleed") == 0 || mc.crosshairPickEntity != other || !player.getMainHandItem().is(Things.TOURNIQUET)) return;
                    mc.options.keyUse.setDown(true);
                }
                case 2 -> {
                    if (screen == null) return;
                    mc.options.keyUse.setDown(false);
                }
                case 3 -> {
                    if (!pictured) return;
                    var found = scan(screen, mc);
                    // Seen from the front, their left is on your right.
                    frontRight = found.containsKey("left_thigh") && found.containsKey("right_thigh") && found.get("left_thigh")[0] > found.get("right_thigh")[0];
                    var chest = found.get("chest");
                    if (chest != null) {
                        screen.mouseMoved(chest[1], chest[2]);
                        screen.mouseClicked(chest[1], chest[2], 0);
                        screen.mouseReleased(chest[1], chest[2], 0);
                        refused = mc.screen == screen && screen.focus != null && screen.focus.region().equals("chest") && screen.choices().stream().noneMatch(c -> c.region().equals("chest"));
                    }
                    var leg = found.get("left_thigh");
                    if (leg != null) screen.mouseMoved(leg[1], leg[2]);
                }
                case 4 -> {
                    if (!pictured) return;
                    photograph(mc, "screen_front");
                    screen.keyPressed(InputConstants.KEY_B, 0, 0);
                }
                case 5 -> {
                    if (!pictured) return;
                    var found = scan(screen, mc);
                    backRight = found.containsKey("left_thigh") && found.containsKey("right_thigh") && found.get("left_thigh")[0] < found.get("right_thigh")[0];
                    photograph(mc, "screen_back");
                    screen.keyPressed(InputConstants.KEY_B, 0, 0);
                }
                case 6 -> {
                    if (!pictured) return;
                    var leg = scan(screen, mc).get("left_thigh");
                    // The body is still turning back to the front, or an arm hangs before it.
                    if (leg == null) return;
                    screen.mouseClicked(leg[1], leg[2], 0);
                    screen.mouseReleased(leg[1], leg[2], 0);
                }
                case 7 -> {
                    // The tourniquet is turned by hand: the wheel, until the blood stops.
                    if (screen == null || screen.step == null || !screen.step.placed) return;
                    for (int i = 0; i < 4; i++) screen.mouseScrolled(0, 0, 0, 1);
                    next = 20;
                }
                case 20 -> {
                    if (!pictured) return;
                    photograph(mc, "step_tourniquet_bleeding");
                    for (int i = 0; i < 5; i++) screen.mouseScrolled(0, 0, 0, 1);
                    next = 21;
                }
                case 21 -> {
                    if (!pictured) return;
                    photograph(mc, "step_tourniquet");
                    screen.mouseClicked(screen.step.cx, screen.step.cy, 0);
                    next = 22;
                }
                case 22 -> {
                    // The step is over and the hands are still at it in the world; the rest of their time is not waited for.
                    if (mc.screen == null) {
                        if (++closedFor == 6) photograph(mc, "screen_treating");
                        if (closedFor >= 6) finishWork(server);
                    }
                    if (other == null || Vitals.get(other, "left_thigh.tourniquet") == 0) return;
                    next = 8;
                    step("body screen", frontRight && backRight && refused && mc.screen == null,
                            "held key opened it, their left thigh on the right from the front: %s, on the left from behind: %s, a tourniquet on the chest refused: %s, the chosen thigh was tied".formatted(frontRight, backRight, refused));
                    there.accept(p -> {
                        Actions.clear();
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BANDAGE));
                    });
                    Works.clear();
                }
                case 8 -> {
                    player.setYRot(0);
                    player.setXRot(24);
                    if (waited < 3 || !player.getMainHandItem().is(Things.BANDAGE) || mc.crosshairPickEntity != other) return;
                    mc.options.keyUse.setDown(true);
                }
                case 9 -> {
                    mc.options.keyUse.setDown(false);
                }
                case 10 -> {
                    if (!Works.busy(player) && waited < 30) return;
                    step("tap", Works.busy(player) && mc.screen == null, "a short press treated at once, without the screen: " + Works.busy(player));
                    there.accept(p -> Actions.clear());
                    Works.clear();
                    next = 30;
                }
                case 11 -> {
                    there.accept(p -> {
                        for (String region : List.of("chest", "right_thigh")) Injuries.hit(p, new Injuries.Blow(Injuries.Kind.CUT, 4, region, null, null));
                        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(), "bodysim embed arrow left_arm");
                        // As if just come into the world, with it on.
                        p.tickCount = 0;
                        p.setItemSlot(Armor.SLOTS.get(1), new ItemStack(Items.IRON_CHESTPLATE));
                    });
                }
                case 12 -> {
                    player.setXRot(-40);
                    if (waited < 3 || mc.crosshairPickEntity != null) return;
                    mc.options.keyUse.setDown(true);
                }
                case 13 -> {
                    if (screen == null) return;
                    mc.options.keyUse.setDown(false);
                }
                case 14 -> {
                    if (!pictured || waited < 4) return;
                    // The keyboard goes through the parts too, the most urgent first.
                    screen.keyPressed(InputConstants.KEY_TAB, 0, 0);
                    boolean tabbed = screen.focus != null && screen.focus.equals(screen.choices().getFirst());
                    step("body screen keys", tabbed, "Tab chose the most urgent part first: " + screen.focus);
                    var arm = scan(screen, mc).get("right_thigh");
                    if (arm != null) screen.mouseMoved(arm[1], arm[2]);
                }
                case 15 -> {
                    if (!pictured) return;
                    photograph(mc, "screen_self");
                    screen.keyPressed(InputConstants.KEY_B, 0, 0);
                    next = 19;
                }
                case 19 -> {
                    if (!pictured) return;
                    photograph(mc, "screen_self_back");
                    boolean dark = screen.behind("chest") && screen.choices().stream().noneMatch(c -> c.region().equals("chest"));
                    step("own back", dark, "looking at your own back with a bandage, the chest is dark: " + dark);
                    screen.keyPressed(InputConstants.KEY_B, 0, 0);
                    screen.keyPressed(InputConstants.KEY_H, 0, 0);
                    next = 16;
                }
                case 16 -> {
                    if (!pictured) return;
                    photograph(mc, "screen_self_bare");
                    // As on a small window: at this size the settings would not go past 2.
                    mc.getWindow().setGuiScale(4);
                    screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                }
                case 17 -> {
                    if (!pictured) return;
                    photograph(mc, "screen_scale4");
                    mc.resizeDisplay();
                    there.accept(p -> {
                        p.setItemSlot(Armor.SLOTS.get(1), ItemStack.EMPTY);
                        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    });
                }
                case 18 -> {
                    if (screen != null && waited < 20) return;
                    step("body screen closes", screen == null, "it went when the item left the hand: " + (screen == null));
                    if (screen != null) screen.onClose();
                    RealHumanCraftClient.panelOpen = true;
                    next = 99;
                }
                default -> {
                    if (phase < 30 || phase >= 99) return;
                    next = steps(mc, server, other, screen, pictured, waited);
                    // Still waiting.
                    if (next == phase) return;
                }
            }
        } catch (Exception e) {
            step("body screen", false, "phase " + phase + ": " + e);
            next = 99;
        }
        phase = next;
        since = n;
        frameSeen = screen == null ? 0 : screen.frames;
    }

    /** Lets the hands that are at work after a step finish at once. */
    private static void finishWork(MinecraftServer server) {
        server.execute(() -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            if (!Actions.waiting(p)) Actions.tick(server.getTickCount() + 1000);
        });
    }

    private static boolean bandaged, sewn, itemsKept = true;
    /** Phases 30 on: bandage and stitches by hand, the simple mode, and a look at every other step. Returns the next phase. */
    private static int steps(Minecraft mc, MinecraftServer server, LivingEntity other, BodyScreen screen, boolean pictured, int waited) throws Exception {
        var player = mc.player;
        var step = screen == null ? null : screen.step;
        boolean placed = step != null && step.placed;
        int at = phase - 30;
        // Three phases for each: the item in hand, the screen with the chosen place, the first input.
        var item = at < 5 ? Things.BANDAGE : at < 10 ? Things.SUTURE_KIT : at < 15 ? Things.SPLINT : List.of(Things.SPLINT, Things.ANTISEPTIC, Things.PAINKILLER, Things.FORCEPS).get((at - 15) / 5);
        String region = at < 15 ? "left_thigh" : List.of("right_shin", "chest", "left_upper_arm", "chest").get((at - 15) / 5);
        switch (at < 15 ? at % 5 : (at - 15) % 5) {
            case 0 -> {
                if (at == 10) ClientConfig.SIMPLE_STEPS.set(true);
                int id = patient;
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    Actions.clear();
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                    if ((at == 10 || at == 15) && p.serverLevel().getEntity(id) instanceof LivingEntity body) {
                        var state = Injuries.copy(Injuries.of(body));
                        // A splint on a whole bone comes off by itself.
                        state.putAll(at == 10 ? Map.of("left_thigh.bone", 0.8f) : Map.of("chest.cut", 0.6f, "right_shin.bone", 0.8f));
                        body.setData(Injuries.STATE, state);
                    }
                });
            }
            case 1 -> {
                if (other == null || waited < 2 || !player.getMainHandItem().is(item)) return phase;
                var open = new BodyScreen(other, InteractionHand.MAIN_HAND, player.getMainHandItem());
                mc.setScreen(open);
                var choice = open.choices().stream().filter(c -> c.region().equals(region)).findFirst();
                if (choice.isEmpty()) return phase;
                open.choose(choice.get());
            }
            case 2 -> {
                if (!placed) return phase;
                if (at < 5) {
                    screen.mouseClicked(step.cx + step.ring(), step.cy, 0);
                    circle(screen, 0, 3.2);
                } else if (at < 10) {
                    for (int i = 0; i < 3; i++) click(screen, step.ideal(i));
                } else if (at < 15) {
                    screen.mouseClicked(step.cx, step.cy, 0);
                } else if (at < 20) {
                    screen.mouseClicked(step.cx - 1, step.cy + step.h * 0.38f, 0);
                } else if (at < 25) {
                    screen.mouseClicked(step.cx - 11, step.cy - 14, 0);
                    for (int i = 0; i < 40; i++) screen.mouseMoved(step.cx - 17 + i % 9 * 4, step.cy - 28 + i / 9 * 10);
                } else {
                    screen.mouseClicked(step.cx + (at < 30 ? 2 : 0), step.cy, 0);
                }
            }
            case 3 -> {
                // The simple mode is photographed half full, the needle and the splint in the middle of the work.
                if (!pictured || at >= 10 && at < 15 && step.progress < 0.5f || at == 28 && waited < 15) return phase;
                photograph(mc, "step_" + (at < 5 ? "bandage" : at < 10 ? "suture" : at < 15 ? "simple" : List.of("splint", "antiseptic", "needle", "pull").get((at - 15) / 5)));
                if (at < 5) {
                    circle(screen, 3.2, 2);
                    screen.mouseReleased(step.cx + step.ring(), step.cy, 0);
                } else if (at < 10) {
                    for (int i = 3; i < 5; i++) click(screen, step.ideal(i));
                } else if (at >= 15) {
                    screen.keyPressed(InputConstants.KEY_ESCAPE, 0, 0);
                }
            }
            default -> {
                if (at < 15) {
                    if (mc.screen == null) finishWork(server);
                    boolean done = other != null && (at < 5 ? Vitals.get(other, "left_thigh.bandage") > 0.9f && Vitals.get(other, "left_thigh.tight") == 0
                            : at < 10 ? Marks.of(other).stream().anyMatch(m -> m.region().equals("left_thigh") && m.stitched()) && Vitals.get(other, "left_thigh.seam") == 0
                            : Vitals.get(other, "left_thigh.splint") == 1);
                    if (!done && waited < 100) return phase;
                    if (at < 5) bandaged = done;
                    else if (at < 10) sewn = done;
                    else {
                        ClientConfig.SIMPLE_STEPS.set(false);
                        step("steps by hand", bandaged && sewn && done,
                                "five rounds made a whole bandage: %s, five stitches along the cut held: %s, holding the button in the simple mode splinted: %s; %s, %s".formatted(bandaged, sewn, done, mc.screen, other == null ? "nobody" : other + " " + Injuries.of(other)));
                    }
                } else {
                    if (waited < 4) return phase;
                    server.execute(() -> {
                        var p = server.getPlayerList().getPlayers().getFirst();
                        itemsKept &= !Actions.busy(p) && p.getMainHandItem().is(item);
                    });
                    if (at == 34) {
                        step("steps broken off", itemsKept && mc.screen == null, "Escape in the splint, antiseptic, needle and arrow steps left the item in hand: " + itemsKept);
                        int id = patient;
                        server.execute(() -> {
                            if (server.overworld().getEntity(id) instanceof LivingEntity body) body.discard();
                        });
                        // The screen on yourself comes next, with a bandage in hand.
                        server.execute(() -> server.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BANDAGE)));
                        Works.clear();
                        return 11;
                    }
                }
            }
        }
        return phase + 1;
    }

    private static void circle(BodyScreen screen, double from, double rounds) {
        var step = screen.step;
        for (int i = 1; i <= rounds * 24; i++) {
            double a = (from + i / 24.0) * Math.PI * 2;
            screen.mouseDragged(step.cx + step.ring() * Math.cos(a), step.cy + step.ring() * Math.sin(a), 0, 0, 0);
        }
    }

    private static void click(BodyScreen screen, float[] at) {
        screen.mouseClicked(at[0], at[1], 0);
        screen.mouseReleased(at[0], at[1], 0);
    }

    /** For each region that the mouse can find: the middle of where, and one place nearest to it. */
    private static Map<String, float[]> scan(BodyScreen screen, Minecraft mc) {
        Map<String, List<int[]>> all = new HashMap<>();
        for (int x = 0; x < screen.width; x += 2) for (int y = 0; y < screen.height; y += 2) {
            String region = screen.pick(x, y);
            if (region != null) all.computeIfAbsent(region, r -> new ArrayList<>()).add(new int[] {x, y});
        }
        Map<String, float[]> found = new HashMap<>();
        all.forEach((region, places) -> {
            double x = places.stream().mapToInt(p -> p[0]).average().orElse(0), y = places.stream().mapToInt(p -> p[1]).average().orElse(0);
            var near = places.stream().min(Comparator.comparingDouble(p -> (p[0] - x) * (p[0] - x) + (p[1] - y) * (p[1] - y))).orElseThrow();
            found.put(region, new float[] {(float) x, near[0], near[1]});
        });
        return found;
    }

    private static final Map<String, long[]> USED_BEFORE = new HashMap<>();
    private static final List<String> HINTS_WRONG = new ArrayList<>(), KEYS_WRONG = new ArrayList<>();
    private static ClientConfig.Hinting hintsBefore;
    private static int ranBefore;
    private static net.minecraft.world.item.Item awaited;
    private static String arrowSeen = "";
    private static int late;

    /** The key hints follow what is held, worn and the matter, and one key does one thing at a time. */
    private static void hints(Minecraft mc) throws Exception {
        var player = mc.player;
        var server = mc.getSingleplayerServer();
        java.util.function.Consumer<java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>> there = what -> server.execute(() -> what.accept(server.getPlayerList().getPlayers().getFirst()));
        java.util.function.Consumer<net.minecraft.world.item.Item> hold = item -> {
            awaited = item;
            late = 0;
            there.accept(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)));
        };
        switch (age) {
            case 112 -> {
                // Reads the file of earlier sessions now, not in the middle of the check.
                Hints.faded("");
                hintsBefore = ClientConfig.HINTS.get();
                USED_BEFORE.putAll(Hints.USED);
                ClientConfig.HINTS.set(ClientConfig.Hinting.ALWAYS);
                hold.accept(Items.IRON_SWORD);
                // Whatever died at the start still lies about, and would be in reach.
                player.connection.sendCommand("bodysim corpses clear");
                var bad = Hints.read(Map.of(Injuries.id("a"), JsonParser.parseString("{\"hints\": [{\"items\": []}]}"),
                        Injuries.id("b"), JsonParser.parseString("[1]"),
                        Injuries.id("c"), JsonParser.parseString("{\"hints\": [{\"items\": [\"minecraft:stick\"], \"key\": \"key.use\", \"label\": \"read\"}]}")));
                var unknown = Hints.items.stream().filter(h -> Hints.mapping(h.key()) == null || !I18n.exists("realhumancraft.hint." + h.label())).toList();
                step("hint files", bad.size() == 1 && Hints.items.size() > 40 && unknown.isEmpty(),
                        "%d hints loaded, %d of 3 test files counted, unknown keys or labels: %s".formatted(Hints.items.size(), bad.size(), unknown));
            }
            case 118 -> {
                expect("strike", true);
                hold.accept(Items.WRITTEN_BOOK);
            }
            case 124 -> {
                expect("read", true);
                expect("strike", false);
            }
            case 132 -> {
                // Parts cut off in earlier checks may lie in the look, and picking them up comes first.
                there.accept(p -> p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), Pieces::is).forEach(Entity::discard));
                player.connection.sendCommand("bodysim hit left_forearm cut 5");
                hold.accept(Things.BANDAGE);
                there.accept(p -> Watches.put(p, HumanoidArm.LEFT, new ItemStack(Things.SMART)));
            }
            case 134 -> {
                // The cut can take a finger off, which then lies under the crosshair and picking it up comes first.
                there.accept(p -> p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), Pieces::is).forEach(Entity::discard));
            }
            case 139 -> {
                expect("treat_self", true);
                expect("watch", true);
                expect("read", false);
                if (Hints.linesDrawn == 0) HINTS_WRONG.add("nothing drawn");
                photograph(mc, "hints_bandage_watch");
                var old = Hints.USED.put("treat_self", new long[] {8, Hints.played});
                ClientConfig.HINTS.set(ClientConfig.Hinting.NEW_ONLY);
                expect("treat_self", false);
                if (old == null) Hints.USED.remove("treat_self");
                else Hints.USED.put("treat_self", old);
                ClientConfig.HINTS.set(ClientConfig.Hinting.OFF);
            }
            // A picture has been drawn since.
            case 142 -> {
                if (Hints.linesDrawn != 0 || !Hints.rows(mc).isEmpty()) HINTS_WRONG.add("shown although off");
                ClientConfig.HINTS.set(ClientConfig.Hinting.ALWAYS);
                // The preset has just written the file, which the game reads again.
                ClientConfig.SPEC.save();
                WatchView.LOOK.setKey(InputConstants.getKey("key.keyboard.k"));
                KeyMapping.resetMapping();
            }
            case 145 -> {
                var cap = Hints.rows(mc).stream().filter(r -> r.label().equals("watch")).map(r -> r.cap().getString()).findFirst().orElse("");
                if (!cap.equals("K")) HINTS_WRONG.add("rebound watch key shows " + cap);
                WatchView.LOOK.setKey(WatchView.LOOK.getDefaultKey());
                KeyMapping.resetMapping();
                player.connection.sendCommand("bodysim heal");
                // Something may have died in the sun since, and would be dragged first.
                player.connection.sendCommand("bodysim corpses clear");
                there.accept(p -> {
                    p.removeData(Watches.WORN);
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                });
                OnLens.splash(30, Splash.RED);
            }
            case 147 -> pressG();
            case 149 -> {
                ran("wipe", !OnLens.bloodied());
                player.connection.sendCommand("execute at @s run summon villager ^ ^ ^1.1 {NoAI:1b,Silent:1b,Tags:[\"h\"]}");
            }
            case 152 -> player.connection.sendCommand("damage @e[tag=h,limit=1] 1000 minecraft:generic");
            case 156 -> OnLens.splash(30, Splash.RED);
            case 157 -> {
                expect("drag", true);
                expect("wipe", false);
                pressG();
            }
            case 159 -> ran("drag", OnLens.bloodied());
            // The server has had time to answer.
            case 164 -> {
                if (Carry.by(player) == null) KEYS_WRONG.add("the server did not give the body");
                there.accept(p -> {
                    if (Carry.by(p) instanceof Carry.Hold h) Carry.set(p, h.body(), Carry.Mode.NONE);
                    var as = p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
                    for (String command : List.of("kill @e[tag=h]", "bodysim corpses clear", "bodysim embed arrow chest")) server.getCommands().performPrefixedCommand(as, command);
                });
            }
            case 168 -> {
                expect("pull", true);
                expect("snap", true);
                expect("wipe", false);
                pressG();
            }
            case 169 -> photograph(mc, "hints_arrow");
            case 170 -> {
                ran("pull", OnLens.bloodied());
                step("key hints", HINTS_WRONG.isEmpty(), "hints follow the items, the watch, a rebound key, the body and the settings; wrong: " + HINTS_WRONG);
                step("shared keys", KEYS_WRONG.isEmpty(), "G wiped, dragged and pulled, one thing per press; wrong: " + KEYS_WRONG);
                ClientConfig.HINTS.set(hintsBefore);
                ClientConfig.SPEC.save();
                Hints.USED.clear();
                Hints.USED.putAll(USED_BEFORE);
                OnLens.wipe(player);
                there.accept(p -> Actions.clear());
                Works.clear();
                player.connection.sendCommand("bodysim heal");
            }
            default -> {}
        }
    }

    private static void expect(String label, boolean shown) {
        // Asked now, not as kept for the picture, which may be some ticks old.
        var all = Hints.rows(Minecraft.getInstance()).stream().map(Hints.Row::label).toList();
        if (all.contains(label) != shown) HINTS_WRONG.add("tick %d: %s in %s".formatted(age, label, all));
    }

    private static void pressG() {
        ranBefore = Keys.ran;
        KeyMapping.click(Senses.GRAB.getKey());
    }

    private static void ran(String action, boolean after) {
        if (!Keys.last.equals(action) || Keys.ran != ranBefore + 1 || !after) KEYS_WRONG.add("%s: ran %s, %d actions, result %s".formatted(action, Keys.last, Keys.ran - ranBefore, after));
    }

    /** Ticks at which the scenes start, right after the ragdoll check, and at which the player dies. */
    /** Ticks for the pictures of what first aid leaves on a body, and of the work itself. */
    private static final int AID = 99;
    /** By this tick the ragdolls have been looked at. */
    private static final int LIFE = 171 + REACTIONS.size() * REACTION_TICKS + 80;
    /** When the body screen, the states of the body and the first aid begin, and when the player dies. */
    private static int screensFrom, lifeFrom, aidFrom, END = Integer.MAX_VALUE - 100;
    private static double worstMicros, serverTick, offView = 999;
    private static final Map<Ragdoll, Vec3> WAS = new HashMap<>();
    private static boolean cuda;
    private static final Set<Integer> USED = new HashSet<>();
    private static final Set<String> SEEN = new HashSet<>();

    /** Kills one of every creature and watches them all settle. */
    private static void ragdolls(Minecraft mc, int n) {
        var player = mc.player;
        if (n % EVERY == 0 && n / EVERY < kinds.size()) {
            int i = n / EVERY;
            // Small heaps in a few places, as after a fight.
            player.connection.sendCommand("execute positioned ~%d ~ ~%d run bodysim ragdoll %s".formatted((i % 7 - 3) * 3, i / 7 % 3 * -3, kinds.get(i)));
        }
        for (var r : Ragdolls.ALL) {
            String kind = BuiltInRegistries.ENTITY_TYPE.getKey(r.entity.getType()).toString();
            if (SEEN.add(kind)) RealHumanCraft.LOG.info("Ragdoll {}: {} bodies", kind, r.bodies());
            // The floor is at the feet; no body centre may end up under it.
            if (r.age > 40 && r.lowest() < -0.1 - (r.origin.y - Math.floor(r.origin.y))) TROUBLE.add(kind + " sank to " + r.lowest());
        }
        worstMicros = Math.max(worstMicros, Ragdolls.micros);
        // All of them must lie there in the end, however busy this computer is with other things.
        DeviceConfig.ADAPTIVE.set(age >= LIFE - 1);
        // A third of the creatures on the CPU, then on all graphics cards at once, then on the slowest.
        var modes = List.of(ClientConfig.Compute.CPU, ClientConfig.Compute.SPLIT, ClientConfig.Compute.INTEGRATED_GPU);
        if (age < LIFE - 1) ClientConfig.COMPUTE.set(modes.get(Math.min(2, n * 3 / (kinds.size() * EVERY))));
        // While both cards work, an NVIDIA card goes through CUDA.
        boolean forced = ClientConfig.COMPUTE.get() == ClientConfig.Compute.SPLIT;
        ClientConfig.CUDA.set(forced ? ClientConfig.Cuda.ALWAYS : ClientConfig.Cuda.AUTO);
        ClientConfig.CUDA_FROM.set(forced ? 1 : 50);
        cuda |= Ragdolls.loads.stream().anyMatch(Ragdolls.Load::cuda);
        for (int i = 0; i < 8; i++) if ((Ragdolls.used >> i & 1) != 0) USED.add(i);
        if (Ragdolls.used == 0) USED.add(-1);
        if (age == LIFE - 21) for (var r : Ragdolls.ALL) WAS.put(r, r.position());
        if (age == LIFE - 1) {
            var missing = new ArrayList<>(kinds);
            missing.removeAll(SEEN);
            // Only those that have had five seconds to come to rest can be asked whether they have.
            var settled = Ragdolls.ALL.stream().filter(r -> r.age > 100).toList();
            long asleep = settled.stream().filter(r -> r.asleep).count();
            // Some take longer to be switched off, but nothing that fell seconds ago may still be seen moving.
            var fresh = Ragdolls.ALL.stream().filter(r -> r.age <= 100).map(Ragdoll::position).toList();
            // Neither may a heap, unless something fell on it since.
            Ragdolls.ALL.stream().filter(r -> r.age > 100 && fresh.stream().noneMatch(p -> p.distanceTo(r.position()) < 3) && WAS.containsKey(r) && WAS.get(r).distanceTo(r.position()) > 0.3)
                    .forEach(r -> TROUBLE.add(r.entity.getType().toShortString() + " moved %.2f blocks in the last second".formatted(WAS.get(r).distanceTo(r.position()))));
            var trouble = TROUBLE.stream().distinct().limit(5).toList();
            serverTick = mc.getSingleplayerServer().getAverageTickTimeNanos() / 1e6;
            step("ragdolls", missing.isEmpty() && trouble.isEmpty() && asleep > settled.size() / 2,
                    "%d of %d creatures fell as ragdolls, %d of the last %d older than 5 s lie still, at most %.2f ms per tick, server tick %.1f ms; missing %s, trouble %s"
                            .formatted(SEEN.size(), kinds.size(), asleep, settled.size(), worstMicros / 1000, serverTick, missing, trouble));
            step("graphics cards", USED.contains(-1) && USED.size() == 1 + Ragdolls.cards.length,
                    "ran on the CPU and on %d of %d cards: %s; through CUDA: %s".formatted(USED.size() - 1, Ragdolls.cards.length, String.join(", ", Ragdolls.cards), cuda));
            ClientConfig.COMPUTE.set(ClientConfig.Compute.AUTO);
            player.connection.sendCommand("bodysim gpu");
            player.connection.sendCommand("difficulty easy");
        }
    }

    private static final Actions.Kind[] AIDS = {Actions.Kind.TOURNIQUET, Actions.Kind.SPLINT, Actions.Kind.ANTISEPTIC, Actions.Kind.SUTURE, Actions.Kind.CAST, Actions.Kind.UNTIE};
    /** When in each work its picture is taken, and on which place. */
    private static final float[] AID_AT = {0.72f, 0.75f, 0.5f, 0.6f, 0.4f, 0.75f};
    private static final String[] AID_ON = {"left_forearm", "left_forearm", "chest", "chest", "left_forearm", "left_thigh"};
    private static int aidSince = -1, aidPatient;
    private static boolean aidShown = true;

    /** A player, a husk and a villager with everything on them; then the player at each of the four works. */
    private static void firstAid(Minecraft mc, int n) throws Exception {
        var player = mc.player;
        var server = mc.getSingleplayerServer();
        mc.getToasts().clear();
        mc.gui.getChat().clearMessages(true);
        if (n == 0) {
            RealHumanCraftClient.panelOpen = false;
            // All in one go on the server: sent as chat commands, the clearing may come after the bodies.
            List<String> commands = new ArrayList<>();
            mc.options.hideGui = true;
            commands.add("bodysim heal");
            commands.add("kill @e[type=!player]");
            commands.add("bodysim corpses clear");
            // The bed and the walls of earlier scenes would be in the picture.
            commands.add("fill ~-6 ~ ~-6 ~6 ~3 ~6 minecraft:air");
            // The items in frames over the heads and floating like dropped ones, in the hands and in the hotbar.
            commands.add("fill ~-2 ~2 ~-2 ~2 ~2 ~-2 minecraft:smooth_quartz");
            var items = List.of(Things.TOURNIQUET, Things.SPLINT, Things.ANTISEPTIC, Things.SUTURE_KIT);
            for (int k = 0; k < items.size(); k++) {
                var item = "{id:\"%s\",count:1}".formatted(BuiltInRegistries.ITEM.getKey(items.get(k)));
                commands.add("summon item_frame ~%s ~2 ~-1 {Facing:3b,Tags:[\"aid\"],Item:%s}".formatted(k < 2 ? k - 2 : k - 1, item));
                commands.add("summon item ~%s ~2.9 ~-1 {NoGravity:1b,PickupDelay:32767s,Tags:[\"aid\"],Item:%s}".formatted(k * 0.7 - 1.05, item));
                commands.add("item replace entity @s hotbar.%d with %s".formatted(5 + k, BuiltInRegistries.ITEM.getKey(items.get(k))));
            }
            server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                for (String c : commands) server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c);
                Actions.clear();
                p.getInventory().selected = 0;
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.SPLINT));
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Things.TOURNIQUET));
                for (var slot : Armor.SLOTS) p.setItemSlot(slot, ItemStack.EMPTY);
                // Removing it would not reach the client.
                if (p.hasData(Watches.WORN)) p.setData(Watches.WORN, new Watches(ItemStack.EMPTY, ItemStack.EMPTY));
                p.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
                List<LivingEntity> bodies = new ArrayList<>(List.of(p));
                for (var type : List.of(EntityType.HUSK, EntityType.VILLAGER)) {
                    var mob = (net.minecraft.world.entity.Mob) type.create(p.serverLevel());
                    mob.moveTo(p.position().add(type == EntityType.HUSK ? 1.15 : -1.15, 0, 0), 0, 0);
                    mob.setYBodyRot(0);
                    mob.setYHeadRot(0);
                    mob.setNoAi(true);
                    mob.setSilent(true);
                    mob.addTag("aid");
                    p.serverLevel().addFreshEntity(mob);
                    bodies.add(mob);
                }
                for (var body : bodies) {
                    // No blows: a reaction to one would twist the pose in the pictures.
                    var state = Injuries.copy(Injuries.of(body));
                    state.putAll(Map.of("left_upper_arm.tourniquet", 0.01f, "right_thigh.tourniquet", 0.01f, "right_forearm.splint", 1f, "left_shin.splint", 1f, "left_forearm.bandage", 1f, "left_forearm.tight", 1f, "chest.iodine", 1f, "right_forearm.bone", 0.6f, "left_shin.bone", 0.6f));
                    state.putAll(Map.of("right_shin.cast", 1f, "right_shin.bone", 0.6f, "right_upper_arm.cast", 0.5f, "right_upper_arm.bone", 0.6f));
                    for (String region : List.of("chest", "left_forearm", "left_thigh", "right_shin")) {
                        // As small as stitching leaves it: a wider one tears them open at once.
                        state.put(region + ".cut", 0.25f);
                        Marks.stitch(body, region, state);
                    }
                    body.setData(Injuries.STATE, state);
                    Vitals.watch(body);
                }
            });
            return;
        }
        if (aidSince < 0) {
            var mobs = java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
                    .filter(e -> e instanceof LivingEntity l && l != player && Marks.of(l).stream().anyMatch(Marks.Mark::stitched)).count();
            if (mobs < 2 || Marks.of(player).stream().noneMatch(Marks.Mark::stitched) || Vitals.get(player, "left_shin.splint") == 0) {
                if (n == 60) {
                    RealHumanCraft.LOG.warn("The first aid scene still waits: {} stitched mobs, player {}, {}", mobs, Marks.of(player), Injuries.of(player));
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof LivingEntity l) RealHumanCraft.LOG.warn("  {} at {}: {}", l.getType(), l.position(), Marks.of(l).size());
                    server.execute(() -> {
                        for (var l : server.getPlayerList().getPlayers().getFirst().serverLevel().getAllEntities()) {
                            if (l instanceof LivingEntity b) RealHumanCraft.LOG.warn("  server: {} at {}: {} {}", b.getType(), b.position(), Marks.of(b), Injuries.of(b));
                        }
                    });
                }
                return;
            }
            aidSince = n;
            END += n;
            for (var e : mc.level.entitiesForRendering()) if (e.getType() == EntityType.HUSK) aidPatient = e.getId();
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        int at = n - aidSince;
        // The same body in the body screen.
        if (at >= 12 && at < 15) {
            // The screen closes unless its item is held; only this side has to know.
            if (at == 12) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.TOURNIQUET));
                mc.setScreen(new BodyScreen(player, InteractionHand.MAIN_HAND, player.getMainHandItem()));
            }
            if (at == 14) {
                aidShown &= mc.screen instanceof BodyScreen;
                photograph(mc, "aid_screen");
                mc.setScreen(null);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            return;
        }
        if (at < 12) {
            player.setYRot(0);
            player.setXRot(8);
            mc.options.fov().set(at < 6 ? 45 : 30);
            if (at == 5) {
                photograph(mc, "aid_body");
                // What is held would hide the forearms in the close pictures.
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayers().getFirst();
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                });
            }
            if (at == 9) {
                photograph(mc, "aid_close");
                ClientConfig.DEPTH.set(false);
            }
            if (at == 11) {
                photograph(mc, "aid_painted");
                ClientConfig.DEPTH.set(true);
            }
            return;
        }
        int step = 12, i = (at - 15) / step, within = (at - 15) % step;
        if (i >= AIDS.length) {
            if (i == AIDS.length && within == 0) {
                step("first aid", aidShown, "a tourniquet, splint, casts and stitches on a player, a husk and a villager, and all six works drawn: " + aidShown);
                Works.clear();
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.fov().set(70);
                mc.options.hideGui = false;
                player.setXRot(0);
                player.connection.sendCommand("kill @e[tag=aid]");
                player.connection.sendCommand("fill ~-2 ~2 ~-2 ~2 ~2 ~-2 minecraft:air");
                player.connection.sendCommand("clear @s");
                player.connection.sendCommand("bodysim heal");
                RealHumanCraftClient.panelOpen = true;
            }
            return;
        }
        var kind = AIDS[i];
        // The first two on your own leg, the others on a patient in front.
        boolean own = i < 2;
        var name = "aid_work_" + kind.name().toLowerCase(java.util.Locale.ROOT);
        if (within == 0) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                for (var e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), e -> e.getTags().contains("aid"))) {
                    if (e.getId() != aidPatient) e.discard();
                    // Out of the way until it is the patient.
                    else if (own) e.moveTo(p.getX(), p.getY(), p.getZ() - 5, 0, 0);
                    else {
                        e.moveTo(p.getX(), p.getY(), p.getZ() + 1.1, 180, 0);
                        e.setYBodyRot(180);
                        e.setData(Injuries.STATE, new HashMap<>(Map.of("chest.cut", 0.5f, "chest.iodine", 1f)));
                    }
                }
                // What was on before would be in the way of the view.
                p.setData(Injuries.STATE, new HashMap<>());
                p.removeData(Marks.MARKS);
            });
            Works.clear();
            Works.show(new Actions.Working(player.getId(), own ? player.getId() : aidPatient, kind, AID_ON[i], kind.ticks, false, 0), AID_AT[i] - 8f / kind.ticks);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        player.setYRot(0);
        player.setXRot(35);
        // A hidden interface hides your own hands too.
        mc.options.hideGui = false;
        mc.options.fov().set(70);
        if (within == 8) {
            aidShown &= Works.busy(player);
            photograph(mc, name + "_fpp");
            if (own) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        if (within > 8 && own) {
            // From in front and above, so that the legs are in the picture.
            player.setXRot(-35);
            mc.options.fov().set(48);
        }
        if (within == 11 && own) photograph(mc, name + "_tpp");
    }

    private static int cared, caredSince;

    /** A patient again: lit under the crosshair, struggling, a joint put back, a pulse felt and a mark set. */
    private static void care(Minecraft mc) throws Exception {
        var player = mc.player;
        var server = mc.getSingleplayerServer();
        mc.getToasts().clear();
        mc.gui.getChat().clearMessages(true);
        if (caredSince == 0) caredSince = age;
        int waited = age - caredSince, next = cared + 1;
        boolean late = waited > 60;
        var other = mc.level.getEntity(patient) instanceof LivingEntity l ? l : null;
        var screen = mc.screen instanceof BodyScreen open ? open : null;
        java.util.function.Consumer<java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>> there = what -> server.execute(() -> what.accept(server.getPlayerList().getPlayers().getFirst()));
        boolean pictured = screen != null && screen.frames >= frameSeen + 2;
        if (cared < 2) {
            player.setYRot(0);
            player.setXRot(24);
        }
        try {
            // Never longer than this in one phase, whatever it waits for.
            if (waited > 100) throw new IllegalStateException("stuck in phase " + cared + " with screen " + mc.screen + ", dislocated " + (other == null ? null : Vitals.get(other, "left_forearm.dislocated")));
            switch (cared) {
                case 0 -> {
                    // What the last check cleared away by chat has to be gone first.
                    if (!late && !player.getInventory().getItem(5).isEmpty()) return;
                    RealHumanCraftClient.panelOpen = false;
                    there.accept(p -> {
                        // Nobody who still lies there from the check before can treat anyone.
                        p.setData(Injuries.STATE, new HashMap<>());
                        // Bodies left over from before would be in the picture.
                        server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "bodysim corpses clear");
                        var villager = EntityType.VILLAGER.create(p.serverLevel());
                        // Away from the bodies of the check before, which would lie in the picture.
                        p.teleportTo(p.getX() + 12, p.getY(), p.getZ());
                        villager.moveTo(p.position().add(0, 0, 1.7), 180, 0);
                        villager.setYBodyRot(180);
                        villager.setYHeadRot(180);
                        villager.setNoAi(true);
                        villager.setSilent(true);
                        p.serverLevel().addFreshEntity(villager);
                        Map<String, Float> cuts = new HashMap<>();
                        for (String region : Anatomy.of(villager).regions()) cuts.put(region + ".cut", 0.4f);
                        villager.setData(Injuries.STATE, cuts);
                        Vitals.watch(villager);
                        p.getInventory().selected = 0;
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BANDAGE));
                        patient = villager.getId();
                    });
                }
                case 1 -> {
                    if (!late && (other == null || Highlight.region == null || !player.getMainHandItem().is(Things.BANDAGE) || waited < 8)) return;
                    if (late) RealHumanCraft.LOG.warn("The highlight never came: player at {} pitch {} pose {} down {} holds {}, patient {} at {} state {}, screen {}, busy {}", player.position(), player.getXRot(),
                            player.getPose(), Vitals.down(player), player.getMainHandItem(), other, other == null ? null : other.position(), other == null ? null : Injuries.of(other), mc.screen, Works.busy(player));
                    photograph(mc, "care_highlight");
                    step("highlight", Highlight.region != null, "with a bandage in hand the part under the crosshair lights up: " + Highlight.region);
                    mc.setScreen(new BodyScreen(other, InteractionHand.MAIN_HAND, player.getMainHandItem()));
                }
                case 2 -> {
                    if (!late && !pictured) return;
                    screen.choose(screen.choices().getFirst());
                }
                case 3 -> {
                    if (!late && (screen == null || screen.step == null || !screen.step.placed || waited < 6)) return;
                    there.accept(p -> Care.struggle((LivingEntity) p.serverLevel().getEntity(patient), false));
                }
                case 4 -> {
                    if (!late && (!Struggling.of(other) || waited < 4)) return;
                    photograph(mc, "care_struggle");
                    step("struggle", Struggling.of(other) && screen != null && screen.step != null, "the patient jerks under the hand: " + Struggling.of(other));
                    mc.setScreen(null);
                    there.accept(p -> {
                        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        var villager = (LivingEntity) p.serverLevel().getEntity(patient);
                        villager.setData(Injuries.STATE, new HashMap<>(Map.of("left_forearm.dislocated", 1f, "vital.pulse", 120f, "vital.pressure", 93f)));
                        Vitals.watch(villager);
                    });
                }
                case 5, 7 -> {
                    if (!late && (!player.getMainHandItem().isEmpty() || Vitals.get(other, "left_forearm.dislocated") == 0 || Works.busy(player) || waited < 4)) return;
                    mc.setScreen(new BodyScreen(other, InteractionHand.MAIN_HAND, player.getMainHandItem()));
                }
                case 6 -> {
                    if (!late && (screen == null || screen.step == null && !pictured)) return;
                    if (screen.step == null) {
                        screen.choose(screen.choices().getFirst());
                        return;
                    }
                    if (!late && (!screen.step.placed || waited < 12)) return;
                    photograph(mc, "care_joint");
                    mc.setScreen(null);
                }
                case 8 -> {
                    if (!late && !pictured) return;
                    screen.choose(screen.choices().stream().filter(c -> c.region().equals("neck")).findFirst().orElseThrow());
                }
                case 9 -> {
                    if (!late && (screen == null || screen.felt == null || waited < 8)) return;
                    photograph(mc, "care_pulse");
                    step("pulse", screen.felt != null && screen.felt.rate() > 0, "felt at the neck: " + screen.felt);
                    screen.write();
                    screen.note.setValue("Cek lagi nanti");
                    frameSeen = screen.frames;
                }
                case 10 -> {
                    if (!late && !pictured) return;
                    photograph(mc, "care_note");
                    screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
                }
                case 11 -> {
                    if (!late && (Care.flags(other).isEmpty() || waited < 6)) return;
                    photograph(mc, "care_mark");
                    step("region mark", !Care.flags(other).isEmpty(), "the mark came back from the server: " + Care.flags(other));
                    mc.setScreen(null);
                    there.accept(p -> p.serverLevel().getEntity(patient).discard());
                    next = 99;
                }
                default -> {}
            }
        } catch (RuntimeException e) {
            RealHumanCraft.LOG.error("The care check stopped in phase {}", cared, e);
            mc.setScreen(null);
            next = 99;
        }
        if (screen != mc.screen && mc.screen instanceof BodyScreen opened) frameSeen = opened.frames;
        caredSince = age;
        cared = next;
        if (next == 99) {
            // Death measures how the head turns from here.
            player.setXRot(0);
            RealHumanCraftClient.panelOpen = true;
        }
        RealHumanCraft.LOG.info("Care check goes on to {} at {}", next, age);
    }

    private static int sank, rests;
    private static final Vector2f seen = new Vector2f();

    /** The player dies too, and comes back. */
    private static void death(Minecraft mc) throws Exception {
        var player = mc.player;
        // A twisted neck springs back in the first tick of death, which is right but not what is measured.
        if (age == END - 20) {
            player.setYRot(player.yBodyRot);
            // The bed of an earlier scene would catch the body halfway.
            player.connection.sendCommand("fill ~-4 ~ ~-4 ~4 ~2 ~4 minecraft:air");
        }
        if (age == END) {
            from = mc.gameRenderer.getMainCamera().getPosition();
            player.connection.sendCommand("damage @s 1000 minecraft:generic");
        }
        var own = Ragdolls.of(player);
        if (own == null && Vitals.falling(player)) {
            sank++;
            float[] sway = Motion.sway(player, 1);
            seen.set((float) -Math.toDegrees(sway[0]), (float) Math.toDegrees(sway[1]));
        }
        if (own != null && own.age <= 1) {
            // Right after death the head must still look where the player looked, the right way up.
            var angles = new Vector3f();
            own.headView(0, angles);
            // As a model turns: around x first, then around z, then the whole body.
            float rad = (float) (Math.PI / 180);
            var expected = new Quaternionf().rotateY((180 - player.getYRot()) * rad).rotateZ(-seen.x * rad).rotateX(-seen.y * rad);
            double same = Math.abs(expected.dot(Ragdoll.turn(angles)));
            offView = (float) Math.toDegrees(2 * Math.acos(Math.min(1, same)));
        }
        if (rests == 0 && (own != null && own.age >= 25 || age == END + 80)) {
            rests = age;
            double fell = from.y - mc.gameRenderer.getMainCamera().getPosition().y;
            step("own death", own != null && fell > 0.8 && offView < 15 && sank < 50,
                    "knees gave way for %d ticks, then the view fell %.2f blocks with the head and started %.1f degrees off".formatted(sank, fell, offView));
            player.respawn();
        }
        if (rests > 0 && (age == rests + 20 || age >= rests + 6 && mc.player.isAlive() && Injuries.describe(Injuries.of(mc.player)).isEmpty())) {
            step("respawn", mc.player.isAlive() && Injuries.describe(Injuries.of(mc.player)).isEmpty(), "wounds after respawning: " + Injuries.describe(Injuries.of(mc.player)).size());
            finish(mc);
        }
    }

    /** Every check there is: one that was never reached has not passed. */
    private static final List<String> ALL = List.of("move", "act", "hud", "engine", "hint files", "presets", "key hints",
            "shared keys", "command", "reactions", "burns", "heal", "layers", "feelings", "performance",
            "panel pages", "skin and arrows", "body screen", "tap", "steps by hand", "steps broken off", "ragdolls", "graphics cards",
            "body screen keys", "own back", "body screen closes", "blood", "watch", "motion", "conditions", "lost limb",
            "faint and wake", "network", "own body", "first aid", "highlight", "struggle", "pulse", "region mark", "own death", "respawn");

    private static void finish(Minecraft mc) throws Exception {
        var told = new java.util.HashSet<String>();
        STEPS.forEach(s -> told.add(s.getAsJsonObject().get("step").getAsString()));
        ALL.stream().filter(n -> !told.contains(n)).forEach(n -> step(n, false, "never got that far"));
        var result = new JsonObject();
        result.addProperty("version", 1);
        result.add("steps", STEPS);
        Files.createDirectories(TEST.getParent());
        Files.writeString(TEST, new GsonBuilder().setPrettyPrinting().create().toJson(result));
        finished = true;
        mc.stop();
    }

    /** One body with numbers worked out by hand: mass w*w*h*108, speed 20 ticks a second. */
    static boolean computes() {
        ByteBuffer in = Engine.buffer(Engine.INPUT), out = Engine.buffer(Engine.OUTPUT);
        in.asFloatBuffer().put(new float[] {0.6f, 1.8f, 0.1f, 0, 0});
        if (!Engine.step(in, out, 1)) return false;
        boolean right = Math.abs(out.getFloat(0) - 69.984f) < 0.001f && Math.abs(out.getFloat(4) - 2) < 0.001f && Math.abs(out.getFloat(8) - 139.968f) < 0.002f;
        // A buffer that is too small must be refused, not written past.
        return right && NativeEngine.step(in, Engine.buffer(1), 1) < 0;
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
