package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * An arrow, trident or stinger that stays in the body.
 *
 * @param point   where it went in, in blocks from the feet: x to the body's left, y up, z to its front
 * @param way     the way it flew, in the same directions
 * @param depth   how far the tip is under the skin, in blocks
 * @param whole   false once the shaft is off and only the tip is left
 * @param returns false for arrows nobody could have picked up, such as a skeleton's
 * @param weapon  a blade someone struck with, which must never be lost; see {@link Wedged}
 * @param bone    it stopped in bone, and takes longer to get out
 */
record Stuck(ItemStack item, String region, Vec3 point, Vec3 way, float depth, boolean whole, boolean returns, boolean weapon, boolean bone) {
    Stuck(ItemStack item, String region, Vec3 point, Vec3 way, float depth, boolean whole, boolean returns) {
        this(item, region, point, way, depth, whole, returns, false, false);
    }

    private static final Codec<Stuck> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("item").forGetter(Stuck::item), Codec.STRING.fieldOf("region").forGetter(Stuck::region),
            Vec3.CODEC.fieldOf("point").forGetter(Stuck::point), Vec3.CODEC.fieldOf("way").forGetter(Stuck::way),
            Codec.FLOAT.fieldOf("depth").forGetter(Stuck::depth), Codec.BOOL.fieldOf("whole").forGetter(Stuck::whole),
            Codec.BOOL.fieldOf("returns").forGetter(Stuck::returns), Codec.BOOL.optionalFieldOf("weapon", false).forGetter(Stuck::weapon),
            Codec.BOOL.optionalFieldOf("bone", false).forGetter(Stuck::bone)).apply(i, Stuck::new));
    static final AttachmentType<List<Stuck>> STUCK = AttachmentType.<List<Stuck>>builder(() -> List.of())
            .serialize(Save.stored("stuck", CODEC.listOf())).sync(Net.Traffic.ARROWS.counted(ByteBufCodecs.fromCodecWithRegistries(CODEC.listOf()))).build();
    /** An iron golem in a siege would otherwise carry hundreds. */
    private static final int MOST = 24;

    /** Stands for a bee's stinger, which is no item; nothing ever hands it out. */
    static final Item STINGER = Items.BEE_SPAWN_EGG;

    boolean sting() {
        return item.is(STINGER);
    }

    /** Stingers give way first, so that a swarm doesn't push out the arrows. */
    static void cut(List<Stuck> all) {
        while (all.size() > MOST) {
            int sting = all.stream().map(Stuck::sting).toList().indexOf(true);
            all.remove(sting >= 0 ? sting : Math.max(0, all.stream().map(Stuck::weapon).toList().indexOf(false)));
        }
    }

    /** A weapon stays where the wound of the blade is, even where an arrow would have gone through. */
    static void weapon(LivingEntity body, Anatomy anatomy, ItemStack item, Injuries.Result result, float depth, boolean bone) {
        var size = body.getDimensions(Pose.STANDING);
        var point = anatomy.point(anatomy.regions().indexOf(result.region()), result.entry(), size.width(), size.height());
        List<Stuck> all = new ArrayList<>(of(body));
        all.add(new Stuck(item, result.region(), point, result.way().normalize(), depth, true, true, true, bone));
        cut(all);
        set(body, all);
    }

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
        // On the body at rest, where everything that shows it begins.
        var size = body.getDimensions(Pose.STANDING);
        var point = anatomy.point(anatomy.regions().indexOf(result.region()), result.entry(), size.width(), size.height());
        List<Stuck> all = new ArrayList<>(of(body));
        all.add(new Stuck(arrow.item, result.region(), point, result.way(), Math.clamp(0.06f + damage * 0.015f, 0.08f, 0.3f), true, arrow.returns));
        cut(all);
        set(body, all);
    }

    /** Thrown tridents bounce off in Minecraft; one that stays in the body must not also lie on the ground. */
    static void takeTrident(DamageSource source) {
        if (source.getDirectEntity() instanceof ThrownTrident t) t.discard();
    }

    /** Also notes for each region that something is in it, which is what the body feels. */
    static void set(LivingEntity body, List<Stuck> all) {
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        state.keySet().removeIf(k -> k.endsWith(".stuck"));
        for (var s : all) if (!s.sting()) state.merge(s.region + ".stuck", s.whole ? 1f : 0.5f, Math::max);
        body.setData(Injuries.STATE, state);
        if (all.isEmpty()) body.removeData(STUCK);
        else body.setData(STUCK, List.copyOf(all));
        Vitals.watch(body);
    }

    /** Drops what was in a limb that is gone. */
    static void loseWith(LivingEntity body) {
        var all = of(body);
        var kept = all.stream().filter(s -> Vitals.get(body, s.region + ".lost") == 0).toList();
        if (kept.size() == all.size()) return;
        // Arrows go with the limb; a weapon falls.
        for (var s : all) if (s.weapon && !kept.contains(s)) Wedged.fall(body, s.item, body.getBbHeight() * 0.5);
        set(body, kept);
    }

    /** Every weapon in this body falls out: it is about to be gone, or healed. */
    static void drop(LivingEntity body) {
        var all = of(body);
        if (all.stream().noneMatch(Stuck::weapon)) return;
        for (var s : all) if (s.weapon) Wedged.fall(body, s.item, body.getBbHeight() * 0.3);
        set(body, all.stream().filter(s -> !s.weapon).toList());
    }
}
