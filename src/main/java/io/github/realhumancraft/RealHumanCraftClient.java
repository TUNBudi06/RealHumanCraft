package io.github.realhumancraft;

import static net.minecraft.commands.Commands.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ArrowLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.level.LevelEvent;

@Mod(value = RealHumanCraft.ID, dist = Dist.CLIENT)
public final class RealHumanCraftClient {
    static final KeyMapping PANEL = new Keys.Shared("panel", KeyPlan.key("panel"));
    static boolean panelOpen;
    /** The second page: what everything costs. */
    static boolean costsShown;
    /** Lines drawn in the last frame; the self-test reads it. */
    static int linesDrawn;

    public RealHumanCraftClient(IEventBus modBus, ModContainer mod) {
        mod.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        mod.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        Ragdolls.findCards();
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(PANEL);
            e.register(PickView.KEY);
            e.register(Senses.LIE);
            e.register(Senses.PRONE);
            e.register(Senses.GRAB);
            e.register(Senses.CARRY);
            e.register(WatchView.LOOK);
            e.register(OnLens.WIPE);
            e.register(FightingView.STANCE);
            e.register(FightingView.GUARD);
            ScreenKeys.register(e);
        });
        modBus.addListener((ModConfigEvent.Loading e) -> noteConfig(e.getConfig()));
        modBus.addListener((ModConfigEvent.Reloading e) -> noteConfig(e.getConfig()));
        modBus.addListener(RealHumanCraftClient::addLayers);
        modBus.addListener(Works::models);
        // Villagers as people; the setting is read again whenever resources are reloaded.
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(EntityType.VILLAGER, x -> ClientConfig.FOLK.get() ? new Folk.Renderer<>(x) : new net.minecraft.client.renderer.entity.VillagerRenderer(x));
            e.registerEntityRenderer(EntityType.WANDERING_TRADER, x -> ClientConfig.FOLK.get() ? new Folk.Renderer<>(x) : new net.minecraft.client.renderer.entity.WanderingTraderRenderer(x));
            e.registerEntityRenderer(EntityType.ZOMBIE_VILLAGER, x -> ClientConfig.FOLK.get() ? new Folk.Renderer<>(x) : new net.minecraft.client.renderer.entity.ZombieVillagerRenderer(x));
        });
        // A mod that draws dropped items its own way keeps them.
        if (!net.neoforged.fml.ModList.get().isLoaded("itemphysic") && !net.neoforged.fml.ModList.get().isLoaded("itemphysiclite")) {
            modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(net.minecraft.world.entity.EntityType.ITEM, LyingItems::new));
        }
        ItemPack.register(modBus);
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(new Hints.Loader()));
        NeoForge.EVENT_BUS.addListener((InputEvent.InteractionKeyMappingTriggered e) -> Hints.pressed(e.getKeyMapping()));
        // The wheel first: while it is open the mouse buttons are its own.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, GrabWheel::click);
        NeoForge.EVENT_BUS.addListener(GrabWheel::turn);
        NeoForge.EVENT_BUS.addListener(GhostView::fog);
        NeoForge.EVENT_BUS.addListener(PickView::drawPanel);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PickView::pressPanel);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PickView::releasePanel);
        NeoForge.EVENT_BUS.addListener(PickView::scrollPanel);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, GrabWheel::scroll);
        NeoForge.EVENT_BUS.addListener(GrabWheel::screen);
        NeoForge.EVENT_BUS.addListener(HandsView::use);
        // Being held still is not running slowly: the view does not close in on it.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ComputeFovModifierEvent e) -> {
            if (Posture.move(e.getPlayer()) >= Posture.CLINCH) e.setNewFovModifier(1);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, FightingView::click);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(Thrown.TYPE, HandsView.Flying::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(Things.REMAINS, PieceView.Renderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(Wheelchair.TYPE, WheelchairView.Renderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(Stretcher.TYPE, StretcherView::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(Lodged.TYPE, LodgedView::new));
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new PieceView.Item(), Things.SEVERED));
        modBus.addListener((RegisterGuiLayersEvent e) -> {
            e.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, Injuries.id("senses"), (g, delta) -> Senses.draw(g, delta.getGameTimeDeltaPartialTick(false)));
            e.registerAbove(VanillaGuiLayers.PLAYER_HEALTH, Injuries.id("feelings"), (g, delta) -> Feelings.draw(g, delta.getGameTimeDeltaPartialTick(false)));
            e.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, Injuries.id("lens"), (g, delta) -> OnLens.draw(g));
            e.registerAboveAll(Injuries.id("ghost"), (g, delta) -> GhostView.draw(g));
            e.registerAboveAll(Injuries.id("watch"), (g, delta) -> WatchView.draw(g, delta.getGameTimeDeltaPartialTick(false)));
            e.registerAboveAll(Injuries.id("hints"), (g, delta) -> Hints.draw(g));
            e.registerAboveAll(Injuries.id("wheel"), (g, delta) -> GrabWheel.draw(g));
            e.registerAboveAll(Injuries.id("panel"), RealHumanCraftClient::drawPanel);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener(PerchView::input);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> PerchView.tick(net.minecraft.client.Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> Night.tick(net.minecraft.client.Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener(Night::fog);
        NeoForge.EVENT_BUS.addListener(Night::fogColour);
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (e.getName().equals(VanillaGuiLayers.PLAYER_HEALTH)) e.setCanceled(true);
            // Nor does anyone see what a mount has left.
            else if (e.getName().equals(VanillaGuiLayers.VEHICLE_HEALTH) && Minecraft.getInstance().player.getVehicle() instanceof LivingEntity mount && Health.decides(mount)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
                Motion.picture(e.getPartialTick().getGameTimeDeltaPartialTick(false));
                OwnBody.picture();
            }
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                Motion.drawingWorld = false;
                Cost.Side.CLIENT.pictures++;
            }
            // After every model has been drawn, or something drawn later would cover it.
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
                Highlight.draw(Minecraft.getInstance(), e.getPoseStack(), e.getCamera().getPosition(), e.getPartialTick().getGameTimeDeltaPartialTick(false));
            }
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
                RealHumanCraft.timed(Cost.DRAW_BLOOD, () -> Blood.draw(Minecraft.getInstance(), e.getPoseStack(), e.getCamera(), partial));
                GhostView.drawWorld(Minecraft.getInstance(), e.getPoseStack(), e.getCamera().getPosition(), partial);
                HandsView.draw(Minecraft.getInstance(), e.getPoseStack(), e.getCamera().getPosition(), partial);
                HitboxView.draw(Minecraft.getInstance(), e.getPoseStack(), e.getCamera().getPosition(), partial);
                RealHumanCraft.timed(Cost.DRAW_RAGDOLLS, () -> Ragdolls.draw(Minecraft.getInstance(), e.getCamera(), e.getFrustum(), partial));
            }
        });
        NeoForge.EVENT_BUS.addListener((RenderNameTagEvent e) -> {
            if (PartPoser.drawingRagdoll() || BodyScreen.drawing) {
                e.setCanRender(TriState.FALSE);
                return;
            }
            // A villager one knows, nearby, is called by name.
            var name = FolkSync.NAMES.get(e.getEntity().getId());
            var me = Minecraft.getInstance().player;
            if (name != null && e.getEntity() instanceof net.minecraft.world.entity.npc.AbstractVillager v && !v.hasCustomName() && v.isAlive() && me != null && v.distanceToSqr(me) < 64) {
                e.setContent(net.minecraft.network.chat.Component.literal(name));
                e.setCanRender(TriState.TRUE);
            }
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (!e.getLevel().isClientSide()) return;
            Ragdolls.clear();
            Hints.clear();
            Carry.clear(true);
            Works.clear();
            BodyScreen.clear();
            GhostView.clear();
            FightingView.clear();
            HandsView.clear();
            Blood.clear();
            Folk.clear();
            FolkSync.NAMES.clear();
            Cost.Side.CLIENT.reset();
        });
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent e) -> e.getDispatcher().register(literal("bodysim")
                .then(literal("device").executes(c -> device(c.getSource()))
                        .then(literal("test").executes(c -> {
                            c.getSource().sendSystemMessage(text("device.testing"));
                            Device.measure(() -> device(c.getSource()));
                            return 1;
                        })))
                .then(literal("gpu").executes(c -> listCards(c.getSource()))
                        .then(literal("bench").executes(c -> bench(c.getSource()))))));
        Reactions.register();
        NeoForge.EVENT_BUS.addListener(DeathView::onOpen);
        NeoForge.EVENT_BUS.addListener(Senses::onHand);
        // Only hands that nothing cancelled get here: with an empty hand or a map Minecraft draws an arm with it.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (net.neoforged.neoforge.client.event.RenderHandEvent e) -> {
            // A fighting arm is drawn with the model, weapon and all.
            if (OwnBody.shown() && FightingView.holds(Minecraft.getInstance().player)) e.setCanceled(true);
            else if (!OwnBody.on() || e.getItemStack().isEmpty() || e.getItemStack().getItem() instanceof net.minecraft.world.item.MapItem) OwnBody.hand();
        });
        NeoForge.EVENT_BUS.addListener(Senses::onMove);
        NeoForge.EVENT_BUS.addListener(Senses::onUse);
        // After Senses, which stops what a hurt body can't do.
        NeoForge.EVENT_BUS.addListener(BodyScreen::onUse);
        NeoForge.EVENT_BUS.addListener(BodyScreen::onPlayer);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderLivingEvent.Pre<?, ?> e) -> Struggling.before(e));
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?> e) -> Struggling.after(e));
        NeoForge.EVENT_BUS.addListener(WatchView::onRender);
        
        NeoForge.EVENT_BUS.addListener(WatchView::onClick);
        NeoForge.EVENT_BUS.addListener(BagView::onRender);
        NeoForge.EVENT_BUS.addListener(BagView::onClick);
        DevChecks.start();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (var model : e.getSkins()) {
            if (!(e.getSkin(model) instanceof PlayerRenderer renderer)) continue;
            // Minecraft's own arrows sit in random places.
            renderer.layers.removeIf(l -> l instanceof ArrowLayer);
            // Right on the skin, under armour and everything else.
            ((List) renderer.layers).addFirst(new Skin.Layer<>(renderer));
            renderer.addLayer(new Embedded.Layer<>(renderer));
            renderer.addLayer(new Stumps<>(renderer));
            renderer.addLayer(new Battered<>(renderer));
            renderer.addLayer(new Wounds3d<>(renderer));
            renderer.addLayer(new WatchView.Layer(renderer));
            renderer.addLayer(new BagView(renderer));
            renderer.addLayer(new Works.Layer(renderer));
            renderer.addLayer(new RopeView<>(renderer));
        }
        for (var type : e.getEntityTypes()) {
            if (((EntityRenderer) e.getRenderer((EntityType) type)) instanceof LivingEntityRenderer renderer) {
                // Wounds are painted on a villager's skin as on a player's.
                if (renderer instanceof Folk.Renderer) ((List) renderer.layers).addFirst(new Skin.Layer<>(renderer));
                renderer.addLayer(new Embedded.Layer(renderer));
                renderer.addLayer(new Stumps(renderer));
                if (renderer.getModel() instanceof HumanoidModel || renderer.getModel() instanceof net.minecraft.client.model.IllagerModel) renderer.addLayer(new RopeView(renderer));
                if (renderer.getModel() instanceof HumanoidModel) {
                    renderer.addLayer(new ZombieLook(renderer));
                    renderer.addLayer(new Battered(renderer));
                    renderer.addLayer(new Wounds3d(renderer));
                }
            }
        }
    }

    private static void tick() {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (mc.getOverlay() == null) Device.ready();
        BodyBatch.CLIENT.begin();
        if (level == null) return;
        RealHumanCraft.timed(Cost.SEEN, () -> {
            BodyBatch.CLIENT.add(level.entitiesForRendering());
            BodyBatch.CLIENT.run();
        });
        ClientConfig.followPreset();
        if (mc.isPaused()) return;
        RealHumanCraft.timed(Cost.RAGDOLLS, () -> Ragdolls.tick(mc));
        Engine.report(line -> Minecraft.getInstance().player.displayClientMessage(line, false));
        Works.tick(Minecraft.getInstance());
        Reactions.tick(Minecraft.getInstance());
        RealHumanCraft.timed(Cost.MOTION, () -> Motion.tick(mc));
        Keys.tick(mc);
        GrabWheel.tick(mc);
        UvLightView.tick(mc);
        FightingView.tick(mc);
        HandsView.tick(mc);
        BodyScreen.hold(mc);
        Hints.tick(mc);
        Senses.tick(Minecraft.getInstance());
        GhostView.tick(mc);
        Feelings.tick(Minecraft.getInstance());
        OnLens.tick(mc);
        Flies.tick(mc);
        WatchView.tick(Minecraft.getInstance());
        Embedded.tick(Minecraft.getInstance());
        RealHumanCraft.timed(Cost.SKIN, () -> Skin.tick(mc));
        RealHumanCraft.timed(Cost.BLOOD, () -> Blood.tick(mc));
        Cost.Side.CLIENT.tick(ClientConfig.FPS.get(), limiter(mc), mc.getFrameTimeNs() / 1e6, 0, 0);
    }

    private static void noteConfig(ModConfig config) {
        if (config.getSpec() != ClientConfig.SPEC) return;
        var text = new StringBuilder("compute " + ClientConfig.COMPUTE.get() + ", no CPU fallback " + ClientConfig.NO_CPU_FALLBACK.get()
                + ", CUDA " + ClientConfig.CUDA.get() + ", video memory " + ClientConfig.VIDEO_MEMORY.get() + " MB, preset " + ClientConfig.PRESET.get());
        for (var system : Cost.values()) if (system.gpu) text.append(", ").append(system.name().toLowerCase(Locale.ROOT)).append(' ').append(ClientConfig.compute(system));
        PerfLog.config("client", text.toString());
    }

    /** Your body, then what everything costs, then nothing. */
    static void turnPage() {
        boolean second = panelOpen && !costsShown;
        panelOpen = !panelOpen || second;
        costsShown = second;
    }

    /** Pictures per second the settings hold the game at, or 0. */
    private static int limiter(Minecraft mc) {
        int limit = mc.options.framerateLimit().get(), screen = mc.options.enableVsync().get() ? mc.getWindow().getRefreshRate() : 0;
        if (limit >= Options.UNLIMITED_FRAMERATE_CUTOFF) limit = 0;
        return limit == 0 || screen == 0 ? Math.max(limit, screen) : Math.min(limit, screen);
    }

    private static int device(CommandSourceStack source) {
        Device.lines().forEach(source::sendSystemMessage);
        Device.measured().forEach(source::sendSystemMessage);
        return 1;
    }

    /** What every system costs. The server's part only shows in a world of your own; elsewhere the server has a command for it. */
    private static List<Component> costs(Minecraft mc) {
        List<Component> lines = new ArrayList<>();
        lines.add(text("costs.title"));
        lines.add(text("costs.client", mc.getFps(), ClientConfig.FPS.get(), BodySimCommand.num(mc.getFrameTimeNs() / 1e6), Cost.detail(Cost.Side.CLIENT.level)));
        for (var c : Cost.values()) if (c.side == Cost.Side.CLIENT) lines.add(c.line());
        if (mc.getSingleplayerServer() != null) lines.addAll(BodySimCommand.costs(mc.getSingleplayerServer()));
        lines.addAll(Device.lines());
        for (int i = 0; Ragdolls.cards != null && i < Ragdolls.cards.length; i++) lines.add(cardLine(i));
        if (Hardware.wrongCard()) lines.add(text("gpu.wrong"));
        return lines;
    }

    private static int listCards(CommandSourceStack source) {
        String[] cards = Ragdolls.cards;
        source.sendSystemMessage(text("gpu.mode", ClientConfig.COMPUTE.get().getTranslatedName(), workers()));
        for (int i = 0; cards != null && i < cards.length; i++) {
            source.sendSystemMessage(cardLine(i));
        }
        return cards == null ? 0 : cards.length;
    }

    /** Runs beside the game, because it takes a few seconds. */
    private static int bench(CommandSourceStack source) {
        source.sendSystemMessage(text("gpu.benching"));
        var run = new Thread(() -> {
            var out = Engine.buffer(256);
            int written = NativeEngine.ragdollBench(out, 256);
            int cards = Ragdolls.cards == null ? 0 : Ragdolls.cards.length;
            Minecraft.getInstance().execute(() -> {
                for (int i = 0; i < written; i += 6 + 2 * cards) {
                    var line = text("gpu.bench", (int) out.getFloat(i * 4), BodySimCommand.num(out.getFloat(i * 4 + 4)));
                    for (int c = 0; c < cards; c++) {
                        int at = (i + 2 + 2 * c) * 4;
                        line.append(text("gpu.benchCard", cardName(c), BodySimCommand.num(out.getFloat(at)), BodySimCommand.num(out.getFloat(at + 4))));
                    }
                    int all = (i + 2 + 2 * cards) * 4;
                    if (cards > 1) line.append(text("gpu.benchCard", text("gpu.together"), BodySimCommand.num(out.getFloat(all)), BodySimCommand.num(out.getFloat(all + 4))));
                    // Only where the driver has CUDA.
                    if (!Float.isNaN(out.getFloat(all + 8))) line.append(text("gpu.benchCard", "CUDA", BodySimCommand.num(out.getFloat(all + 8)), BodySimCommand.num(out.getFloat(all + 12))));
                    source.sendSystemMessage(line);
                }
            });
        }, "rhc-bench");
        run.setDaemon(true);
        run.start();
        return 1;
    }

    /** Everything that computed ragdolls in the last tick. */
    private static String workers() {
        var names = IntStream.range(0, Ragdolls.cards == null ? 0 : Ragdolls.cards.length).filter(i -> (Ragdolls.used >> i & 1) != 0).mapToObj(RealHumanCraftClient::cardName).toList();
        return names.isEmpty() ? "CPU" : String.join(" + ", names);
    }

    private static Component cardLine(int card) {
        var line = text(Ragdolls.cards[card].startsWith("i") ? "gpu.integrated" : "gpu.discrete", cardName(card));
        if (card == Hardware.drawing()) line.append(text("gpu.draws"));
        if (card >= Ragdolls.loads.size()) return line;
        var load = Ragdolls.loads.get(card);
        if (!Float.isNaN(load.heat())) line.append(text("gpu.heat", Math.round(load.heat())));
        if (!Float.isNaN(load.others())) line.append(text("gpu.others", Math.round(load.others() * 100)));
        if (load.state() < 2) return line.append(text("gpu.idle"));
        if (load.state() > 2) return line.append(text("gpu.failed"));
        if (load.cuda()) line.append(" (CUDA)");
        return line.append(text("gpu.load", Math.round(load.share() * 100), BodySimCommand.num(load.millis()), Math.round(load.busy() * 100), BodySimCommand.num(load.megabytes())));
    }

    private static String cardName(int card) {
        String[] cards = Ragdolls.cards;
        return card < 0 || cards == null || card >= cards.length ? "CPU" : cards[card].substring(1);
    }

    private static void drawPanel(GuiGraphics g, DeltaTracker delta) {
        linesDrawn = 0;
        var mc = Minecraft.getInstance();
        if (!panelOpen || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;

        var lines = costsShown ? costs(mc) : body(mc);
        var rows = lines.stream().flatMap(line -> mc.font.split(line, g.guiWidth() - 16).stream()).toList();
        int width = rows.stream().mapToInt(mc.font::width).max().orElse(0);
        // Small windows get smaller letters rather than half a list.
        float fit = Math.min(1, g.guiHeight() / (14f + rows.size() * 11));
        g.pose().pushPose();
        g.pose().scale(fit, fit, 1);
        g.fill(4, 4, 12 + width, 10 + rows.size() * 11, 0xA0000000);
        for (var line : rows) g.drawString(mc.font, line, 8, 8 + linesDrawn++ * 11, 0xFFFFFFFF);
        g.pose().popPose();
    }

    private static List<Component> body(Minecraft mc) {
        List<Component> lines = new ArrayList<>();
        lines.add(text("panel.title"));
        lines.add(text("status.engine", BodySimCommand.engineName(), NativeEngine.PLATFORM));
        lines.add(text("status.batch", BodyBatch.CLIENT.count(), BodySimCommand.num(BodyBatch.CLIENT.micros())));
        var body = BodyBatch.CLIENT.read(mc.player);
        if (body != null) {
            lines.add(text("panel.body", BodySimCommand.num(body.mass()), BodySimCommand.num(body.speed()),
                    BodySimCommand.num(body.momentum())));
        }

        lines.add(text("panel.ragdolls", Ragdolls.ALL.size(), BodySimCommand.num(Ragdolls.micros / 1000), workers()));
        for (int i = 0; Ragdolls.cards != null && i < Ragdolls.cards.length; i++) {
            lines.add(cardLine(i));
        }

        lines.add(text("panel.net", BodySimCommand.num(Arrays.stream(Net.Traffic.values()).mapToDouble(t -> t.in).sum() / 1024)));

        lines.add(text("feel"));
        lines.addAll(Feelings.lines(mc.player));
        lines.addAll(Exam.lines(mc.player));
        return lines;
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("realhumancraft." + key, args);
    }
}
