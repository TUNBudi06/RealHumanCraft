package io.github.realhumancraft;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The choice of what to do with someone held, as a wheel round the middle of the screen: the key that took hold opens
 * it, the mouse points at a choice, and letting the key go (or the attack key) does it. Tapped without pointing, the
 * key lets go as it always did. The use key or Esc closes it with nothing done. The world does not stop for it, only
 * the view turns slower, so that the mouse can point.
 */
final class GrabWheel {
    /** What a choice does; the tear choices name a part, found in the anatomy of whoever is held. */
    enum Slot {
        LET_GO, STRIKE, TEAR_HEAD, TEAR_RIGHT_ARM, TEAR_RIGHT_LEG, TAKE_DOWN, TEAR_LEFT_LEG, TEAR_LEFT_ARM, THROW;

        String label(boolean locked) {
            return this == STRIKE && locked ? (HandsView.choking() ? "choke_stop" : "choke") : name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    static final Slot[] SLOTS = Slot.values();
    /** Ticks under which a press that points at nothing is a tap: it lets go. */
    static final int TAP = 5;
    /** Screen pixels the mouse must move before it points, and the farthest it counts. */
    private static final double DEAD = 18, FAR = 70;
    /** The view turns this much slower while the wheel is open: as slow as the game lets it, a twentieth or so. */
    private static final double SLOWER = 0;

    private static boolean open;
    /** Chosen with the scroll wheel: the mouse takes over again only once it moves. */
    private static boolean scrolled;
    private static int ticks;
    private static double x0, y0;
    /** The slot pointed at, -1 for none. For the self-test too. */
    static int chosen = -1;
    /** What the last closing did, for the self-test: a slot's name, "tap" or "cancel". */
    static String last = "";

    static boolean open() {
        return open;
    }

    static void show() {
        // Held down, the key repeats: a repeat is not a new press, and must not start the wheel over.
        if (open) return;
        var mouse = Minecraft.getInstance().mouseHandler;
        open = true;
        scrolled = false;
        ticks = 0;
        chosen = -1;
        x0 = mouse.xpos();
        y0 = mouse.ypos();
    }

    static void clear() {
        open = false;
        chosen = -1;
    }

    /** The one held now, or null. */
    private static LivingEntity held(Minecraft mc) {
        var p = Posture.of(mc.player);
        return p != null && mc.level.getEntity(p.partner()) instanceof LivingEntity l ? l : null;
    }

    /** The region of their anatomy a slot tears at, -1 if there is none left to tear. */
    static int region(LivingEntity held, Slot slot) {
        var anatomy = held == null ? null : Anatomy.of(held);
        if (anatomy == null) return -1;
        var state = Injuries.of(held);
        var regions = anatomy.regions();
        String side = switch (slot) {
            case TEAR_LEFT_ARM, TEAR_LEFT_LEG -> "left_";
            case TEAR_RIGHT_ARM, TEAR_RIGHT_LEG -> "right_";
            default -> null;
        };
        for (int r = 0; r < regions.size(); r++) {
            String name = regions.get(r);
            if (state.containsKey(name + ".lost")) continue;
            int comes = anatomy.comes(r);
            if (slot == Slot.TEAR_HEAD) {
                if (comes == 5) return r;
                continue;
            }
            if (side == null || !name.startsWith(side) || comes < 1 || comes > 2) continue;
            boolean arm = name.contains("arm") || name.contains("front") || name.contains("wing");
            if (arm == (slot == Slot.TEAR_LEFT_ARM || slot == Slot.TEAR_RIGHT_ARM)) return r;
        }
        return -1;
    }

    /** Whether a slot could be chosen now. */
    static boolean can(LivingEntity held, Slot slot) {
        return switch (slot) {
            case TEAR_HEAD, TEAR_LEFT_ARM, TEAR_RIGHT_ARM, TEAR_LEFT_LEG, TEAR_RIGHT_LEG -> region(held, slot) >= 0;
            default -> true;
        };
    }

    static void tick(Minecraft mc) {
        if (!open) return;
        if (mc.player == null || !HandsView.holds(mc.player)) {
            clear();
            return;
        }
        ticks++;
        point(mc);
        if (!Senses.CARRY.isDown()) close(mc, true);
    }

    /** From how far the mouse has gone since the wheel opened, the slot it points at. */
    private static void point(Minecraft mc) {
        var mouse = mc.mouseHandler;
        double dx = mouse.xpos() - x0, dy = mouse.ypos() - y0, far = Math.sqrt(dx * dx + dy * dy);
        // Never farther than the wheel: coming back to another slot is a short move.
        if (far > FAR) {
            x0 += dx * (1 - FAR / far);
            y0 += dy * (1 - FAR / far);
            dx = mouse.xpos() - x0;
            dy = mouse.ypos() - y0;
            far = FAR;
        }
        if (far < DEAD) {
            if (!scrolled) chosen = -1;
            return;
        }
        scrolled = false;
        // Clockwise from the top.
        double angle = Math.atan2(dx, -dy);
        int slot = Math.floorMod((int) Math.round(angle / (2 * Math.PI / SLOTS.length)), SLOTS.length);
        chosen = can(held(mc), SLOTS[slot]) ? slot : -1;
    }

    /** Closes the wheel; {@code act} does what is pointed at, or lets go after a tap. */
    static void close(Minecraft mc, boolean act) {
        if (!open) return;
        point(mc);
        open = false;
        if (!act) {
            last = "cancel";
            return;
        }
        if (chosen < 0) {
            if (ticks < TAP) {
                last = "tap";
                send(Grapple.GRAB, 0);
            } else last = "cancel";
            return;
        }
        var slot = SLOTS[chosen];
        last = slot.name();
        chosen = -1;
        act(mc, slot);
    }

    /** What a slot asks the server for. */
    static void act(Minecraft mc, Slot slot) {
        if (slot != Slot.STRIKE) HandsView.stopChoking();
        switch (slot) {
            case LET_GO -> send(Grapple.GRAB, 0);
            case TAKE_DOWN -> send(Grapple.DOWN, 0);
            case THROW -> send(Grapple.THROW, 0);
            case STRIKE -> {
                if (Posture.move(mc.player) == Posture.LOCK) HandsView.toggleChoke();
                else send(Grapple.STRIKE, FightingView.direction());
            }
            default -> {
                int region = region(held(mc), slot);
                if (region >= 0) send(Grapple.TEAR, region);
            }
        }
        Hints.used(slot.label(Posture.move(mc.player) == Posture.LOCK));
    }

    private static void send(int what, int arg) {
        PacketDistributor.sendToServer(new Grapple.Act(what, arg));
    }

    // --- Input while it is open ---------------------------------------------

    /** The attack key does what is pointed at; the use key closes with nothing done. Neither reaches the world. */
    static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (!open) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        var mc = Minecraft.getInstance();
        if (e.isAttack()) close(mc, true);
        else close(mc, false);
    }

    static void turn(CalculatePlayerTurnEvent e) {
        if (open) e.setMouseSensitivity(e.getMouseSensitivity() * SLOWER);
    }

    /** The scroll wheel steps round the choices, past those that cannot be chosen. */
    static void scroll(InputEvent.MouseScrollingEvent e) {
        if (!open) return;
        e.setCanceled(true);
        var mc = Minecraft.getInstance();
        int step = e.getScrollDeltaY() > 0 ? -1 : 1, at = chosen < 0 ? (step > 0 ? -1 : 0) : chosen;
        var held = held(mc);
        for (int i = 0; i < SLOTS.length; i++) {
            at = Math.floorMod(at + step, SLOTS.length);
            if (can(held, SLOTS[at])) break;
        }
        chosen = at;
        scrolled = true;
        // From here the mouse starts afresh, so a small move does not undo the scroll.
        x0 = mc.mouseHandler.xpos();
        y0 = mc.mouseHandler.ypos();
    }

    /** Esc closes the wheel and stays in the game; any other screen closes it as well. */
    static void screen(ScreenEvent.Opening e) {
        if (!open) return;
        open = false;
        last = "cancel";
        if (e.getNewScreen() instanceof PauseScreen) e.setCanceled(true);
    }

    // --- Drawing -------------------------------------------------------------

    private static final int RADIUS = 78, BOX = 36;

    static void draw(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        if (!open || mc.player == null || mc.options.hideGui) return;
        // Every frame, so that the slice follows the hand at once and not only twenty times a second.
        point(mc);
        var font = mc.font;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        var held = held(mc);
        boolean locked = Posture.move(mc.player) == Posture.LOCK;
        // A round shade behind it all, the slice pointed at lit up.
        int shade = RADIUS + BOX;
        for (int y = -shade; y <= shade; y += 2) {
            int w = (int) Math.sqrt(Math.max(0, shade * shade - y * y));
            g.fill(cx - w, cy + y, cx + w, cy + y + 2, 0x55000000);
        }
        if (chosen >= 0) {
            double half = Math.PI / SLOTS.length, mid = chosen * 2 * half;
            for (int y = -shade; y <= shade; y += 4) {
                for (int x = -shade; x <= shade; x += 4) {
                    int r2 = x * x + y * y;
                    if (r2 > shade * shade || r2 < 16 * 16) continue;
                    if (Math.abs(Math.IEEEremainder(Math.atan2(x, -y) - mid, 2 * Math.PI)) < half) g.fill(cx + x, cy + y, cx + x + 4, cy + y + 4, 0x60D03030);
                }
            }
        }
        for (int i = 0; i < SLOTS.length; i++) {
            var slot = SLOTS[i];
            double angle = i * 2 * Math.PI / SLOTS.length;
            int x = cx + (int) Math.round(Math.sin(angle) * RADIUS), y = cy - (int) Math.round(Math.cos(angle) * RADIUS);
            boolean can = can(held, slot), on = i == chosen;
            var text = Component.translatable("realhumancraft.wheel." + slot.label(locked));
            int w = Math.max(BOX * 2, font.width(text) + 8);
            g.fill(x - w / 2, y - 9, x + w / 2, y + 9, on ? 0xCCB02020 : can ? 0xAA202020 : 0x66202020);
            if (on) g.renderOutline(x - w / 2, y - 9, w, 18, 0xFFFFFFFF);
            g.drawCenteredString(font, text, x, y - 4, can ? 0xFFFFFF : 0x777777);
        }
        // Where the mouse points, as a short line from the middle.
        if (chosen >= 0) {
            double angle = chosen * 2 * Math.PI / SLOTS.length;
            for (int r = 8; r < RADIUS - 24; r += 3) g.fill(cx + (int) (Math.sin(angle) * r) - 1, cy - (int) (Math.cos(angle) * r) - 1, cx + (int) (Math.sin(angle) * r) + 1, cy - (int) (Math.cos(angle) * r) + 1, 0xFFFFFFFF);
        }
        if (held != null) g.drawCenteredString(font, held.getDisplayName(), cx, cy - 12, 0xFFE0E0);
        g.drawCenteredString(font, Component.translatable("realhumancraft.wheel.help", Component.keybind("key.realhumancraft.body"), mc.options.keyAttack.getTranslatedKeyMessage(),
                mc.options.keyUse.getTranslatedKeyMessage()), cx, cy + RADIUS + BOX - 4, 0xDDDDDD);
    }

    private GrabWheel() {}
}
