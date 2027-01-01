package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Artificial legs and arms on a stump. The topmost missing region of the limb carries the grade, 1 wood or 2 iron; how
 * well it does is worked out in native/motion/src/gait.rs.
 */
final class Prosthetics {
    static final String KEY = ".prosthetic";
    /** How far a wearer is used to them, 0 to 1. */
    static final String ADAPT = "vital.adapt";
    /** A blow of this much of 20 health points knocks one about, and the chance that it breaks or comes off. */
    private static final float HARD = 8, BREAKS = 0.4f, COMES_OFF = 0.25f;

    static final class Prosthetic extends Things.Treatment {
        final boolean leg;
        final int grade;

        Prosthetic(boolean leg, int grade) {
            super(leg ? Actions.Kind.PROSTHETIC_LEG : Actions.Kind.PROSTHETIC_ARM, new Item.Properties().stacksTo(1));
            this.leg = leg;
            this.grade = grade;
        }
    }

    static final Item WOODEN_LEG = new Prosthetic(true, 1), IRON_LEG = new Prosthetic(true, 2), WOODEN_ARM = new Prosthetic(false, 1), IRON_ARM = new Prosthetic(false, 2);

    static Item item(boolean leg, int grade) {
        return leg ? grade > 1 ? IRON_LEG : WOODEN_LEG : grade > 1 ? IRON_ARM : WOODEN_ARM;
    }

    static boolean leg(String region) {
        return region.endsWith("thigh") || region.endsWith("shin");
    }

    static boolean on(LivingEntity body, String region) {
        return Vitals.get(body, region + KEY) > 0;
    }

    /** The grade on a limb such as "left_arm" or "right_leg", or 0. */
    static int grade(Map<String, Float> state, String side, boolean leg) {
        return Math.round(Math.max(state.getOrDefault(side + (leg ? "_thigh" : "_upper_arm") + KEY, 0f), state.getOrDefault(side + (leg ? "_shin" : "_forearm") + KEY, 0f)));
    }

    static boolean any(Map<String, Float> state) {
        for (var key : state.keySet()) if (key.endsWith(KEY)) return true;
        return false;
    }

    /** Whether a prosthetic of this kind belongs on this region, healed or not. */
    static boolean takes(LivingEntity body, String region, boolean leg) {
        if (leg ? !leg(region) : !region.endsWith("_arm") && !region.endsWith("forearm")) return false;
        return Actions.flesh(body) && Gait.likePerson(body) && !on(body, region) && Grafts.stump(body, region);
    }

    /** Grown over: nothing open, bleeding or tied off. */
    static boolean healed(LivingEntity body, String region) {
        return Vitals.get(body, region + ".lost") <= Vitals.GROWN_OVER && Vitals.get(body, region + ".bleed") <= 0.02f && Vitals.get(body, region + ".tourniquet") == 0;
    }

    /** The regions that carry one. */
    static List<String> worn(Map<String, Float> state) {
        List<String> all = new ArrayList<>(0);
        for (var key : state.keySet()) if (key.endsWith(KEY)) all.add(key.substring(0, key.length() - KEY.length()));
        return all;
    }

    /** For a blow, a prosthetic is there to be hit like the flesh it stands for. */
    static boolean hides(List<String> worn, String key) {
        return !worn.isEmpty() && key.endsWith(".lost") && worn.contains(key.substring(0, key.length() - 5));
    }

    /**
     * After a blow: what it did to wood and iron is taken back, and one comes off when the rest of its limb is cut off or
     * when it is hit very hard.
     */
    static void afterHit(LivingEntity body, Anatomy anatomy, Map<String, Float> before, Map<String, Float> after, String hit, float damage) {
        var worn = worn(before);
        for (String region : worn) {
            boolean leg = leg(region);
            String side = region.startsWith("left_") ? "left" : "right";
            for (String key : anatomy.keys()) {
                if (!key.startsWith(region + ".") && !key.equals("artery_" + (leg ? "thigh_" : "arm_") + side)) continue;
                if (before.containsKey(key)) after.put(key, before.get(key));
                else after.remove(key);
            }
            int at = anatomy.regions().indexOf(region), inner = (int) anatomy.inner()[at], grade = Math.round(before.get(region + KEY));
            boolean cut = inner >= 0 && anatomy.parts().get(inner).equals(anatomy.parts().get(at)) && after.containsKey(anatomy.regions().get(inner) + ".lost");
            boolean knocked = region.equals(hit) && damage >= HARD && body.getRandom().nextFloat() < (grade > 1 ? COMES_OFF : BREAKS);
            if (region.equals(hit)) Actions.sound(body, grade > 1 ? SoundEvents.ZOMBIE_ATTACK_IRON_DOOR : SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR);
            if (!cut && !knocked) continue;
            after.remove(region + KEY);
            // Wood gives way; iron only comes loose.
            if (knocked && !cut && grade == 1) {
                Actions.sound(body, SoundEvents.ITEM_BREAK);
                body.spawnAtLocation(new ItemStack(Items.STICK, 2));
            } else body.spawnAtLocation(new ItemStack(item(leg, grade)));
        }
    }

    /**
     * Whoever does not come back with them leaves them behind. A player's stay on until they are brought back to life in
     * the same body or respawn in a new one: see {@link #leftBehind}.
     */
    static void died(LivingEntity body) {
        if (!(body instanceof Player)) leave(body);
    }

    /** A player who respawns in a new, healthy body leaves them with the old one. */
    static void leftBehind(Player old) {
        leave(old);
    }

    private static void leave(LivingEntity body) {
        var state = Injuries.of(body);
        if (!any(state)) return;
        var after = Injuries.copy(state);
        for (String region : worn(state)) {
            body.spawnAtLocation(new ItemStack(item(leg(region), Math.round(state.get(region + KEY)))));
            after.remove(region + KEY);
        }
        body.setData(Injuries.STATE, after);
    }

    private Prosthetics() {}
}
