package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * An arrow or trident that stays in the body.
 *
 * @param point   where it went in, in blocks from the feet: x to the body's left, y up, z to its front
 * @param way     the way it flew, in the same directions
 * @param depth   how far the tip is under the skin, in blocks
 * @param whole   false once the shaft is off and only the tip is left
 * @param returns false for arrows nobody could have picked up, such as a skeleton's
 */
record Stuck(ItemStack item, String region, Vec3 point, Vec3 way, float depth, boolean whole, boolean returns) {
    private static final Codec<Stuck> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("item").forGetter(Stuck::item), Codec.STRING.fieldOf("region").forGetter(Stuck::region),
            Vec3.CODEC.fieldOf("point").forGetter(Stuck::point), Vec3.CODEC.fieldOf("way").forGetter(Stuck::way),
            Codec.FLOAT.fieldOf("depth").forGetter(Stuck::depth), Codec.BOOL.fieldOf("whole").forGetter(Stuck::whole),
            Codec.BOOL.fieldOf("returns").forGetter(Stuck::returns)).apply(i, Stuck::new));
    static final AttachmentType<List<Stuck>> STUCK = AttachmentType.<List<Stuck>>builder(() -> List.of())
            .serialize(Save.numbered(CODEC.listOf())).sync(ByteBufCodecs.fromCodecWithRegistries(CODEC.listOf())).build();
    /** An iron golem in a siege would otherwise carry hundreds. */
    private static final int MOST = 24;

    /** What a blow leaves behind if it doesn't go through. */
    record Arrow(ItemStack item, boolean returns) {
        /** Null when nothing can stay behind. */
        static Arrow of(DamageSource source) {
            if (!(source.getDirectEntity() instanceof AbstractArrow arrow) || arrow.getPierceLevel() > 0) return null;
            var item = arrow.getPickupItemStackOrigin().copyWithCount(1);
            // A loyal trident comes back by itself.
            if (item.isEmpty() || EnchantmentHelper.has(item, EnchantmentEffectComponents.TRIDENT_RETURN_ACCELERATION)) return null;
            return new Arrow(item, arrow.pickup == AbstractArrow.Pickup.ALLOWED);
        }
    }

    static List<Stuck> of(LivingEntity body) {
        return body.getExistingData(STUCK).orElse(List.of());
    }

    /** After a blow with an arrow: it stays, or falls to the ground behind the body. */
    static void land(LivingEntity body, Anatomy anatomy, Arrow arrow, Injuries.Result result, float damage) {
        if (result.through()) {
            if (arrow.returns) body.spawnAtLocation(arrow.item.copy(), body.getBbHeight() * 0.5f);
            return;
        }
        float[] box = anatomy.box(anatomy.regions().indexOf(result.region()));
        double w = body.getBbWidth(), h = body.getBbHeight();
        var e = result.entry();
        var point = new Vec3((box[0] + e.x * (box[3] - box[0])) * w, (box[1] + e.y * (box[4] - box[1])) * h, (box[2] + e.z * (box[5] - box[2])) * w);
        List<Stuck> all = new ArrayList<>(of(body));
        all.add(new Stuck(arrow.item, result.region(), point, result.way(), Math.clamp(0.06f + damage * 0.015f, 0.08f, 0.3f), true, arrow.returns));
        if (all.size() > MOST) all.removeFirst();
        set(body, all);
    }

    /** Thrown tridents bounce off in Minecraft; one that stays in the body must not also lie on the ground. */
    static void takeTrident(DamageSource source) {
        if (source.getDirectEntity() instanceof ThrownTrident t) t.discard();
    }

    /** Also notes for each region that something is in it, which is what the body feels. */
    static void set(LivingEntity body, List<Stuck> all) {
        Map<String, Float> state = new HashMap<>(Injuries.of(body));
        state.keySet().removeIf(k -> k.endsWith(".stuck"));
        for (var s : all) state.merge(s.region + ".stuck", s.whole ? 1f : 0.5f, Math::max);
        body.setData(Injuries.STATE, state);
        if (all.isEmpty()) body.removeData(STUCK);
        else body.setData(STUCK, List.copyOf(all));
        Vitals.watch(body);
    }

    /** Drops what was in a limb that is gone. */
    static void loseWith(LivingEntity body) {
        var all = of(body);
        var kept = all.stream().filter(s -> Vitals.get(body, s.region + ".lost") == 0).toList();
        if (kept.size() < all.size()) set(body, kept);
    }
}
