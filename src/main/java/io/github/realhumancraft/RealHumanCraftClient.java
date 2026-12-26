package io.github.realhumancraft;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = RealHumanCraft.ID, dist = Dist.CLIENT)
public final class RealHumanCraftClient {
    private static final KeyMapping PANEL =
            new KeyMapping("key.realhumancraft.panel", InputConstants.KEY_F7, "key.categories.realhumancraft");
    static boolean panelOpen;
    /** Lines drawn in the last frame; the self-test reads it. */
    static int linesDrawn;

    public RealHumanCraftClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(PANEL));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(RealHumanCraft.ID, "panel"), RealHumanCraftClient::drawPanel));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        DevChecks.start();
    }

    private static void tick() {
        while (PANEL.consumeClick()) panelOpen = !panelOpen;
        var level = Minecraft.getInstance().level;
        BodyBatch.CLIENT.begin();
        if (level == null) return;
        BodyBatch.CLIENT.add(level.entitiesForRendering());
        BodyBatch.CLIENT.run();
    }

    private static void drawPanel(GuiGraphics g, DeltaTracker delta) {
        linesDrawn = 0;
        var mc = Minecraft.getInstance();
        if (!panelOpen || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;

        List<Component> lines = new ArrayList<>();
        lines.add(text("panel.title"));
        lines.add(text("status.engine", BodySimCommand.engineName(), NativeEngine.PLATFORM));
        if (!Engine.error().isEmpty()) lines.add(text("status.error", Engine.error()));
        lines.add(text("status.batch", BodyBatch.CLIENT.count(), BodySimCommand.num(BodyBatch.CLIENT.micros())));
        var body = BodyBatch.CLIENT.read(mc.player);
        if (body != null) {
            lines.add(text("panel.body", BodySimCommand.num(body.mass()), BodySimCommand.num(body.speed()),
                    BodySimCommand.num(body.momentum())));
        }

        int width = lines.stream().mapToInt(mc.font::width).max().orElse(0);
        g.fill(4, 4, 12 + width, 10 + lines.size() * 11, 0xA0000000);
        for (Component line : lines) g.drawString(mc.font, line, 8, 8 + linesDrawn++ * 11, 0xFFFFFFFF);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("realhumancraft." + key, args);
    }
}
