package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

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

    static void sting(LivingEntity body) {
        var anatomy = Anatomy.of(body);
        var regions = anatomy.regions().stream().filter(r -> Vitals.get(body, r + ".lost") == 0).toList();
        if (regions.isEmpty()) return;
        var random = body.getRandom();
        String region = regions.get(random.nextInt(regions.size()));
        // A tiny bruise is the swelling and the red skin, and the body flinches. Armour is no help against a bee.
        Injuries.hit(body, new Injuries.Blow(Injuries.Kind.BLUNT, 0.8f, region, null, null), false);
        var size = body.getDimensions(Pose.STANDING);
        boolean front = random.nextBoolean();
        var point = anatomy.point(anatomy.regions().indexOf(region), new Vec3(0.2 + 0.6 * random.nextFloat(), 0.2 + 0.6 * random.nextFloat(), front ? 1 : 0), size.width(), size.height());
        List<Stuck> all = new ArrayList<>(Stuck.of(body));
        all.add(new Stuck(new ItemStack(Stuck.STINGER), region, point, new Vec3(0, 0, front ? -1 : 1), DEPTH, true, false));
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

    private Stings() {}
}
