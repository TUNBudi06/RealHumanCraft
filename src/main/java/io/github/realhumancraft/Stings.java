package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A bee leaves its stinger behind: a little venom, more while it stays in, and for a few people an allergy. */
final class Stings {
    /** Venom that goes in at once, and what one stinger still pumps in over the next minute or two. */
    private static final float VENOM = 0.045f, SAC = 0.045f;
    /** Blocks under the skin; no arrow sits this high. */
    static final float DEPTH = 0.02f;
    /** Swelling of the throat from one sting in the face or neck. */
    private static final float THROAT = 0.5f;
    /** When someone was stung, so that Minecraft's poison for the same sting isn't counted again. */
    private static final Map<LivingEntity, Long> STUNG = new WeakHashMap<>();

    /** Until when a sting still itches, and when the next gesture may come. */
    private static final Map<LivingEntity, Long> ITCHES = new WeakHashMap<>(), NEXT = new WeakHashMap<>();
    private static final int ITCH = 20 * 180;

    /** A free hand beats at an angry bee by the face, and scratches a sting for a while after it. Returns what it did, or "". Only seen. */
    static String gestures(ServerPlayer player) {
        long now = player.level().getGameTime();
        if (now % 5 != 0 || now < NEXT.getOrDefault(player, 0L) || !handsFree(player)) return "";
        var eyes = player.getEyePosition();
        String what = !player.level().getEntitiesOfClass(Bee.class, player.getBoundingBox().inflate(2), bee -> bee.isAngry() && bee.position().distanceTo(eyes) <= 2).isEmpty() ? "swat"
                : now < ITCHES.getOrDefault(player, 0L) ? "scratch" : "";
        if (what.isEmpty()) return what;
        NEXT.put(player, now + 120 + player.getRandom().nextInt(80));
        Vitals.react(player, what);
        return what;
    }

    private static boolean handsFree(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !Vitals.down(player) && !Vitals.out(player) && !player.isUsingItem() && !player.swinging && !Actions.busy(player)
                && Carry.by(player) == null && Conveyance.of(player) == null && Wheelchair.arms(player) > 0;
    }

    static void sting(LivingEntity body) {
        var anatomy = Anatomy.of(body);
        var regions = anatomy.regions().stream().filter(r -> Vitals.get(body, r + ".lost") == 0).toList();
        if (regions.isEmpty()) return;
        var random = body.getRandom();
        String region = regions.get(random.nextInt(regions.size()));
        // A tiny bruise is the swelling and the red skin, and the body flinches. Armour is no help against a bee.
        var hit = Injuries.hit(body, new Injuries.Blow(Injuries.Kind.BLUNT, 0.8f, region, null, null), false);
        if (hit == null) return;
        if (body instanceof Player) ITCHES.put(body, body.level().getGameTime() + ITCH);
        // The stinger sits where the skin swells.
        region = hit.region();
        var size = body.getDimensions(Pose.STANDING);
        var point = anatomy.point(anatomy.regions().indexOf(region), hit.entry(), size.width(), size.height());
        List<Stuck> all = new ArrayList<>(Stuck.of(body));
        all.add(new Stuck(new ItemStack(Stuck.STINGER), region, point, hit.way(), DEPTH, true, false));
        Stuck.cut(all);
        Stuck.set(body, all);
        Journal.note(body, "note.sting", Injuries.name(region));
        if (!(body instanceof Player player)) return;
        STUNG.put(player, player.level().getGameTime());
        Map<String, Float> state = Injuries.copy(Injuries.of(player));
        more(state, "vital.venom", VENOM);
        more(state, "vital.stinger", SAC);
        state.merge("vital.pain", 0.1f, (a, b) -> Math.min(Math.max(a, 0.6f), a + b));
        if (region.equals("head") || region.equals("neck")) more(state, "vital.throat", THROAT);
        float allergy = allergy(player);
        if (allergy > 0) {
            if (!state.containsKey("vital.allergy")) Journal.note(player, "note.allergy");
            state.merge("vital.allergy", allergy, Math::max);
        }
        player.setData(Injuries.STATE, state);
    }

    private static void more(Map<String, Float> state, String key, float by) {
        state.merge(key, by, (a, b) -> Math.min(1, a + b));
    }

    /** 0 for most people, 0.5 for a mild allergy, 1 for one that kills. The same person in the same world always gets the same. */
    static float allergy(Player player) {
        if (!(player.level() instanceof ServerLevel level)) return 0;
        UUID id = player.getUUID();
        long h = level.getServer().overworld().getSeed() ^ id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 32);
        h = (h ^ h >>> 30) * 0xbf58476d1ce4e5b9L;
        h = (h ^ h >>> 27) * 0x94d049bb133111ebL;
        h ^= h >>> 31;
        if ((h >>> 11) * 0x1p-53 * 100 >= ServerConfig.BEE_ALLERGY.get()) return 0;
        return (h & 1) == 0 ? 0.5f : 1;
    }

    static boolean justStung(LivingEntity body) {
        Long at = STUNG.remove(body);
        return at != null && at == body.level().getGameTime();
    }

    /** One stinger came out: what it still held stays out of the body. */
    static void pulled(LivingEntity body) {
        long left = Stuck.of(body).stream().filter(Stuck::sting).count();
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        state.computeIfPresent("vital.stinger", (k, v) -> left == 0 ? null : v * left / (left + 1));
        body.setData(Injuries.STATE, state);
    }

    /** An auto-injector in the thigh: the same adrenaline as the syringe, all at once and with no skill. */
    static void injected(LivingEntity body) {
        var state = Injuries.copy(Injuries.of(body));
        state.put("vital.adrenaline", Math.min(1, state.getOrDefault("vital.adrenaline", 0f) + 1));
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
        body.level().playSound(null, body.blockPosition(), net.minecraft.sounds.SoundEvents.CROSSBOW_LOADING_END.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.8f);
    }

    /** Cream on the stings: no more itching, and the swelling of the skin goes down a little. */
    static void soothe(LivingEntity body) {
        ITCHES.remove(body);
        var state = Injuries.copy(Injuries.of(body));
        state.computeIfPresent("vital.pain", (k, v) -> Math.max(0, v - 0.05f));
        state.computeIfPresent("vital.throat", (k, v) -> v * 0.8f);
        body.setData(Injuries.STATE, state);
    }

    private Stings() {}
}
