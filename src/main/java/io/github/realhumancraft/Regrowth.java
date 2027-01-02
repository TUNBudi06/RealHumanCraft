package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Magic that gives back what was cut off. Instant Health grows back one lost limb; an enchanted golden apple grows
 * back every one and heals the whole body, scars and all. A limb grows from the stump outwards, one part a second,
 * and a prosthetic on it comes off. The server option magicHealing off leaves potions and apples as the game has
 * them, with nothing grown back.
 */
public final class Regrowth {
    /** What is still to grow on each body, by limb: the parts yet to come back. */
    private static final Map<LivingEntity, List<String>> GROWING = new WeakHashMap<>();
    /** When each body last drank, so one potion grows one limb however it is applied. */
    private static final Map<LivingEntity, Long> LAST = new WeakHashMap<>();
    private static final int EVERY = 20;
    private static final List<String> HEALED = List.of("vital.blood", "vital.pain", "vital.trauma", "vital.hurt", "vital.fever", "vital.zombie", "vital.venom",
            "vital.nausea", "vital.weak", "vital.numb", "vital.sepsis", "vital.concussion", "vital.out", "vital.bites", "vital.anaphylaxis", "vital.throat", "vital.oxygen");

    /** Instant Health took effect on it. */
    public static void healed(LivingEntity body) {
        if (body.level().isClientSide || !ServerConfig.MAGIC_HEALING.get() || Bodies.of(body) == Bodies.Kind.UNDEAD) return;
        long now = body.level().getGameTime();
        Long last = LAST.put(body, now);
        if (last != null && now - last < 5) return;
        var roots = roots(body);
        if (!roots.isEmpty()) grow(body, roots.subList(0, 1));
    }

    /** An enchanted golden apple: every limb back and the whole body healed. */
    static void whole(LivingEntity body) {
        if (body.level().isClientSide || !ServerConfig.MAGIC_HEALING.get()) return;
        var anatomy = Anatomy.of(body);
        if (anatomy == null) return;
        var state = Injuries.copy(Injuries.of(body));
        // Wounds, broken bones, the organs and the blood; the limbs themselves grow, below.
        state.keySet().removeIf(k -> !k.endsWith(".lost") && !k.endsWith(Prosthetics.KEY) && !k.endsWith(".brace") && !k.startsWith("vital.") || HEALED.contains(k));
        body.setData(Injuries.STATE, state);
        body.removeData(Marks.MARKS);
        Vitals.watch(body);
        grow(body, roots(body));
    }

    /** The lost parts whose own root is still there: where a limb comes off. */
    static List<String> roots(LivingEntity body) {
        var anatomy = Anatomy.of(body);
        if (anatomy == null) return List.of();
        var state = Injuries.of(body);
        List<String> roots = new ArrayList<>();
        var regions = anatomy.regions();
        for (int i = 0; i < regions.size(); i++) {
            int parent = (int) anatomy.inner()[i];
            boolean lost = state.getOrDefault(regions.get(i) + ".lost", 0f) > 0;
            boolean under = parent >= 0 && state.getOrDefault(regions.get(parent) + ".lost", 0f) > 0;
            if (lost && !under) roots.add(regions.get(i));
        }
        return roots;
    }

    private static void grow(LivingEntity body, List<String> roots) {
        var anatomy = Anatomy.of(body);
        if (anatomy == null || roots.isEmpty()) return;
        var queue = GROWING.computeIfAbsent(body, k -> new ArrayList<>());
        // Outward from the stump: a part after the one it hangs on.
        Set<String> taken = new HashSet<>(roots);
        for (var root : roots) if (!queue.contains(root)) queue.add(root);
        for (int added = 1; added > 0; ) {
            added = 0;
            for (int i = 0; i < anatomy.regions().size(); i++) {
                var region = anatomy.regions().get(i);
                int parent = (int) anatomy.inner()[i];
                if (parent < 0 || taken.contains(region) || !taken.contains(anatomy.regions().get(parent)) || Injuries.of(body).getOrDefault(region + ".lost", 0f) <= 0) continue;
                taken.add(region);
                queue.add(region);
                added++;
            }
        }
    }

    /** Once a tick on the server: each growing body gets its next part once a second. */
    static void tick(ServerLevel level) {
        if (GROWING.isEmpty() || level.getGameTime() % EVERY != 0) return;
        for (var it = GROWING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            var body = e.getKey();
            if (body.level() != level) continue;
            if (!body.isAlive() || e.getValue().isEmpty()) {
                it.remove();
                continue;
            }
            step(body);
        }
    }

    /** The next part of what grows on it comes back. */
    static void step(LivingEntity body) {
        var queue = GROWING.get(body);
        if (queue != null && !queue.isEmpty()) back(body, queue.removeFirst());
    }

    /** One part back, whole: nothing of the old wound on it, and a prosthetic there falls off. */
    static void back(LivingEntity body, String region) {
        var state = Injuries.copy(Injuries.of(body));
        var peg = state.get(region + Prosthetics.KEY);
        if (peg != null) body.spawnAtLocation(new ItemStack(Prosthetics.item(Prosthetics.leg(region), Math.round(peg))));
        state.keySet().removeIf(k -> k.startsWith(region + "."));
        body.setData(Injuries.STATE, state);
        var grafts = new ArrayList<>(Grafts.of(body));
        if (grafts.removeIf(g -> g.region().equals(region))) {
            if (grafts.isEmpty()) body.removeData(Grafts.GRAFTS);
            else body.setData(Grafts.GRAFTS, List.copyOf(grafts));
        }
        Vitals.watch(body);
        if (body.level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.HAPPY_VILLAGER, body.getX(), body.getY() + body.getBbHeight() * 0.5, body.getZ(), 8, 0.3, 0.4, 0.3, 0);
    }

    /** Whether anything is still growing on it. */
    static boolean growing(LivingEntity body) {
        var queue = GROWING.get(body);
        return queue != null && !queue.isEmpty();
    }

    private Regrowth() {}
}
