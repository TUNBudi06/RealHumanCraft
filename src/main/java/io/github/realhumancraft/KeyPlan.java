package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every key of the mod and every vanilla key it gives a meaning, by the situation in which it means that: the plan
 * docs/tombol.md shows and KeyTests holds the mod to. Nothing client-side here, so the server's tests can read it.
 * The mod's own keys take their defaults from {@link #DEFAULTS}.
 */
final class KeyPlan {
    /** GLFW key codes of the mod's defaults, by the name of the key (key.realhumancraft.NAME). -1 is unbound. */
    static final Map<String, Integer> DEFAULTS = new LinkedHashMap<>();
    /** The same for the keys of the body screen. */
    static final Map<String, Integer> SCREEN = new LinkedHashMap<>();
    /** The part of Controls each key is listed under: key.categories.realhumancraft.GROUP. */
    static final Map<String, String> GROUPS = new LinkedHashMap<>();

    static {
        DEFAULTS.put("body", 71); // G
        DEFAULTS.put("grab", 71); // G
        DEFAULTS.put("face", 71); // G
        DEFAULTS.put("lie", 90); // Z
        DEFAULTS.put("prone", 86); // V
        DEFAULTS.put("watch", 66); // B
        DEFAULTS.put("guard", 82); // R
        DEFAULTS.put("stance", -1);
        DEFAULTS.put("panel", 296); // F7
        DEFAULTS.put("pick_item", 88); // X
        // Keys of the body screen: they only work while it is open, when no key of the world does.
        SCREEN.put("screen_next", 258); // Tab
        SCREEN.put("screen_choose", 257); // Enter
        SCREEN.put("screen_again", 82); // R
        SCREEN.put("screen_turn_round", 66); // B
        SCREEN.put("screen_turn_over", 84); // T
        SCREEN.put("screen_mark", 78); // N
        SCREEN.put("screen_reset", 48); // 0
        SCREEN.put("screen_hide", 72); // H
        SCREEN.put("screen_left", 263);
        SCREEN.put("screen_right", 262);
        SCREEN.put("screen_up", 265);
        SCREEN.put("screen_down", 264);
        for (var name : new String[] {"body", "grab", "face", "pick_item"}) GROUPS.put(name, "hands");
        for (var name : new String[] {"lie", "prone", "watch"}) GROUPS.put(name, "body");
        for (var name : new String[] {"guard", "stance"}) GROUPS.put(name, "fight");
        GROUPS.put("panel", "engine");
        for (var name : SCREEN.keySet()) GROUPS.put(name, "screen");
    }

    static int key(String name) {
        return DEFAULTS.containsKey(name) ? DEFAULTS.get(name) : SCREEN.get(name);
    }

    static String category(String name) {
        return "key.categories.realhumancraft." + GROUPS.get(name);
    }

    /** Held with the key: nothing, sneak, sprint. */
    enum With { NONE, SNEAK, SPRINT }

    /**
     * One meaning of a key.
     *
     * @param context  the situation, as docs/tombol.md names it
     * @param key      the mod's key by name, or a vanilla one as "vanilla:attack", "vanilla:use", "vanilla:sneak" and so on
     * @param order    among meanings of one key in one situation, the one with the lowest order that is possible wins;
     *                 two with the same order on the same key in the same situation would be a clash
     */
    record Use(String context, String action, String key, With with, int order) {}

    static final List<Use> ALL = new ArrayList<>();

    private static void use(String context, String action, String key, With with, int order) {
        ALL.add(new Use(context, action, key, with, order));
    }

    static {
        // On one's feet with free hands. The mod's G actions, in the order Keys.ALL tries them.
        String free = "free";
        use(free, "put_down", "body", With.NONE, 0);
        use(free, "pull_weapon", "grab", With.NONE, 1);
        use(free, "pull", "grab", With.NONE, 2);
        use(free, "snap", "grab", With.SNEAK, 2);
        use(free, "grab", "body", With.NONE, 4);
        use(free, "drag", "body", With.NONE, 5);
        use(free, "wipe", "face", With.NONE, 8);
        use(free, "bag", "body", With.NONE, 12);
        use(free, "lie", "lie", With.NONE, 0);
        use(free, "sit", "lie", With.SNEAK, 0);
        use(free, "prone", "prone", With.NONE, 0);
        use(free, "watch", "watch", With.NONE, 0);
        use(free, "panel", "panel", With.NONE, 0);
        use(free, "take_item", "pick_item", With.NONE, 0);
        use(free, "auto_pickup", "pick_item", With.SNEAK, 0);
        use(free, "guard", "guard", With.NONE, 0);
        use(free, "stance", "stance", With.NONE, 0);
        use(free, "aim_throw", "vanilla:use", With.NONE, 5);
        use(free, "treat", "vanilla:use", With.NONE, 6);
        use(free, "examine", "vanilla:use", With.SNEAK, 6);
        use(free, "uv_lamp_on_off_or_battery_in", "vanilla:use", With.NONE, 7);
        use(free, "put_out_or_light_a_lamp", "vanilla:use", With.SNEAK, 8);

        // Holding someone: their own key of the mod, and the vanilla keys the hold takes over.
        String holding = "holding";
        use(holding, "open_wheel_or_tap_to_let_go", "body", With.NONE, 4);
        use(holding, "strike_or_choke", "vanilla:attack", With.NONE, 0);
        use(holding, "throw_body", "vanilla:use", With.NONE, 0);
        use(holding, "tie", "vanilla:use", With.NONE, 1);
        use(holding, "take_down", "vanilla:sneak", With.NONE, 0);
        use(holding, "watch", "watch", With.NONE, 0);
        use(holding, "panel", "panel", With.NONE, 0);

        // The wheel of choices over someone held, while the key that opened it is down.
        String wheel = "grab_wheel";
        use(wheel, "point", "fixed:mouse", With.NONE, 0);
        use(wheel, "do_it_on_release", "body", With.NONE, 0);
        use(wheel, "do_it", "vanilla:attack", With.NONE, 0);
        use(wheel, "cancel", "vanilla:use", With.NONE, 0);
        use(wheel, "cancel_esc", "fixed:escape", With.NONE, 0);

        // Someone who gave up, is down or is held, and the rope, cuffs, key or blade in hand; or someone already tied.
        String tying = "tying_someone";
        use(tying, "tie_or_cuff_behind", "vanilla:use", With.NONE, 0);
        use(tying, "tie_or_cuff_in_front", "vanilla:use", With.SNEAK, 0);
        use(tying, "tie_feet", "vanilla:use", With.NONE, 1);
        use(tying, "unlock_cuffs", "vanilla:use", With.NONE, 2);
        use(tying, "cut_rope", "vanilla:use", With.SNEAK, 3);
        use(tying, "lead_or_leave", "vanilla:use", With.NONE, 4);
        use(tying, "untie", "vanilla:use", With.SNEAK, 4);
        use(tying, "tie_to_fence_post", "vanilla:use", With.SNEAK, 5);
        use(tying, "hood_with_sack", "vanilla:use", With.NONE, 6);
        use(tying, "take_sack_off", "vanilla:use", With.SNEAK, 1);
        use(tying, "frisk", "body", With.SNEAK, 0);

        String held = "held";
        use(held, "struggle_free", "vanilla:attack", With.NONE, 0);
        use(held, "break_free", "vanilla:sneak", With.NONE, 0);

        String wrestling = "wrestling";
        use(wrestling, "punch", "vanilla:attack", With.NONE, 0);
        use(wrestling, "get_up_or_break_free", "vanilla:jump", With.NONE, 0);
        use(wrestling, "get_up_or_wriggle", "vanilla:sneak", With.NONE, 0);

        String carrying = "carrying";
        use(carrying, "shoulder_or_put_down", "body", With.NONE, 0);
        use(carrying, "let_go", "body", With.SNEAK, 0);
        use(carrying, "throw_or_let_go", "vanilla:attack", With.NONE, 0);
        use(carrying, "lay_body", "vanilla:use", With.NONE, 0);

        String aiming = "aiming_a_throw";
        use(aiming, "throw_now", "vanilla:attack", With.NONE, 0);
        use(aiming, "cancel", "vanilla:use", With.NONE, 0);

        String guarding = "guarding";
        use(guarding, "parry", "vanilla:attack", With.NONE, 0);
        use(guarding, "dodge_back", "vanilla:back", With.NONE, 0);
        use(guarding, "dodge_left", "vanilla:left", With.NONE, 0);
        use(guarding, "dodge_right", "vanilla:right", With.NONE, 0);

        String prone = "prone";
        use(prone, "rise", "prone", With.NONE, 0);
        use(prone, "roll_left", "vanilla:left", With.NONE, 0);
        use(prone, "roll_right", "vanilla:right", With.NONE, 0);

        String ledge = "hanging_from_a_ledge";
        use(ledge, "climb_up", "vanilla:jump", With.NONE, 0);
        use(ledge, "drop_off", "vanilla:sneak", With.NONE, 0);
        use(ledge, "shuffle_left", "vanilla:left", With.NONE, 0);
        use(ledge, "shuffle_right", "vanilla:right", With.NONE, 0);

        String sitting = "sitting";
        use(sitting, "stand_up", "lie", With.NONE, 0);

        String ghost = "ghost";
        use(ghost, "float_up", "vanilla:jump", With.NONE, 0);
        use(ghost, "float_down", "vanilla:sneak", With.NONE, 0);

        // The body screen has its own keys while it is open; nothing else reaches the world then.
        String screen = "body_screen";
        for (var k : new String[][] {{"close", "fixed:escape"}, {"close_inventory", "vanilla:inventory"}, {"pin_or_choose", "screen_choose"}, {"next_choice", "screen_next"},
                {"choose_1_to_9", "vanilla:hotbar_1-9"}, {"repeat_region", "screen_again"}, {"turn_round", "screen_turn_round"}, {"turn_over", "screen_turn_over"},
                {"note", "screen_mark"}, {"reset_view", "screen_reset"}, {"hide", "screen_hide"}, {"pan_left", "screen_left"}, {"pan_right", "screen_right"},
                {"pan_up", "screen_up"}, {"pan_down", "screen_down"}}) use(screen, k[0], k[1], With.NONE, 0);
        // A step of a treatment inside the screen: its own keys and the walking keys for the same.
        String step = "treatment_step";
        use(step, "good_enough", "screen_choose", With.NONE, 0);
        use(step, "tighten", "screen_up", With.NONE, 0);
        use(step, "tighten_walk", "vanilla:forward", With.NONE, 0);
        use(step, "loosen", "screen_down", With.NONE, 0);
        use(step, "loosen_walk", "vanilla:back", With.NONE, 0);
        use(step, "close", "fixed:escape", With.NONE, 1);
    }

    /** Two meanings that the same press in the same situation could have, described; empty when there are none. */
    static List<String> clashes() {
        List<String> found = new ArrayList<>();
        for (int i = 0; i < ALL.size(); i++) {
            for (int j = i + 1; j < ALL.size(); j++) {
                var a = ALL.get(i);
                var b = ALL.get(j);
                if (!a.context.equals(b.context) || a.with != b.with || a.order != b.order) continue;
                if (a.key.equals(b.key) || sameDefault(a.key, b.key)) found.add(a.context + ": " + a.action + " and " + b.action + " on " + a.key + (a.with == With.NONE ? "" : " with " + a.with));
            }
        }
        // A meaning taken with sneak held is one that sneaking itself already has, where sneaking does something.
        for (var a : ALL) {
            if (a.with != With.SNEAK) continue;
            for (var b : ALL) if (b.context.equals(a.context) && b.key.equals("vanilla:sneak")) found.add(a.context + ": " + a.action + " needs sneak, which already means " + b.action);
        }
        return found;
    }

    private static boolean sameDefault(String a, String b) {
        Integer x = DEFAULTS.containsKey(a) ? DEFAULTS.get(a) : SCREEN.get(a), y = DEFAULTS.containsKey(b) ? DEFAULTS.get(b) : SCREEN.get(b);
        return x != null && y != null && x >= 0 && x.equals(y);
    }

    /** Vanilla's own default keys, as GLFW codes, that the mod's defaults must leave alone. */
    static final int[] VANILLA = {87, 65, 83, 68, 32, 340, 341, 69, 81, 70, 84, 47, 76, 258, 290, 291, 292, 294, 300, 49, 50, 51, 52, 53, 54, 55, 56, 57, 80};

    static List<String> onVanilla() {
        List<String> found = new ArrayList<>();
        DEFAULTS.forEach((name, code) -> {
            for (int v : VANILLA) if (code == v) found.add(name + " is on a key of Minecraft's own");
        });
        return found;
    }

    /** The choices of GrabWheel, as its slots name them (and the choke that strike becomes in a neck lock). */
    static final List<String> WHEEL = List.of("let_go", "strike", "tear_head", "tear_right_arm", "tear_right_leg", "take_down", "tear_left_leg", "tear_left_arm", "throw",
            "choke", "choke_stop");

    /**
     * The keys that texts name, as the player has bound them, in this order: use (%1$s), sneak (%2$s), attack (%3$s)
     * and the mod's body key (%4$s). Resolved where the text is shown, so a changed key shows changed.
     */
    static Object[] keys(Object... before) {
        var all = new Object[before.length + 4];
        System.arraycopy(before, 0, all, 0, before.length);
        int i = before.length;
        all[i] = net.minecraft.network.chat.Component.keybind("key.use");
        all[i + 1] = net.minecraft.network.chat.Component.keybind("key.sneak");
        all[i + 2] = net.minecraft.network.chat.Component.keybind("key.attack");
        all[i + 3] = net.minecraft.network.chat.Component.keybind("key.realhumancraft.body");
        return all;
    }

    /** Every key of the mod, the world's and the screen's. */
    static List<String> names() {
        List<String> all = new ArrayList<>(DEFAULTS.keySet());
        all.addAll(SCREEN.keySet());
        return all;
    }

    private KeyPlan() {}
}
