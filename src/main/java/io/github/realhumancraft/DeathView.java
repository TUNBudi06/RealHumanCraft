package io.github.realhumancraft;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Minecraft's death screen with what really killed you, notes on how it came to that, and the choice to stay as a ghost. */
final class DeathView extends DeathScreen {
    /** About your last death; the server sends it just before Minecraft shows the screen. */
    static Journal.Report last;

    private DeathView(DeathScreen usual) {
        super(usual.causeOfDeath, usual.hardcore);
    }

    static void receive(Journal.Report report) {
        if (report.death()) {
            last = report;
            // Minecraft may already have opened the screen by itself.
            if (Minecraft.getInstance().screen instanceof DeathView open) open.rebuildWidgets();
        } else Minecraft.getInstance().setScreen(new Notes(null, report));
    }

    static void onOpen(ScreenEvent.Opening e) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var next = e.getNewScreen();
        boolean plain = next instanceof DeathScreen && !(next instanceof DeathView);
        if (!GhostView.floats()) {
            if (plain) e.setNewScreen(new DeathView((DeathScreen) next));
        } else if (plain) e.setNewScreen(null);
        // A ghost touches nothing. Leaving goes over the death screen, which also offers to respawn.
        else if (next instanceof PauseScreen) e.setNewScreen(new DeathView(new DeathScreen(null, mc.level.getLevelData().isHardcore())));
        else if (next instanceof AbstractContainerScreen) e.setCanceled(true);
    }

    @Override
    protected void init() {
        super.init();
        if (last == null) return;
        int top = height / 4 + 120;
        boolean may = GhostView.secondsLeft() > 0;
        var notes = Button.builder(Component.translatable("realhumancraft.notes"), b -> minecraft.setScreen(new Notes(this, last)));
        addRenderableWidget(may ? notes.bounds(width / 2 + 2, top, 98, 20).build() : notes.bounds(width / 2 - 100, top, 200, 20).build());
        if (may) addRenderableWidget(Button.builder(Component.translatable("realhumancraft.ghost.stay"), b -> GhostView.stay()).bounds(width / 2 - 100, top, 98, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (last != null) g.drawCenteredString(font, last.title(), width / 2, 114, 0xFFE0B070);
    }

    @Override
    public void tick() {
        super.tick();
        // Someone brought you back.
        if (minecraft.player.isAlive()) minecraft.setScreen(null);
    }

    /** A list to read: the notes about your death, or what an examination found. */
    static final class Notes extends Screen {
        private static final int LINE = 11, TOP = 34;
        private final Screen before;
        private final Journal.Report report;
        private List<FormattedCharSequence> rows = List.of();
        private int scrolled;

        Notes(Screen before, Journal.Report report) {
            super(before == null ? report.title() : Component.translatable("realhumancraft.notes"));
            this.before = before;
            this.report = report;
        }

        @Override
        protected void init() {
            rows = report.lines().stream().flatMap(l -> font.split(l, Math.min(340, width - 24)).stream()).toList();
            addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(width / 2 - 60, height - 26, 120, 20).build());
        }

        private int fits() {
            return (height - TOP - 34) / LINE;
        }

        @Override
        public boolean mouseScrolled(double x, double y, double sideways, double by) {
            scrolled = Math.clamp(scrolled - (int) Math.signum(by), 0, Math.max(0, rows.size() - fits()));
            return true;
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            super.render(g, mouseX, mouseY, partial);
            g.drawCenteredString(font, title, width / 2, 14, 0xFFFFFFFF);
            int left = width / 2 - Math.min(170, width / 2 - 12);
            for (int i = 0; i < Math.min(fits(), rows.size() - scrolled); i++) g.drawString(font, rows.get(scrolled + i), left, TOP + i * LINE, 0xFFE8E8E8);
        }

        @Override
        public void onClose() {
            minecraft.setScreen(before);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
