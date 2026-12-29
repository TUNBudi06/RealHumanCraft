package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** What you can feel and see of your own body, instead of a row of hearts. No numbers, and nothing about your organs. */
final class Feelings {
    private static final ResourceLocation PICTURE = Injuries.id("textures/gui/body.png");
    /** The picture: the whole figure, each part, a drop of blood. Shown at half its size. */
    private static final List<String> PARTS = List.of("head", "neck", "chest", "belly", "left_upper_arm", "right_upper_arm",
            "left_forearm", "right_forearm", "left_thigh", "right_thigh", "left_shin", "right_shin");
    private static final int WIDE = 20, HIGH = 40, SHEET = WIDE * (PARTS.size() + 2);
    /** Where a drop runs from on each part. */
    private static final int[][] WOUND = {{10, 4}, {10, 8}, {10, 13}, {10, 19}, {4, 13}, {16, 13}, {3, 20}, {17, 20}, {8, 26}, {12, 26}, {8, 34}, {12, 34}};
    /** Ticks a part lights up after it got worse. */
    private static final int FLASH = 14;
    /** Pain from which a part is worth a word: a little, much, too much. */
    private static final float[] WORDS = {0.12f, 0.4f, 0.75f};
    private static final String[] PAIN = {"little", "much", "terrible"};

    private static final Map<String, Float> BEFORE = new HashMap<>();
    private static final Map<String, Integer> WORSE = new HashMap<>();
    /** Parts in pain in the last picture, for the self-test; -1 while the figure is hidden. */
    static int sore = -1;

    /** How much one part hurts, 0 to 1. Nothing gets past a cut spine. */
    static float pain(LivingEntity body, String region) {
        boolean leg = region.endsWith("thigh") || region.endsWith("shin"), arm = region.endsWith("arm");
        if (Vitals.out(body) || (leg || arm || region.equals("chest") || region.equals("belly")) && Vitals.get(body, "spine_neck") >= 0.7f
                || leg && Math.max(Vitals.get(body, "spine_chest"), Vitals.get(body, "spine_waist")) >= 0.7f) return 0;
        var state = Injuries.of(body);
        float skin = 0.35f * of(state, region, "bruise");
        for (String open : new String[] {"cut", "hole", "bite", "burn"}) skin = Math.max(skin, 0.75f * of(state, region, open));
        float bone = of(state, region, "bone"), deep = Math.max(0.5f * of(state, region, "muscle"), bone >= 0.5f ? 0.4f + 0.6f * bone : 0);
        float sick = Math.max(0.8f * of(state, region, "infection"), 0.6f * Math.max(of(state, region, "wither"), of(state, region, "rot")));
        return Math.clamp(Math.max(Math.max(skin, deep), Math.max(sick, 0.6f * of(state, region, "stuck"))), 0, 1);
    }

    private static float of(Map<String, Float> state, String region, String channel) {
        return state.getOrDefault(region + "." + channel, 0f);
    }

    static void tick(Minecraft mc) {
        for (String part : PARTS) {
            float pain = pain(mc.player, part);
            if (pain > BEFORE.getOrDefault(part, 0f) + 0.04f) WORSE.put(part, mc.player.tickCount);
            BEFORE.put(part, pain);
        }
    }

    static void draw(GuiGraphics g, float partial) {
        var mc = Minecraft.getInstance();
        sore = -1;
        if (mc.player == null || mc.options.hideGui || !mc.gameMode.canHurtPlayer()) return;
        sore = 0;
        // Beside the place for the other hand.
        int left = g.guiWidth() / 2 - 91 - 29 - WIDE - 4, top = g.guiHeight() - HIGH - 2;
        boolean out = Vitals.out(mc.player);
        var state = Injuries.of(mc.player);
        float now = mc.player.tickCount + partial;
        piece(g, left, top, 0, 0xFFFFFF);
        for (int i = 0; i < PARTS.size(); i++) {
            String part = PARTS.get(i);
            if (of(state, part, "lost") > 0) continue;
            float pain = pain(mc.player, part);
            if (pain > WORDS[0]) sore++;
            int color = out ? 0x4A5058 : color(pain);
            float flash = 1 - (now - WORSE.getOrDefault(part, -FLASH)) / FLASH;
            if (flash > 0 && flash <= 1) color = mix(color, 0xFFFFFF, flash * 0.8f);
            piece(g, left, top, i + 1, color);
        }
        for (int i = 0; i < PARTS.size(); i++) {
            float bleeds = of(state, PARTS.get(i), "bleed");
            if (bleeds < 0.05f || out) continue;
            // Runs down again and again, faster from a bad wound.
            float fall = (now * (0.02f + 0.05f * bleeds) + i * 0.37f) % 1;
            g.setColor(1, 1, 1, 1 - fall * fall);
            g.blit(PICTURE, left + WOUND[i][0] - 2, top + WOUND[i][1] + (int) (fall * 6), 4, 7, WIDE * 2 * (PARTS.size() + 1) + 10, 0, 20, 36, SHEET * 2, HIGH * 2);
            g.setColor(1, 1, 1, 1);
        }
    }

    private static void piece(GuiGraphics g, int left, int top, int cell, int color) {
        g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1);
        g.blit(PICTURE, left, top, WIDE, HIGH, cell * WIDE * 2, 0, WIDE * 2, HIGH * 2, SHEET * 2, HIGH * 2);
        g.setColor(1, 1, 1, 1);
    }

    /** Pale when well, then yellow, orange and dark red. */
    private static int color(float pain) {
        int[] steps = {0xD6DCE0, 0xF2D857, 0xEE8A33, 0xC81E22};
        float at = Mth.clamp((pain - 0.05f) / 0.75f, 0, 1) * 3;
        int i = Math.min((int) at, 2);
        return mix(steps[i], steps[i + 1], at - i);
    }

    private static int mix(int a, int b, float share) {
        int color = 0;
        for (int shift = 0; shift < 24; shift += 8) color |= (int) Mth.lerp(share, a >> shift & 255, b >> shift & 255) << shift;
        return color;
    }

    /** The same in words, for the panel. */
    static List<Component> lines(LivingEntity body) {
        List<Component> lines = new ArrayList<>();
        var state = Injuries.of(body);
        for (String part : PARTS) {
            if (of(state, part, "lost") > 0) continue;
            var words = new ArrayList<Component>();
            float pain = pain(body, part);
            for (int i = 2; i >= 0 && words.isEmpty(); i--) if (pain > WORDS[i]) words.add(Component.translatable("realhumancraft.feel." + PAIN[i]));
            if (of(state, part, "bleed") > 0.05f) words.add(Component.translatable("realhumancraft.layer.bleed"));
            if (of(state, part, "stuck") > 0) words.add(Component.translatable("realhumancraft.layer.stuck"));
            if (Stuck.of(body).stream().anyMatch(s -> s.sting() && s.region().equals(part))) words.add(Component.translatable("realhumancraft.feel.stinger"));
            if (words.isEmpty()) continue;
            var line = Injuries.name(part).append(": ");
            for (int i = 0; i < words.size(); i++) line.append(i > 0 ? ", " : "").append(words.get(i));
            lines.add(line);
        }
        feel(lines, "breathless", Vitals.get(body, "vital.oxygen") > 0.15f);
        feel(lines, "throat", Vitals.get(body, "vital.throat") > 0.2f || Vitals.get(body, "vital.anaphylaxis") > 0.1f);
        feel(lines, "faint", Vitals.get(body, "vital.blood") > 0.12f);
        feel(lines, "feverish", Vitals.get(body, "vital.fever") > 0.3f);
        feel(lines, "sick", Vitals.sick(body) > 0.15f);
        feel(lines, "hungry", Math.max(Vitals.get(body, "vital.carbs"), Vitals.get(body, "vital.protein")) > 0.6f);
        feel(lines, "thirsty", Vitals.get(body, "vital.water") > 0.5f);
        feel(lines, "tired", Vitals.get(body, "vital.sleep") > 0.6f);
        if (lines.isEmpty()) lines.add(Component.translatable("realhumancraft.feel.well"));
        return lines;
    }

    private static void feel(List<Component> lines, String what, boolean does) {
        if (does) lines.add(Component.translatable("realhumancraft.feel." + what));
    }

    private Feelings() {}
}
