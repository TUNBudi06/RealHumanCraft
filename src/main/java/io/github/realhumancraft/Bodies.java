package io.github.realhumancraft;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What bodies are made of, and what follows from that. Rust decides what a blow and time do to each. */
final class Bodies {
    /** The numbers after FLESH and people are the kinds in native/physiology/src/body.rs. */
    enum Kind {
        FLESH(0), UNDEAD(2), BONE(3), METAL(4), FLAME(5), SLIME(6);

        final int number;

        Kind(int number) {
            this.number = number;
        }

        static Kind of(String name) {
            return valueOf(name.toUpperCase(Locale.ROOT));
        }
    }

    /** Blow that cuts a slime in two, on the scale where every body has 20 health points. */
    private static final float SPLITS = 6;
    /** What one iron ingot mends of every dent. */
    private static final float INGOT = 0.25f;
    private static final int ROTTEN = 0x160A08;

    static Kind of(LivingEntity body) {
        var anatomy = Anatomy.of(body);
        if (anatomy != null && anatomy.body() != null) return anatomy.body();
        if (body.getType().is(EntityTypeTags.SKELETONS)) return Kind.BONE;
        return body.getType().is(EntityTypeTags.UNDEAD) ? Kind.UNDEAD : Kind.FLESH;
    }

    /** What flies off when this body is hit; null for nothing. */
    private static ParticleOptions pieces(LivingEntity body, float size) {
        int color = Anatomy.of(body).blood();
        return switch (of(body)) {
            case BONE -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());
            case METAL -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState());
            case FLAME -> ParticleTypes.LARGE_SMOKE;
            case SLIME -> color == Anatomy.USUAL ? ParticleTypes.ITEM_SLIME : ParticleTypes.LAVA;
            case UNDEAD -> dust(color == Anatomy.USUAL ? ROTTEN : color, size * 1.4f);
            case FLESH -> color == Anatomy.NONE ? null : color == Anatomy.USUAL ? new DustParticleOptions(Actions.BLOOD.getColor(), size) : dust(color, size);
        };
    }

    private static DustParticleOptions dust(int color, float size) {
        return new DustParticleOptions(new Vector3f((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f), size);
    }

    /** @param damage on the scale where every body has 20 health points */
    static void afterHit(LivingEntity body, Injuries.Kind kind, Injuries.Result result, float damage) {
        if (!(body.level() instanceof ServerLevel level)) return;
        var made = of(body);
        var pieces = pieces(body, 0.9f);
        boolean dull = made == Kind.FLESH && (kind == Injuries.Kind.BLUNT || kind == Injuries.Kind.FALL || kind == Injuries.Kind.BURN);
        if (pieces != null && !dull) {
            Vec3 at = place(body, result);
            // Old blood is thick and does not spray.
            double spray = made == Kind.UNDEAD ? 0 : 0.05;
            level.sendParticles(pieces, at.x, at.y, at.z, (int) Math.min(4 + damage * 1.5f, 24), 0.08, 0.08, 0.08, spray);
        }
        if (made == Kind.METAL) Actions.sound(body, SoundEvents.IRON_GOLEM_DAMAGE);
        if (body instanceof Slime slime && kind == Injuries.Kind.CUT && damage >= SPLITS && slime.getSize() > 1 && slime.isAlive()) split(level, slime);
        if (body instanceof Mob mob) letGo(mob);
    }

    private static Vec3 place(LivingEntity body, Injuries.Result result) {
        var anatomy = Anatomy.of(body);
        var p = anatomy.point(anatomy.regions().indexOf(result.region()), result.entry(), body.getBbWidth(), body.getBbHeight());
        double yaw = Math.toRadians(body.yBodyRot);
        return body.position().add(p.x * Math.cos(yaw) - p.z * Math.sin(yaw), p.y, p.x * Math.sin(yaw) + p.z * Math.cos(yaw));
    }

    private static void split(ServerLevel level, Slime slime) {
        int half = slime.getSize() / 2;
        float left = slime.getHealth() / slime.getMaxHealth();
        if (!(slime.getType().create(level) instanceof Slime other)) return;
        for (var one : new Slime[] {slime, other}) {
            one.setSize(half, true);
            one.setHealth(Math.max(1, one.getMaxHealth() * left));
        }
        other.moveTo(slime.getX() + 0.3 * half, slime.getY(), slime.getZ() + 0.3 * half, slime.getYRot(), 0);
        level.addFreshEntity(other);
        Actions.sound(slime, SoundEvents.SLIME_SQUISH);
    }

    /** What was in a hand that is gone. */
    private static void letGo(Mob mob) {
        for (var slot : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            var held = mob.getItemBySlot(slot);
            boolean right = slot == EquipmentSlot.MAINHAND == (mob.getMainArm() == HumanoidArm.RIGHT);
            if (held.isEmpty() || Vitals.get(mob, (right ? "right" : "left") + "_forearm.lost") == 0) continue;
            mob.spawnAtLocation(held.copy());
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    /** After each round of time: how a wounded creature moves, how big a slime still is, and what drips. */
    static void live(LivingEntity body, Map<String, Float> state, float slow) {
        change(body, Attributes.MOVEMENT_SPEED, -slow);
        var made = of(body);
        if (made == Kind.SLIME) change(body, Attributes.SCALE, -0.5f * state.getOrDefault("body.muscle", 0f));
        if (!(body.level() instanceof ServerLevel level) || made != Kind.FLESH && made != Kind.UNDEAD) return;
        float bleeds = 0;
        for (var e : state.entrySet()) if (e.getKey().endsWith(".bleed")) bleeds = Math.max(bleeds, e.getValue());
        if (bleeds < 0.15f || body.getRandom().nextFloat() > (made == Kind.UNDEAD ? 0.25f : bleeds)) return;
        var drop = pieces(body, 0.7f);
        if (drop != null) level.sendParticles(drop, body.getX(), body.getY(0.4), body.getZ(), 1 + (int) (bleeds * 2), body.getBbWidth() * 0.25, 0.1, body.getBbWidth() * 0.25, 0);
    }

    private static void change(LivingEntity body, Holder<Attribute> what, float by) {
        var attribute = body.getAttribute(what);
        if (attribute == null) return;
        if (by < -0.01f) attribute.addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("wounds"), by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else attribute.removeModifier(Injuries.id("wounds"));
    }

    /** Water puts a fire creature out much faster than Minecraft does. */
    static float inWater(LivingEntity body, float damage) {
        if (of(body) != Kind.FLAME || !body.isInWater() || !(body.level() instanceof ServerLevel level)) return damage;
        level.sendParticles(ParticleTypes.LARGE_SMOKE, body.getX(), body.getY(0.6), body.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        Actions.sound(body, SoundEvents.FIRE_EXTINGUISH);
        return damage * 4;
    }

    /** Iron on a metal body: first the dents, then the parts that came off. True if it did something. */
    static boolean repair(ServerPlayer player, LivingEntity body, InteractionHand hand) {
        var iron = player.getItemInHand(hand);
        if (!iron.is(Items.IRON_INGOT) || of(body) != Kind.METAL || Injuries.of(body).isEmpty()) return false;
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        boolean dents = state.entrySet().removeIf(e -> e.getKey().endsWith(".bone") && e.getValue() <= INGOT);
        for (var e : state.entrySet()) {
            if (!e.getKey().endsWith(".bone")) continue;
            e.setValue(e.getValue() - INGOT);
            dents = true;
        }
        // From the inside out: no hand without an arm.
        if (!dents) Anatomy.of(body).regions().stream().filter(r -> state.containsKey(r + ".lost")).findFirst().ifPresent(r -> state.remove(r + ".lost"));
        body.setData(Injuries.STATE, state);
        body.heal(25);
        iron.consume(1, player);
        Actions.sound(body, SoundEvents.IRON_GOLEM_REPAIR);
        return true;
    }

    /** The region that loses the most blood, or null. */
    static String worstBleeding(LivingEntity body) {
        String worst = null;
        float most = 0.05f;
        for (var e : Injuries.of(body).entrySet()) {
            if (e.getValue() <= most || !e.getKey().endsWith(".bleed")) continue;
            most = e.getValue();
            worst = e.getKey().substring(0, e.getKey().length() - ".bleed".length());
        }
        return worst;
    }

    /** The region that needs a bandage most, or null; one with a good bandage has to wait. */
    static String toBandage(LivingEntity body) {
        var anatomy = Anatomy.of(body);
        String worst = null;
        float most = 0.05f;
        for (String region : anatomy == null ? List.<String>of() : anatomy.regions()) {
            float need = 2 * Vitals.get(body, region + ".bleed");
            for (String wound : List.of(".cut", ".hole", ".burn", ".bite", ".infection")) need = Math.max(need, Vitals.get(body, region + wound));
            if (need <= most || Vitals.get(body, region + ".bandage") > 0.6f) continue;
            most = need;
            worst = region;
        }
        return worst;
    }

    /** The front of a region of a person, in the pixels of a model at rest: x to the left, y down, z to the back. */
    static Vector3f place(String region) {
        float side = region.startsWith("left_") ? 1 : -1;
        if (region.contains("upper_arm")) return new Vector3f(side * 6.5f, 3.5f, -2.5f);
        if (region.contains("arm")) return new Vector3f(side * 6, 8, -2.5f);
        if (region.contains("thigh")) return new Vector3f(side * 3, 14, -2.5f);
        if (region.contains("shin")) return new Vector3f(side * 3, 18, -2.5f);
        return switch (region) {
            case "head" -> new Vector3f(-2, -4, -4.5f);
            case "neck" -> new Vector3f(-1, 0, -3);
            case "chest" -> new Vector3f(1, 4, -2.8f);
            default -> new Vector3f(0, 9.5f, -2.8f);
        };
    }

    private Bodies() {}
}
