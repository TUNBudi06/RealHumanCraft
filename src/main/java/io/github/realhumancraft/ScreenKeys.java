package io.github.realhumancraft;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * The keys of the body screen and of a treatment's steps in it, each one changeable in Controls like any other. They
 * only count while a screen is open, so they may share a key with one of the world's.
 */
final class ScreenKeys {
    static final Map<String, KeyMapping> ALL = new LinkedHashMap<>();

    static {
        for (var name : KeyPlan.SCREEN.keySet()) {
            ALL.put(name, new KeyMapping("key.realhumancraft." + name, KeyConflictContext.GUI, InputConstants.Type.KEYSYM, KeyPlan.key(name), KeyPlan.category(name)));
        }
    }

    static final KeyMapping NEXT = ALL.get("screen_next"), CHOOSE = ALL.get("screen_choose"), AGAIN = ALL.get("screen_again"), TURN_ROUND = ALL.get("screen_turn_round"),
            TURN_OVER = ALL.get("screen_turn_over"), MARK = ALL.get("screen_mark"), RESET = ALL.get("screen_reset"), HIDE = ALL.get("screen_hide"),
            LEFT = ALL.get("screen_left"), RIGHT = ALL.get("screen_right"), UP = ALL.get("screen_up"), DOWN = ALL.get("screen_down");

    static void register(RegisterKeyMappingsEvent e) {
        ALL.values().forEach(e::register);
    }

    /** Whether a key pressed in a screen is this one; the Enter of the number pad counts as Enter. */
    static boolean is(KeyMapping mapping, int key, int scan) {
        if (mapping.isActiveAndMatches(InputConstants.getKey(key, scan))) return true;
        return key == GLFW.GLFW_KEY_KP_ENTER && mapping.getKey().getType() == InputConstants.Type.KEYSYM && mapping.getKey().getValue() == GLFW.GLFW_KEY_ENTER;
    }

    /** One of the number keys of the hotbar, 0 to 8, or -1. */
    static int number(int key, int scan) {
        var slots = net.minecraft.client.Minecraft.getInstance().options.keyHotbarSlots;
        for (int i = 0; i < slots.length; i++) if (slots[i].isActiveAndMatches(InputConstants.getKey(key, scan))) return i;
        return -1;
    }

    /** What the key is bound to now, as the player set it. */
    static Component name(KeyMapping mapping) {
        return mapping.getTranslatedKeyMessage();
    }

    private ScreenKeys() {}
}
