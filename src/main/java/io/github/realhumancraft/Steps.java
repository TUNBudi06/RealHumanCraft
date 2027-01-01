package io.github.realhumancraft;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * The short thing one does by hand for a treatment in the body screen, drawn over the zoomed part. It only ends in two
 * numbers, how well and, for a bandage, how tight; the server decides what they are worth ({@link Actions#step}).
 * Everything is in pixels of the screen, and every place the mouse gives has the shake of the hand added to it.
 */
final class Steps {
    /** Ticks before a finished step is reported; more than the server's least. */
    static final int SHOWS = 20;
    private static final int WHITE = 0xFFF0F0F0, GOOD = 0xFF70D070, BAD = 0xFFFF6050, GOLD = 0xFFFFD870, SHADE = 0xFF202020;
    /** Rounds of a whole bandage, stitches of a cut, ticks of holding, and pixels an arrow has to be drawn. */
    private static final int ROUNDS = 5, STITCHES = 5, HOLDS = 30, PRESSES = 40, DRAWS = 60, PULLED = 24;

    final Actions.Kind kind;
    /** A transplant is several steps in a row: which one this is, or -1 for anything else. */
    private int part = -1;
    private float earlier;
    /** A pull with tweezers: the small thing has to be found and gripped in the wound itself. */
    boolean tweezers;
    /** Strokes of a saw, which end the hand is heading for, and the ticks of this stroke and the last. */
    private int stroke, way, since, lastStroke;
    private float strayed, earned;
    private static final int STROKES = 8;
    /** Only holding the button. */
    final boolean simple;
    /** How much the hand shakes, in pixels. */
    private final float shake;

    int age;
    boolean done, sent;
    float quality = Actions.FAIR, tight = 0.5f;

    /** The middle and the size of the part on the screen; set once, when it has been zoomed in on. */
    boolean placed;
    float cx, cy, h;
    private float w;
    /** The way out of the arrow, on the screen. */
    private float outX = 0.7f, outY = -0.7f;

    /** Where the hand is, with its shake, where the mouse is, and whether the button is down. */
    private float px, py, mx, my;
    private boolean held, has, grabbed;
    float progress;
    private float jolt, turned, angle, tensions, weight, wobble, score, penalty, grabX, grabY, lastX, lastY, lift = 30, warned;
    private int count;
    /** An operation's three parts: cutting, finding and holding the damaged spot, stitching; and what the first two earned. */
    int phase;
    private float cutScore, findScore;
    /** Where the damaged spot is, from the middle. */
    final float spotX = (float) Math.random() * 30 - 15, spotY = (float) Math.random() * 50 - 25;
    private final float[][] stitches = new float[STITCHES][];
    /** Which cells of the antiseptic's wound are brown, seven across and eleven down. */
    private final boolean[][] rubbed = new boolean[7][11];

    Steps(Actions.Kind kind, boolean simple, float shake) {
        this.kind = kind;
        this.simple = simple;
        this.shake = shake;
    }

    /** Clean the stump, then line up the bone, then join vessels and muscle and close the skin as in an operation. */
    static Steps transplant(boolean simple, float shake) {
        var first = new Steps(Actions.Kind.ANTISEPTIC, simple, shake);
        first.part = 0;
        return first;
    }

    /** The step that follows a finished one of a transplant, or null when this was the last. */
    Steps next() {
        if (part < 0 || part > 1) return null;
        var next = new Steps(part == 0 ? Actions.Kind.SPLINT : Actions.Kind.SURGERY, simple, shake);
        next.part = part + 1;
        next.earlier = part == 0 ? quality : (earlier + quality) / 2;
        if (part == 1) {
            next.phase = 1;
            next.cutScore = next.earlier;
        }
        return next;
    }

    /** @param out the way the arrow has to go on the screen, or null */
    void place(float x, float y, float wide, float high, float[] out) {
        placed = true;
        cx = x;
        cy = y;
        w = Math.clamp(wide, 30, 110);
        h = Math.clamp(high, 60, 150);
        if (out != null) {
            outX = out[0];
            outY = out[1];
        }
    }

    Component line() {
        if (!simple && part >= 0) return Component.translatable("realhumancraft.step.transplant_" + (part == 0 ? "clean" : part == 1 ? "bone" : phase == 1 ? "join" : "close"));
        String name = simple ? "simple" : switch (kind) {
            case BANDAGE -> "bandage";
            case TOURNIQUET -> "tourniquet";
            case SUTURE -> "suture";
            case SPLINT, CAST -> "splint";
            case ANTISEPTIC, KIT -> "antiseptic";
            case SALVE -> "salve";
            case PULL, BREAK -> tweezers ? "tweezers" : "pull";
            case SAW -> "saw";
            case RESET -> "reset";
            case MASK -> "mask";
            case SURGERY -> phase == 0 ? "surgery_cut" : phase == 1 ? "surgery_find" : "surgery_close";
            default -> "needle";
        };
        // The keys as the player has them: done, tighten, and the walking key that tightens too.
        return Component.translatable("realhumancraft.step." + name, ScreenKeys.name(ScreenKeys.CHOOSE), ScreenKeys.name(ScreenKeys.UP),
                net.minecraft.client.Minecraft.getInstance().options.keyUp.getTranslatedKeyMessage());
    }

    private float shakeX() {
        return shake * (float) (Math.sin(age * 0.23) + 0.6 * Math.sin(age * 0.61 + 1)) / 1.6f + jolt * 18 * (float) Math.sin(age * 2.3);
    }

    private float shakeY() {
        return shake * (float) (Math.cos(age * 0.19) + 0.6 * Math.sin(age * 0.47)) / 1.6f;
    }

    private static float far(float x, float y) {
        return (float) Math.sqrt(x * x + y * y);
    }

    // --- What the hand does ----------------------------------------------------

    void move(double x, double y) {
        mx = (float) x;
        my = (float) y;
        px = mx + shakeX();
        py = my + shakeY();
        has = true;
        if (done || !placed || simple || !held) return;
        switch (kind) {
            case BANDAGE -> wind();
            case ANTISEPTIC, SALVE, KIT -> rub();
            case SPLINT, CAST -> {
                if (grabbed) lift = Math.clamp(grabX + px - cx, -30, 30);
            }
            case RESET -> {
                if (grabbed) setJoint();
            }
            case SURGERY -> {
                if (phase == 0 && grabbed) incise();
            }
            case SAW -> saw();
            default -> {}
        }
    }

    void press(double x, double y, int button) {
        move(x, y);
        if (done || !placed) return;
        if (button != 0) {
            if (button == 1 && (kind == Actions.Kind.ANTISEPTIC || kind == Actions.Kind.KIT || kind == Actions.Kind.SALVE)) enter();
            return;
        }
        held = true;
        if (simple) return;
        switch (kind) {
            case BANDAGE -> angle = (float) Math.atan2(py - cy, px - cx);
            case ANTISEPTIC, SALVE, KIT -> rub();
            case TOURNIQUET -> enter();
            case SUTURE -> stitch();
            // The button only has to stay down.
            case MASK -> {}
            case SURGERY -> {
                if (phase == 0) grabbed = far(px - at(progress)[0], py - at(progress)[1]) < 12;
                else if (phase == 2) stitch();
            }
            case SPLINT, CAST -> {
                grabbed = far(px - cx - lift, py - cy - h * 0.38f) < 12;
                // Where the end is, seen from the hand.
                grabX = lift - (px - cx);
            }
            case RESET -> {
                grabbed = far(px - cx - lift, py - cy - h * 0.38f - progress * PULLED) < 12;
                grabX = lift - (px - cx);
                grabY = py - progress * PULLED;
            }
            case SAW -> {
                way = px < cx ? 1 : -1;
                since = 0;
                strayed = 0;
            }
            case PULL, BREAK -> {
                if (tweezers) {
                    grabbed = far(px - tipX(), py - tipY()) < 7;
                    if (!grabbed) slip();
                } else grabbed = far(px - nockX(), py - nockY()) < 12;
                grabX = px - outX * progress * DRAWS;
                grabY = py - outY * progress * DRAWS;
                lastX = px;
                lastY = py;
            }
            default -> needle();
        }
    }

    void release() {
        if (!held) return;
        held = false;
        if (done || simple) return;
        if (kind == Actions.Kind.MASK) enter();
        else if (kind == Actions.Kind.BANDAGE && turned >= Math.PI * 2) wound();
        else if ((kind == Actions.Kind.SPLINT || kind == Actions.Kind.CAST) && grabbed && Math.abs(lift) < 30) {
            quality = 1 - Math.abs(lift) / 30;
            done = true;
        }
        else if (kind == Actions.Kind.RESET && grabbed && progress >= 1 && Math.abs(lift) < 15) {
            quality = 1 - Math.abs(lift) / 30;
            done = true;
        }
        grabbed = false;
    }

    /** First a pull away from the joint, then the end is turned back into line. Pushing, or turning further out, is wrong. */
    private void setJoint() {
        float pull = py - grabY, aside = grabX + px - cx;
        if (pull < -16 || aside > 46) {
            quality = 0;
            warned = 40;
            done = true;
            return;
        }
        progress = Math.max(progress, Math.min(1, pull / PULLED));
        // It does not turn before it has been pulled clear.
        if (progress >= 1) lift = Math.max(-30, aside);
    }

    /** The patient moved: the hand is thrown off and part of the work is undone. */
    void jolt() {
        jolt = 1;
        progress = Math.max(0, progress - 0.3f);
        turned = Math.max(0, turned - (float) Math.PI * 2);
        grabbed = held = false;
    }

    void scroll(double down) {
        if (!done && !simple && kind == Actions.Kind.TOURNIQUET) progress = Math.clamp(progress + (float) Math.signum(down) * 0.08f, 0, 1);
    }

    boolean key(int key, int scan) {
        var options = net.minecraft.client.Minecraft.getInstance().options;
        var pressed = com.mojang.blaze3d.platform.InputConstants.getKey(key, scan);
        if (ScreenKeys.is(ScreenKeys.CHOOSE, key, scan)) enter();
        else if (ScreenKeys.is(ScreenKeys.UP, key, scan) || options.keyUp.getKey().equals(pressed)) scroll(1);
        else if (ScreenKeys.is(ScreenKeys.DOWN, key, scan) || options.keyDown.getKey().equals(pressed)) scroll(-1);
        else return false;
        return true;
    }

    /** Good enough, says the one who does it. */
    private void enter() {
        if (done || simple) return;
        switch (kind) {
            case TOURNIQUET -> {
                if (progress <= 0) return;
                quality = progress;
                done = true;
            }
            case BANDAGE -> {
                if (turned >= Math.PI * 2) wound();
            }
            case ANTISEPTIC, SALVE, KIT -> {
                if (covered() == 0) return;
                quality = covered();
                done = true;
            }
            case SUTURE -> {
                if (count == 0) return;
                quality = score / STITCHES;
                done = true;
            }
            case MASK -> {
                if (progress < 0.05f) return;
                quality = progress;
                done = true;
            }
            case SURGERY -> {
                if (phase == 2 && count > 0) closed();
            }
            default -> {}
        }
    }

    void tick() {
        age++;
        jolt = jolt < 0.05f ? 0 : jolt * 0.85f;
        if (warned > 0) warned--;
        // The hand shakes even while the mouse rests.
        if (has) {
            float x = px, y = py;
            move(mx, my);
            if (held && progress > 0 && kind.work > 1 && kind.work < 5) wobble += far(px - x, py - y);
        }
        if (done || !placed) return;
        if (simple) {
            // A mask needs its time however the hand is.
            int ticks = kind == Actions.Kind.MASK ? (int) (Actions.FAIR * Actions.HOLD_FULL) : kind == Actions.Kind.SURGERY || kind == Actions.Kind.SAW ? 3 * HOLDS : HOLDS;
            if (held && (progress += 1f / ticks) >= 1) done = true;
            return;
        }
        if (kind == Actions.Kind.MASK) {
            if (held && (progress = Math.min(1, progress + 1f / Actions.HOLD_FULL)) >= 1) enter();
            return;
        }
        if (kind == Actions.Kind.SAW) {
            if (held) since++;
            return;
        }
        if (kind == Actions.Kind.SURGERY) {
            if (phase == 1 && held) holdSpot();
            return;
        }
        if (kind.work > 1 && kind.work < 5 && grabbed && held) {
            if (far(px - grabX, py - grabY) > 14) {
                // The needle slid out.
                quality = 0;
                done = true;
            } else if ((progress += 1f / PRESSES) >= 1) {
                quality = score * (1 - Math.clamp(wobble / PRESSES / 2, 0, 0.7f));
                done = true;
            }
        } else if ((kind == Actions.Kind.PULL || kind == Actions.Kind.BREAK) && grabbed && held) {
            drawOut();
        }
    }

    /** How far a stroke of the saw reaches to each side. */
    float reach() {
        return Math.clamp(w * 0.7f, 30, 60);
    }

    /** A stroke ends at the far side; it counts for more on the line and at the pace of the one before. */
    private void saw() {
        strayed = Math.max(strayed, Math.abs(py - cy));
        if ((px - cx) * way < reach() * 0.75f) return;
        float line = Math.clamp(1 - (strayed - 5) / 15, 0, 1), steady = lastStroke == 0 ? 1 : Math.clamp(1.3f - Math.abs(since - lastStroke) / (float) lastStroke, 0, 1);
        earned += line * steady;
        if (strayed > 14 || steady < 0.5f) warned = 16;
        lastStroke = Math.max(1, since);
        since = 0;
        strayed = 0;
        way = -way;
        progress = Math.min(1, progress + 1f / STROKES);
        if (++stroke >= STROKES || progress >= 0.999f) {
            quality = Math.clamp(earned / stroke, 0, 1);
            done = true;
        }
    }

    /** Where the small thing is: in the wound, drawn out along its way, and beating with the pulse. */
    float tipX() {
        return cx + outX * (4 + progress * DRAWS) - outY * beat();
    }

    float tipY() {
        return cy + outY * (4 + progress * DRAWS) + outX * beat();
    }

    private float beat() {
        return grabbed ? 0 : 2 * (float) Math.pow(Math.sin(age * 0.2), 4);
    }

    private void slip() {
        grabbed = false;
        penalty += 0.15f;
        warned = 16;
    }

    private void wind() {
        float dx = px - cx, dy = py - cy;
        if (far(dx, dy) < 6) return;
        float now = (float) Math.atan2(dy, dx), step = (float) Math.IEEEremainder(now - angle, Math.PI * 2);
        angle = now;
        // Clockwise on the screen, where y grows downwards.
        turned = Math.max(0, turned + step);
        if (step > 0) {
            tensions += step * far(dx, dy) / ring();
            weight += step;
        }
        if (turned >= Math.PI * 2 * (ROUNDS + 3)) wound();
    }

    /** Pulled wide of the ring is tight, inside it loose. */
    private float tension() {
        return weight == 0 ? 0.5f : Math.clamp(0.5f + (tensions / weight - 1) * 0.9f, 0, 1);
    }

    private void wound() {
        quality = Math.min(1, turned / (float) (Math.PI * 2) / ROUNDS);
        tight = tension();
        done = true;
    }

    float ring() {
        return Math.clamp(w * 0.75f, 34, 62);
    }

    private void rub() {
        for (int i = 0; i < 7; i++) for (int j = 0; j < 11; j++) if (inWound(i, j) && far(px - cellX(i), py - cellY(j)) < 10) rubbed[i][j] = true;
        if (covered() >= 0.97f) {
            quality = 1;
            done = true;
        }
    }

    private static boolean inWound(int i, int j) {
        float x = (i - 3) / 3.4f, y = (j - 5) / 5.4f;
        return x * x + y * y <= 1;
    }

    private float cellX(int i) {
        return cx + (i - 3) * 7;
    }

    private float cellY(int j) {
        return cy + (j - 5) * 7;
    }

    private float covered() {
        int all = 0, done = 0;
        for (int i = 0; i < 7; i++) for (int j = 0; j < 11; j++) {
            if (!inWound(i, j)) continue;
            all++;
            if (rubbed[i][j]) done++;
        }
        return done / (float) all;
    }

    /** The places a neat hand would take, from the top of the cut down. */
    float[] ideal(int i) {
        float y = (i + 0.5f) / STITCHES - 0.5f;
        return new float[] {cx + slant(y), cy + y * h * 0.8f};
    }

    private float slant(float y) {
        return (float) Math.sin(y * 7) * 4 + y * 10;
    }

    /** The place on the line of the first cut, a share of the way down. */
    float[] at(float share) {
        float y = share - 0.5f;
        return new float[] {cx + slant(y), cy + y * h * 0.8f};
    }

    /** The blade follows the line; the further it strays, the worse. */
    private void incise() {
        var next = at(Math.min(1, progress + 0.08f));
        if (far(px - next[0], py - next[1]) > 12) return;
        progress = Math.min(1, progress + 0.08f);
        cutScore += 0.08f * Math.clamp(1 - (Math.abs(px - next[0]) - 2) / 10, 0, 1);
        if (progress >= 1) {
            cutScore = Math.min(1, cutScore);
            progress = 0;
            phase = 1;
            grabbed = held = false;
        }
    }

    /** Held still on the damaged spot until it has been mended. */
    private void holdSpot() {
        float off = far(px - cx - spotX, py - cy - spotY);
        if (off > 9) return;
        progress += 1f / HOLDS;
        findScore += Math.clamp(1 - (off - 3) / 8, 0, 1) / HOLDS;
        if (progress >= 1) {
            findScore = Math.min(1, findScore);
            progress = 0;
            phase = 2;
            held = false;
        }
    }

    private void closed() {
        quality = (cutScore + findScore + score / STITCHES) / 3;
        done = true;
    }

    private void stitch() {
        if (count >= STITCHES) return;
        var at = ideal(count);
        score += Math.clamp(1 - (far(px - at[0], py - at[1]) - 3) / 12, 0, 1);
        stitches[count++] = new float[] {px, py};
        if (count == STITCHES) {
            if (kind == Actions.Kind.SURGERY) closed();
            else {
                quality = score / STITCHES;
                done = true;
            }
        }
    }

    private void needle() {
        float off = far(px - cx, py - cy);
        // A second try after letting go goes on where it was.
        if (progress == 0) {
            if (off > 14) {
                quality = 0;
                warned = 40;
                done = true;
                return;
            }
            score = Math.clamp(1 - (off - 2) / 14, 0, 1);
        } else if (off > 14) return;
        grabbed = true;
        grabX = px;
        grabY = py;
    }

    private float nockX() {
        return cx + outX * (44 + progress * DRAWS);
    }

    private float nockY() {
        return cy + outY * (44 + progress * DRAWS);
    }

    private void drawOut() {
        if (tweezers) {
            float speed = far(px - lastX, py - lastY), aside = Math.abs((px - grabX) * outY - (py - grabY) * outX);
            lastX = px;
            lastY = py;
            // Jerked or bent, the thin jaws lose it.
            if (speed > 5 || aside > 9) slip();
            else progress = Math.max(progress, Math.min(1, ((px - grabX) * outX + (py - grabY) * outY) / DRAWS));
            if (progress >= 1) {
                quality = Math.clamp(1 - penalty, 0, 1);
                done = true;
            }
            return;
        }
        float speed = far(px - lastX, py - lastY), aside = Math.abs((px - grabX) * outY - (py - grabY) * outX);
        lastX = px;
        lastY = py;
        float fast = Math.max(0, speed - 4), slanted = Math.max(0, aside - 7);
        if (fast > 0 || slanted > 0) warned = 12;
        penalty += fast * 0.04f + slanted * 0.008f;
        progress = Math.max(progress, Math.min(1, ((px - grabX) * outX + (py - grabY) * outY) / DRAWS));
        if (progress >= 1) {
            quality = Math.clamp(1 - penalty, 0, 1);
            done = true;
        }
    }

    // --- The picture -----------------------------------------------------------

    void draw(GuiGraphics g, Font font) {
        if (!placed) return;
        if (simple) {
            bar(g, progress, GOOD, 0);
        } else switch (kind) {
            case BANDAGE -> bandage(g, font);
            case TOURNIQUET -> tourniquet(g, font);
            case SUTURE -> suture(g, font);
            case SPLINT, CAST -> splint(g, font);
            case RESET -> joint(g, font);
            case MASK -> mask(g, font);
            case SURGERY -> {
                if (phase == 0) cutting(g, font);
                else if (phase == 1) finding(g, font);
                else suture(g, font);
            }
            case ANTISEPTIC, SALVE, KIT -> antiseptic(g, font);
            case PULL, BREAK -> {
                if (tweezers) splinter(g, font);
                else arrow(g, font);
            }
            case SAW -> sawing(g, font);
            default -> syringe(g, font);
        }
        // The hand, where it really is.
        if (has) ring(g, px, py, 3, 1.5f, held ? GOLD : WHITE);
    }

    private void bandage(GuiGraphics g, Font font) {
        float rounds = turned / (float) (Math.PI * 2), r = ring(), t = tension();
        // A new strip for every round, the latest one as far as it has got.
        for (int i = 0; i < Math.min(rounds, ROUNDS + 3); i++) {
            float y = cy - 20 + (i % 6) * 7 + i / 6 * 3, part = Math.min(1, rounds - i);
            line(g, cx - w / 2, y + 3, cx - w / 2 + w * part, y - 3 + 6 * (1 - part), 6, 0xF0E4DDCD);
            line(g, cx - w / 2, y + 6, cx - w / 2 + w * part, y + 6 * (1 - part), 1, 0xF0A09880);
        }
        if (t > Actions.TIGHT) g.fill((int) (cx - w / 2), (int) cy + 24, (int) (cx + w / 2), (int) (cy + h / 2), 0x705060D0);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8 + age * 0.03, b = a + 0.22;
            line(g, cx + r * (float) Math.cos(a), cy + r * (float) Math.sin(a), cx + r * (float) Math.cos(b), cy + r * (float) Math.sin(b), 2, 0xB0FFFFFF);
        }
        // Arrow heads that show which way round.
        for (int i = 0; i < 2; i++) {
            double a = i * Math.PI + age * 0.03;
            float x = cx + r * (float) Math.cos(a), y = cy + r * (float) Math.sin(a), tx = -(float) Math.sin(a), ty = (float) Math.cos(a);
            line(g, x + tx * 8, y + ty * 8, x + ty * 5, y - tx * 5, 2.5f, GOLD);
            line(g, x + tx * 8, y + ty * 8, x - ty * 5, y + tx * 5, 2.5f, GOLD);
        }
        String word = weight == 0 ? "wind" : t < Actions.LOOSE ? "loose" : t > Actions.TIGHT ? "tight" : "good";
        label(g, font, Component.translatable("realhumancraft.step.layers", (int) rounds, ROUNDS).append(" · ").append(Component.translatable("realhumancraft.step." + word)),
                cy - r - 20, word.equals("good") ? rounds >= 3 ? GOOD : WHITE : word.equals("wind") ? WHITE : BAD);
        bar(g, t, t < Actions.LOOSE || t > Actions.TIGHT ? BAD : GOOD, r + 8);
    }

    private void tourniquet(GuiGraphics g, Font font) {
        float y = cy - h * 0.28f, tightness = progress;
        float band = 10 - 3 * tightness, side = w / 2 + 3;
        line(g, cx - side, y, cx + side, y, band + 2, 0xFFB0B0B0);
        line(g, cx - side, y, cx + side, y, band, 0xFF5A6638);
        double turn = tightness * Math.PI * 5 + 0.5;
        float dx = 22 * (float) Math.cos(turn), dy = 22 * (float) Math.sin(turn);
        line(g, cx - dx, y - dy, cx + dx, y + dy, 7, SHADE);
        line(g, cx - dx, y - dy, cx + dx, y + dy, 4, 0xFFD8D8E0);
        float flow = Math.max(0, 1 - tightness / Actions.FAIR);
        // Blood from the wound below, less with every turn.
        g.fill((int) cx - 7, (int) cy + 2, (int) cx + 7, (int) cy + 6, 0xFF7A0A0A);
        if (flow > 0) {
            for (int i = 0; i < 1 + (int) (flow * 8); i++) {
                float fall = (age * (2 + flow * 2) + i * 13) % 42, x = cx - 8 + (i * 7 % 17);
                g.fill((int) x, (int) (cy + 6 + fall), (int) x + 2 + (int) (flow * 2), (int) (cy + 10 + fall + flow * 4), 0xFFD01818);
            }
        }
        label(g, font, Component.translatable(flow > 0 ? "realhumancraft.step.bleeding" : "realhumancraft.step.stopped"), cy - h / 2 - 14, flow > 0 ? BAD : GOOD);
        bar(g, tightness, flow > 0 ? BAD : GOOD, h / 2 - 8);
    }

    private void suture(GuiGraphics g, Font font) {
        for (int i = 0; i < 20; i++) {
            float a = i / 20f - 0.5f, b = a + 0.05f;
            line(g, cx + slant(a), cy + a * h * 0.8f, cx + slant(b), cy + b * h * 0.8f, 2 + 4 * (1 - 4 * a * a), 0xFF8A0E0E);
        }
        for (int i = count; i < STITCHES; i++) {
            var at = ideal(i);
            ring(g, at[0], at[1], 4, 1.5f, i == count ? age % 10 < 5 ? GOLD : WHITE : 0x90FFFFFF);
            g.drawString(font, String.valueOf(i + 1), (int) at[0] + 9, (int) at[1] - 4, i == count ? GOLD : 0xFFB0B0B0);
        }
        for (int i = 0; i < count; i++) {
            float x = stitches[i][0], y = stitches[i][1];
            line(g, x - 8, y - 1, x + 8, y + 1, 2.5f, SHADE);
            line(g, x - 8, y - 4, x - 8, y + 2, 1.5f, SHADE);
            line(g, x + 8, y - 2, x + 8, y + 4, 1.5f, SHADE);
        }
        label(g, font, Component.translatable("realhumancraft.step.stitches", count, STITCHES), cy - h / 2 - 14, WHITE);
    }

    private void mask(GuiGraphics g, Font font) {
        float y = cy + h * 0.2f, down = held ? 0 : 8;
        // The cup over mouth and nose, and the tube away from it.
        line(g, cx, y - 14 - down, cx, y + 14 - down, 30, 0xC0C8E0F0);
        line(g, cx, y - 9 - down, cx, y + 9 - down, 16, 0xC0E8F4FF);
        ring(g, cx, y - down, 18, 3, 0xFF5A7890);
        line(g, cx + 14, y + 10 - down, cx + 34, y + 30 - down, 7, 0xFF808088);
        // Breath mists the cup.
        if (held) ring(g, cx, y, 4 + 3 * (float) Math.abs(Math.sin(age * 0.12)), 2, 0x90FFFFFF);
        String word = progress < 0.4f ? "light" : progress <= 0.75f ? "good" : "deep";
        int color = word.equals("good") ? GOOD : word.equals("deep") ? BAD : WHITE;
        label(g, font, Component.translatable("realhumancraft.step.dose_" + word), cy - h / 2 - 14, color);
        bar(g, progress, color, h / 2 - 8);
        // Where one dose ends.
        int at = (int) Math.min(cy + h / 2 - 8, g.guiHeight() - 40), mark = (int) cx - 30 + Math.round(60 * Actions.FAIR);
        g.fill(mark, at - 3, mark + 1, at + 7, GOLD);
    }

    private void cutting(GuiGraphics g, Font font) {
        for (int i = 0; i < 20; i++) {
            float[] a = at(i / 20f), b = at(i / 20f + 0.03f);
            boolean open = i / 20f < progress;
            line(g, a[0], a[1], b[0], b[1], open ? 4 : 2, open ? 0xFF8A0E0E : WHITE);
        }
        var next = at(progress);
        ring(g, next[0], next[1], 5, 2, grabbed ? GOLD : age % 12 < 6 ? GOLD : WHITE);
        label(g, font, Component.translatable("realhumancraft.step.cut", Math.round(progress * 100)), cy - h / 2 - 14, WHITE);
        bar(g, progress, GOOD, h / 2 - 8);
    }

    private void finding(GuiGraphics g, Font font) {
        // The open wound, widest in the middle.
        int tall = Math.round(h * 0.4f);
        for (int dy = -tall; dy <= tall; dy++) {
            float share = dy / (float) tall, wide = 24 * (float) Math.sqrt(1 - share * share), x = cx + slant(share / 2);
            g.fill(Math.round(x - wide - 2), Math.round(cy + dy), Math.round(x + wide + 2), Math.round(cy + dy) + 1, 0xFF8A3A34);
            g.fill(Math.round(x - wide), Math.round(cy + dy), Math.round(x + wide), Math.round(cy + dy) + 1, 0xFF701010);
        }
        float off = far(px - cx - spotX, py - cy - spotY), near = Math.clamp(1 - off / 40, 0, 1);
        // The closer the hand, the harder the spot beats.
        ring(g, px, py, 7 + 3 * near * (float) Math.abs(Math.sin(age * (0.1 + 0.4 * near))), 1.5f, near > 0.75f ? GOOD : GOLD);
        if (off <= 9) {
            ring(g, cx + spotX, cy + spotY, 6, 3, BAD);
            ring(g, cx + spotX, cy + spotY, 2, 3, BAD);
        }
        label(g, font, Component.translatable(off <= 9 ? "realhumancraft.step.holdStill" : near > 0.75f ? "realhumancraft.step.close" : "realhumancraft.step.search"),
                cy - h / 2 - 14, off <= 9 ? GOOD : WHITE);
        bar(g, progress, GOOD, h / 2 - 8);
    }

    private void splint(GuiGraphics g, Font font) {
        float top = cy - h * 0.38f, low = cy + h * 0.38f;
        g.fill((int) cx - 44, (int) top - 10, (int) cx + 44, (int) low + 12, 0xC0000000);
        // Where it belongs.
        for (float y = cy; y < low; y += 8) {
            g.fill((int) cx - 10, (int) y, (int) cx - 9, (int) y + 4, GOOD);
            g.fill((int) cx + 9, (int) y, (int) cx + 10, (int) y + 4, GOOD);
        }
        line(g, cx, top, cx, cy, 18, 0xFFC89878);
        line(g, cx, cy, cx + lift, low, 16, 0xFFD8A888);
        ring(g, cx, cy, 5, 2, BAD);
        ring(g, cx + lift, low, 7, 2, grabbed ? GOLD : age % 12 < 6 ? GOLD : WHITE);
        if (part >= 0) {
            // Only the bone ends meet.
        } else if (done && kind == Actions.Kind.CAST) line(g, cx, cy - 24, cx + lift / 2, cy + 24, 26, 0xFFE8E4DC);
        else if (done) {
            for (int side = -1; side < 2; side += 2) line(g, cx + side * 13, cy - 24, cx + side * 13 + lift / 2, cy + 24, 5, 0xFF8A6030);
            for (int y = -18; y <= 18; y += 18) line(g, cx - 16 + lift / 4, cy + y, cx + 16 + lift / 4, cy + y, 5, 0xFFE4DDCD);
        }
        boolean straight = Math.abs(lift) <= 30 * (1 - Actions.FAIR);
        label(g, font, Component.translatable(straight ? "realhumancraft.step.straight" : "realhumancraft.step.bent"), top - 22, straight ? GOOD : BAD);
    }

    private void joint(GuiGraphics g, Font font) {
        float top = cy - h * 0.38f, low = cy + h * 0.38f, down = progress * PULLED;
        g.fill((int) cx - 44, (int) top - 10, (int) cx + 58, (int) low + PULLED + 12, 0xC0000000);
        // Where the end belongs.
        for (float y = cy; y < low + PULLED; y += 8) {
            g.fill((int) cx - 10, (int) y, (int) cx - 9, (int) y + 4, GOOD);
            g.fill((int) cx + 9, (int) y, (int) cx + 10, (int) y + 4, GOOD);
        }
        line(g, cx, top, cx, cy, 18, 0xFFC89878);
        line(g, cx + lift * 0.6f, cy + down * 0.6f, cx + lift, low + down, 16, 0xFFD8A888);
        ring(g, cx, cy, 7, 2, done && quality >= Actions.FAIR ? GOOD : BAD);
        float x = cx + lift, y = low + down;
        ring(g, x, y, 7, 2, grabbed ? GOLD : age % 12 < 6 ? GOLD : WHITE);
        // Which way to go now.
        float tx = progress < 1 ? 0 : -1, ty = progress < 1 ? 1 : 0;
        if (!done) {
            float ax = x + tx * 24, ay = y + ty * 20;
            line(g, x + tx * 10, y + ty * 10, ax, ay, 2.5f, GOLD);
            line(g, ax, ay, ax - tx * 6 + ty * 5, ay - ty * 6 + tx * 5, 2.5f, GOLD);
            line(g, ax, ay, ax - tx * 6 - ty * 5, ay - ty * 6 - tx * 5, 2.5f, GOLD);
        }
        String word = warned > 0 ? "rough" : done ? "straight" : progress < 1 ? "pullDown" : "turnBack";
        label(g, font, Component.translatable("realhumancraft.step." + word), top - 22, warned > 0 ? BAD : done ? GOOD : WHITE);
    }

    private void antiseptic(GuiGraphics g, Font font) {
        boolean salve = kind == Actions.Kind.SALVE;
        for (int i = 0; i < 7; i++) for (int j = 0; j < 11; j++) {
            if (!inWound(i, j)) continue;
            int x = (int) cellX(i) - 4, y = (int) cellY(j) - 4;
            g.fill(x, y, x + 7, y + 7, rubbed[i][j] ? salve ? 0xF0E8C8A0 : 0xF0A86018 : (i + j) % 3 == 0 ? 0xF0B01818 : 0xF0801010);
        }
        // The pad that dabs it on.
        if (held) {
            g.fill((int) px - 7, (int) py - 7, (int) px + 7, (int) py + 7, 0xC0F0E8D8);
            g.fill((int) px - 3, (int) py - 3, (int) px + 3, (int) py + 3, salve ? 0xC0F0D870 : 0xC0C07820);
        }
        label(g, font, Component.translatable("realhumancraft.step.covered", Math.round(covered() * 100)), cy - 56, covered() >= Actions.FAIR ? GOOD : WHITE);
    }

    private void syringe(GuiGraphics g, Font font) {
        float pulse = 6 + 2 * (float) Math.sin(age * 0.4);
        ring(g, cx, cy, pulse, 2, GOLD);
        g.fill((int) cx - 1, (int) cy - 1, (int) cx + 2, (int) cy + 2, GOLD);
        // The needle's point is where the hand is, or where it went in.
        float x = grabbed ? grabX : px, y = grabbed ? grabY : py;
        if (done && quality < Actions.MISSED) g.fill((int) px - 5, (int) py - 4, (int) px + 5, (int) py + 4, 0xA0502070);
        line(g, x, y, x + 14, y - 14, 1.5f, 0xFFE0E0E8);
        line(g, x + 13, y - 13, x + 34, y - 34, 10, 0xFFC8E0F0);
        line(g, x + 14 + 18 * progress, y - 14 - 18 * progress, x + 34, y - 34, 6, 0xFF60B0E0);
        float plunger = 46 - 12 * progress;
        line(g, x + 34, y - 34, x + plunger, y - plunger, 3, 0xFF808088);
        line(g, x + plunger - 5, y - plunger - 5, x + plunger + 5, y - plunger + 5, 3, 0xFF808088);
        if (warned > 0 || done && quality < Actions.MISSED) label(g, font, Component.translatable("realhumancraft.missed"), cy - 40, BAD);
        bar(g, progress, GOOD, 24);
    }

    private void arrow(GuiGraphics g, Font font) {
        // The way out, dashed.
        for (int d = 46; d < 46 + DRAWS; d += 10) line(g, cx + outX * d, cy + outY * d, cx + outX * (d + 5), cy + outY * (d + 5), 2, GOOD);
        float x = nockX(), y = nockY(), deep = 12 * (1 - progress), tipX = x - outX * (44 + deep), tipY = y - outY * (44 + deep);
        line(g, tipX, tipY, x, y, 3.5f, 0xFFB08050);
        for (int side = -1; side < 2; side += 2) line(g, x - outX * 10, y - outY * 10, x + outY * 6 * side + outX * 2, y - outX * 6 * side + outY * 2, 2.5f, WHITE);
        g.fill((int) cx - 6, (int) cy - 3, (int) cx + 6, (int) cy + 4, 0xFF7A0A0A);
        ring(g, x, y, 8, 2, grabbed ? GOLD : age % 12 < 6 ? GOLD : WHITE);
        if (warned > 0) label(g, font, Component.translatable("realhumancraft.step.rough"), cy + 14, BAD);
        bar(g, progress, penalty > 1 - Actions.FAIR ? BAD : GOOD, 44);
    }

    private void sawing(GuiGraphics g, Font font) {
        float r = reach(), x = has ? Math.clamp(px, cx - r, cx + r) : cx;
        g.fill((int) (cx - r), (int) cy - 2, (int) (cx - r + 2 * r * progress), (int) cy + 3, 0xC08A0E0E);
        for (float d = -r; d < r; d += 9) line(g, cx + d, cy, cx + d + 5, cy, 1.5f, WHITE);
        // The blade, its teeth on the line, and the grip.
        line(g, x - 34, cy - 8, x + 26, cy - 8, 9, 0xF0C8CCD4);
        for (int i = -34; i < 26; i += 6) line(g, x + i, cy - 4, x + i + 3, cy, 2, 0xF0808890);
        line(g, x + 26, cy - 14, x + 40, cy - 14, 12, 0xFF8A6030);
        for (int side = -1; side < 2; side += 2) ring(g, cx + side * r * 0.75f, cy, 4, 1.5f, side == way || !held ? GOLD : 0x90FFFFFF);
        label(g, font, Component.translatable(warned > 0 ? "realhumancraft.step.uneven" : "realhumancraft.step.strokes", stroke, STROKES), cy - h / 2 - 14, warned > 0 ? BAD : WHITE);
        bar(g, progress, GOOD, h / 2 - 8);
    }

    private void splinter(GuiGraphics g, Font font) {
        // The wound from close up, and the thing faint in it.
        line(g, cx - 3, cy - 14, cx + 3, cy + 14, 22, 0xF0701010);
        line(g, cx - 1, cy - 9, cx + 1, cy + 9, 9, 0xF0300404);
        for (int d = 12; d < 12 + DRAWS; d += 10) line(g, cx + outX * d, cy + outY * d, cx + outX * (d + 3), cy + outY * (d + 3), 1.5f, 0x8070D070);
        float x = tipX(), y = tipY();
        line(g, x - outX * 7, y - outY * 7, x + outX * 3, y + outY * 3, 2.5f, progress > 0.3f ? 0xF0B0B4BC : 0x80A09088);
        // Two thin jaws that close where the hand is.
        float open = held && grabbed ? 1 : 4;
        for (int side = -1; side < 2; side += 2) line(g, px - outY * open * side, py + outX * open * side, px + outX * 28 - outY * 7 * side, py + outY * 28 + outX * 7 * side, 2, 0xF0D8DCE4);
        if (warned > 0) label(g, font, Component.translatable("realhumancraft.step.rough"), cy + 24, BAD);
        bar(g, progress, penalty > 1 - Actions.FAIR ? BAD : GOOD, 40);
    }

    private void label(GuiGraphics g, Font font, Component text, float y, int color) {
        int half = font.width(text) / 2 + 3, top = Math.max(2, (int) y);
        g.fill((int) cx - half, top - 2, (int) cx + half, top + 10, 0xD0000000);
        g.drawCenteredString(font, text, (int) cx, top, color);
    }

    /** A bar below the middle. */
    private void bar(GuiGraphics g, float share, int color, float below) {
        int y = (int) Math.min(cy + below, g.guiHeight() - 40);
        g.fill((int) cx - 31, y - 1, (int) cx + 31, y + 5, 0xE0000000);
        g.fill((int) cx - 30, y, (int) cx - 30 + Math.round(60 * Math.clamp(share, 0, 1)), y + 4, color);
    }

    private static void ring(GuiGraphics g, float x, float y, float r, float thick, int color) {
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, b = a + Math.PI / 6;
            line(g, x + r * (float) Math.cos(a), y + r * (float) Math.sin(a), x + r * (float) Math.cos(b), y + r * (float) Math.sin(b), thick, color);
        }
    }

    private static void line(GuiGraphics g, float x0, float y0, float x1, float y1, float thick, int color) {
        float long0 = far(x1 - x0, y1 - y0);
        if (long0 == 0) return;
        float nx = (y1 - y0) / long0 * thick / 2, ny = (x0 - x1) / long0 * thick / 2;
        var out = g.bufferSource().getBuffer(RenderType.gui());
        var at = g.pose().last().pose();
        out.addVertex(at, x0 + nx, y0 + ny, 0).setColor(color);
        out.addVertex(at, x0 - nx, y0 - ny, 0).setColor(color);
        out.addVertex(at, x1 - nx, y1 - ny, 0).setColor(color);
        out.addVertex(at, x1 + nx, y1 + ny, 0).setColor(color);
    }
}
