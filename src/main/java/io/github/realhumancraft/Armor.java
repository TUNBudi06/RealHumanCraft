package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/** Every piece protects only what it covers, and gets dents and holes where it is hit. Rust works out what gets through. */
final class Armor {
    /**
     * How a piece of another mod protects, where its own numbers don't say enough: data/realhumancraft/data_maps/item/armor.json.
     *
     * @param points as if the whole body wore it, 0 to 30; below 0 to go by the item itself
     * @param covers regions; empty for the usual ones of its slot
     */
    record Plate(float points, float tough, float sharp, float blunt, List<String> covers) {
        static final Plate USUAL = new Plate(-1, -1, 1, 1, List.of());
        static final DataMapType<Item, Plate> MAP = DataMapType.builder(Injuries.id("armor"), Registries.ITEM, RecordCodecBuilder.<Plate>create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("points", -1f).forGetter(Plate::points), Codec.FLOAT.optionalFieldOf("toughness", -1f).forGetter(Plate::tough),
                Codec.FLOAT.optionalFieldOf("sharp", 1f).forGetter(Plate::sharp), Codec.FLOAT.optionalFieldOf("blunt", 1f).forGetter(Plate::blunt),
                Codec.STRING.listOf().optionalFieldOf("covers", List.of()).forGetter(Plate::covers)).apply(i, Plate::new))).build();
    }

    /** Dents, cuts, holes and soot on a piece, in the same form as wounds on the skin. */
    static final DataComponentType<List<Marks.Mark>> DENTS = DataComponentType.<List<Marks.Mark>>builder()
            .persistent(Marks.Mark.CODEC.listOf()).networkSynchronized(Marks.Mark.PACKED.apply(ByteBufCodecs.list())).build();

    static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    /** Share of Minecraft's armour points that a full set has in each of them. */
    private static final float[] SHARES = {0.15f, 0.4f, 0.3f, 0.15f};
    private static final int PIECES = 4, MOST = 16;
    /** The look of blood on a piece, after the four kinds of damage. */
    static final int BLOOD = 4;
    /** Must match SHELL in armor.rs. */
    static final int SHELL = 5;
    /** Blow from which something dull leaves a dent, and a shield no longer saves the arm; and what the arm gets of the rest. */
    private static final float DENTS_FROM = 3, HEAVY = 7, INTO_ARM = 0.4f;
    /** Share of a blow that has to come through for blood on the armour. */
    private static final float BLEEDS = 0.15f;
    /** Below this share of a blow it was the armour that decided. */
    private static final float HELD = 0.75f;

    static boolean covers(EquipmentSlot slot, String region) {
        return switch (slot) {
            case HEAD -> region.equals("head") || region.equals("neck");
            case CHEST -> region.equals("chest") || region.equals("belly") || region.equals("body") || region.contains("upper_arm");
            case LEGS -> region.equals("belly") || region.contains("thigh");
            default -> region.contains("shin") || region.contains("foot");
        };
    }

    private static Plate plate(ItemStack stack) {
        var own = stack.getItemHolder().getData(Plate.MAP);
        return own == null ? Plate.USUAL : own;
    }

    /** Points and toughness an item gives in a slot, in Minecraft's numbers. */
    private static float[] worth(ItemStack stack, EquipmentSlot slot) {
        float[] sum = new float[2];
        stack.forEachModifier(slot, (what, by) -> {
            if (by.operation() != AttributeModifier.Operation.ADD_VALUE) return;
            if (what.is(Attributes.ARMOR)) sum[0] += (float) by.amount();
            if (what.is(Attributes.ARMOR_TOUGHNESS)) sum[1] += (float) by.amount();
        });
        return sum;
    }

    /** A piece that is as good as new has no dents, whoever mended it. */
    static List<Marks.Mark> dents(ItemStack stack) {
        return stack.isDamageableItem() && !stack.isDamaged() ? List.of() : stack.getOrDefault(DENTS, List.of());
    }

    /** What lies over every region, as armor.rs reads it. */
    static void shells(LivingEntity body, Anatomy anatomy, FloatArrayList out) {
        var stacks = SLOTS.stream().map(body::getItemBySlot).toArray(ItemStack[]::new);
        // What isn't from the four pieces is a thick hide, or armour for a horse, and lies over everything.
        float hide = (float) value(body, true), hard = (float) value(body, false);
        float[][] worth = new float[PIECES][];
        for (int i = 0; i < PIECES; i++) {
            worth[i] = stacks[i].isEmpty() ? new float[2] : worth(stacks[i], SLOTS.get(i));
            hide -= worth[i][0];
            hard -= worth[i][1];
        }
        for (String region : anatomy.regions()) {
            float[] best = {0, 0, 0, 1, 1};
            for (int i = 0; i < PIECES; i++) {
                if (stacks[i].isEmpty() || Dressing.waits(body, SLOTS.get(i))) continue;
                var plate = plate(stacks[i]);
                if (plate.covers.isEmpty() ? !covers(SLOTS.get(i), region) : !plate.covers.contains(region)) continue;
                float points = plate.points >= 0 ? plate.points : Math.min(30, worth[i][0] / SHARES[i]);
                if (points <= best[0]) continue;
                float holes = 0;
                for (var m : dents(stacks[i])) if (m.kind() > 0 && m.kind() != BLOOD && m.region().equals(region)) holes += m.size() * 0.5f;
                best = new float[] {points, plate.tough >= 0 ? plate.tough : worth[i][1] * PIECES, holes, plate.sharp, plate.blunt};
            }
            best[0] += Math.max(0, hide);
            best[1] += Math.max(0, hard);
            out.addElements(out.size(), best);
        }
    }

    private static double value(LivingEntity body, boolean points) {
        var attribute = points ? Attributes.ARMOR : Attributes.ARMOR_TOUGHNESS;
        return body.getAttributes().hasAttribute(attribute) ? body.getAttributeValue(attribute) : 0;
    }

    /** Whether Rust takes care of the armour for this, instead of Minecraft. */
    static boolean ours(LivingEntity body, DamageSource source) {
        return !body.level().isClientSide && !source.is(DamageTypeTags.BYPASSES_ARMOR) && Injuries.kind(source) != null && Anatomy.of(body) != null;
    }

    /** Minecraft spreads armour over the whole body. */
    static void onIncoming(LivingIncomingDamageEvent e) {
        if (ours(e.getEntity(), e.getSource())) e.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0);
    }

    /** Only the piece that is hit wears out; fire and blasts reach all of them. */
    static void onWear(ArmorHurtEvent e) {
        if (!ours(e.getEntity(), e.getDamageSource()) || everywhere(Injuries.kind(e.getDamageSource()))) return;
        for (var slot : SLOTS) e.setNewDamage(slot, 0);
    }

    private static boolean everywhere(Injuries.Kind kind) {
        return kind == Injuries.Kind.BLAST || kind == Injuries.Kind.BURN;
    }

    /** Wears out the piece over the region that was hit. True if it was the armour that took most of the blow. */
    static boolean afterHit(LivingEntity body, DamageSource source, Injuries.Kind kind, Injuries.Result result, float damage) {
        if (kind == Injuries.Kind.FALL || kind == Injuries.Kind.SEVER) return false;
        boolean held = false;
        for (var slot : SLOTS) {
            var stack = Dressing.worn(body, slot);
            if (stack.isEmpty() || !(everywhere(kind) || over(stack, slot, result.region()))) continue;
            var dents = new ArrayList<>(dents(stack));
            var mark = dent(body, slot, stack, kind, result, damage);
            if (mark != null) {
                // What came through leaves blood around the hole.
                if ((mark.kind() == 1 || mark.kind() == 2) && result.letIn() > BLEEDS && Bodies.of(body) == Bodies.Kind.FLESH) dents.add(new Marks.Mark(mark.region(), mark.part(), BLOOD, mark.spot(), Math.min(1, mark.size() + 0.3f), 0, mark.seed()));
                dents.add(mark);
            }
            while (dents.size() > MOST) dents.removeFirst();
            if (!everywhere(kind) && stack.canBeHurtBy(source)) stack.hurtAndBreak((int) Math.max(1, damage / 4), body, slot);
            if (!stack.isEmpty() && mark != null) stack.set(DENTS, List.copyOf(dents));
            held |= result.letIn() < HELD;
            if (held && stack.getItem() instanceof ArmorItem a) Actions.sound(body, a.getEquipSound().value());
        }
        return held;
    }

    private static boolean over(ItemStack stack, EquipmentSlot slot, String region) {
        var plate = plate(stack);
        return plate.covers.isEmpty() ? covers(slot, region) : plate.covers.contains(region);
    }

    private static Marks.Mark dent(LivingEntity body, EquipmentSlot slot, ItemStack stack, Injuries.Kind kind, Injuries.Result result, float damage) {
        var random = body.getRandom();
        boolean all = everywhere(kind);
        if (kind == Injuries.Kind.BLUNT && damage < DENTS_FROM || kind == Injuries.Kind.BURN && random.nextInt(4) > 0) return null;
        // Soft leather tears where netherite only gets a scratch.
        float size = Math.clamp(damage / (4 + worth(stack, slot)[0] / SHARES[SLOTS.indexOf(slot)] * 0.8f), 0.15f, 1);
        int look = switch (kind) {
            case BLUNT -> 0;
            case CUT -> 1;
            case BLAST, BURN -> 3;
            default -> 2;
        };
        for (var area : Marks.Layout.of(Anatomy.of(body)).areas()) {
            if (all ? over(stack, slot, area.region()) && random.nextInt(3) == 0 : area.region().equals(result.region())) {
                return Marks.mark(area, look, all ? new Vec3(random.nextDouble(), random.nextDouble(), random.nextInt(2)) : result.entry(), size, 0, random);
            }
        }
        return null;
    }

    /** A shield holds, but behind it is an arm. */
    static void onShield(LivingShieldBlockEvent e) {
        if (!e.getBlocked() || !(e.getEntity() instanceof LivingEntity body) || body.level().isClientSide) return;
        boolean right = (body.getUsedItemHand() == InteractionHand.MAIN_HAND) == (body.getMainArm() == HumanoidArm.RIGHT);
        String arm = right ? "right" : "left";
        float over = (e.getBlockedDamage() - HEAVY) * INTO_ARM;
        if (body instanceof Player) Vitals.react(body, "shield_" + arm + "_hit");
        if (over <= 0) return;
        Injuries.hit(body, new Injuries.Blow(Injuries.Kind.BLUNT, over, arm + "_forearm", null, null), false);
        Actions.sound(body, SoundEvents.SHIELD_BREAK);
    }

    private Armor() {}
}
