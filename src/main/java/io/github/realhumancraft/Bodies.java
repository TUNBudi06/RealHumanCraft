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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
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
        FLESH(0), UNDEAD(2), BONE(3), METAL(4), FLAME(5), SLIME(6), BOSS(7);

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
    /** Condition under which an enderman flees. */
    private static final float DYING = 0.4f;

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
            case UNDEAD, FLESH, BOSS -> null;
        };
    }

    /** @param damage on the scale where every body has 20 health points */
    static void afterHit(LivingEntity body, Injuries.Kind kind, Injuries.Result result, float damage) {
        if (!(body.level() instanceof ServerLevel level)) return;
        var made = of(body);
        int color = Anatomy.of(body).blood();
        boolean bloody = made == Kind.UNDEAD || made == Kind.BOSS || made == Kind.FLESH && color != Anatomy.NONE;
        var pieces = bloody ? null : pieces(body, 0.9f);
        boolean dull = made == Kind.FLESH && (kind == Injuries.Kind.BLUNT || kind == Injuries.Kind.FALL || kind == Injuries.Kind.BURN);
        Vec3 at = place(body, result);
        if (bloody && !dull) {
            Vec3 way = at.subtract(body.position()).multiply(1, 0, 1).normalize();
            // Old blood is thick and does not spray.
            boolean old = made == Kind.UNDEAD;
            Splash.send(body, at, way.scale(old ? 0.5 : 1.1 + Math.min(damage, 10) * 0.12), Math.min(damage * (old ? 0.25f : 0.6f), 9), color != Anatomy.USUAL ? color : old ? ROTTEN : Splash.RED);
        }
        if (pieces != null) {
            level.sendParticles(pieces, at.x, at.y, at.z, (int) Math.min(4 + damage * 1.5f, 24), 0.08, 0.08, 0.08, 0.05);
        }
        if (made == Kind.METAL) Actions.sound(body, SoundEvents.IRON_GOLEM_DAMAGE);
        if (body instanceof Slime slime && kind == Injuries.Kind.CUT && damage >= SPLITS && slime.getSize() > 1 && slime.isAlive()) split(level, slime);
        if (body instanceof Mob mob) letGo(mob);
    }

    /** About how high a region is, as a share of the whole body, for a creature nobody knows better. */
    static double height(String region) {
        return region.equals("head") ? 0.88 : region.contains("arm") || region.equals("chest") ? 0.66 : region.contains("thigh") || region.contains("shin") ? 0.25 : 0.5;
    }

    private static Vec3 place(LivingEntity body, Injuries.Result result) {
        return body.position().add(result.place());
    }

    private static void split(ServerLevel level, Slime slime) {
        int half = slime.getSize() / 2;
        var state = Injuries.of(slime);
        if (!(slime.getType().create(level) instanceof Slime other)) return;
        for (var one : new Slime[] {slime, other}) {
            one.setSize(half, true);
            if (!state.isEmpty()) one.setData(Injuries.STATE, Injuries.copy(state));
        }
        other.moveTo(slime.getX() + 0.3 * half, slime.getY(), slime.getZ() + 0.3 * half, slime.getYRot(), 0);
        level.addFreshEntity(other);
        if (!state.isEmpty()) Vitals.watch(other);
        Actions.sound(slime, SoundEvents.SLIME_SQUISH);
    }

    /** What was in a hand that is gone. */
    private static void letGo(Mob mob) {
        for (var slot : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            var held = mob.getItemBySlot(slot);
            if (held.isEmpty() || !Vitals.armLost(mob, slot == EquipmentSlot.MAINHAND ? mob.getMainArm() : mob.getMainArm().getOpposite())) continue;
            mob.spawnAtLocation(held.copy());
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    /** What a wound does to the few that are built unlike others: a creeper's sac of powder. */
    static void special(LivingEntity body, Injuries.Kind kind, Map<String, Float> before, Map<String, Float> after) {
        if (!(body instanceof Creeper creeper) || kind == Injuries.Kind.BLUNT) return;
        // The deeper into the sac, the likelier it goes off, with the usual hiss and swelling.
        float deeper = after.getOrDefault("sac", 0f) - before.getOrDefault("sac", 0f);
        if (deeper > 0 && creeper.getRandom().nextFloat() < deeper) creeper.ignite();
    }

    /** How fast, in blocks per tick, a flier sinks that its wounds no longer hold up; 0 while it flies. */
    static float sinks(LivingEntity body) {
        if (body instanceof Ghast) return Math.max(Vitals.get(body, "body.hole"), Math.max(Vitals.get(body, "body.cut"), Vitals.get(body, "body.muscle"))) >= 0.4f ? 0.08f : 0;
        if (!(body instanceof Phantom || body instanceof Vex)) return 0;
        if (Vitals.get(body, "heart") >= 0.2f) return 0.3f;
        for (String wing : body instanceof Phantom ? new String[] {"left_wing", "right_wing"} : new String[] {"left_upper_arm", "right_upper_arm"}) {
            if (Math.max(Vitals.get(body, wing + ".lost"), Math.max(Vitals.get(body, wing + ".bone"), Vitals.get(body, wing + ".muscle"))) >= 0.5f) return 0.3f;
        }
        return 0;
    }

    /** Each tick: down, against what Minecraft's own flying wants. */
    static void sink(Entity entity) {
        if (!(entity instanceof Ghast || entity instanceof Phantom || entity instanceof Vex) || entity.level().isClientSide) return;
        var body = (LivingEntity) entity;
        float speed = body.isAlive() ? sinks(body) : 0;
        if (speed == 0) return;
        body.setDeltaMovement(body.getDeltaMovement().multiply(1, 0, 1));
        body.move(MoverType.SELF, new Vec3(0, -speed, 0));
        if (body.tickCount % 5 == 0) ((ServerLevel) body.level()).sendParticles(ParticleTypes.CLOUD, body.getX(), body.getY(0.8), body.getZ(), 2, body.getBbWidth() / 4, 0.1, body.getBbWidth() / 4, 0.01);
    }

    /** An enderman that is nearly done for gets away, a moment after the blow. */
    private static void flee(EnderMan enderman) {
        if (Health.condition(enderman) > DYING || enderman.tickCount - enderman.getLastHurtByMobTimestamp() > 20 || enderman.getLastHurtByMob() == null) return;
        var random = enderman.getRandom();
        for (int i = 0; i < 64; i++) {
            if (!enderman.randomTeleport(enderman.getX() + (random.nextDouble() - 0.5) * 32, enderman.getY() + random.nextInt(8) - 4,
                    enderman.getZ() + (random.nextDouble() - 0.5) * 32, true)) continue;
            Actions.sound(enderman, SoundEvents.ENDERMAN_TELEPORT);
            enderman.setTarget(null);
            enderman.setLastHurtByMob(null);
            return;
        }
    }

    /** After each round of time: how a wounded creature moves, and how big a slime still is. */
    static void live(LivingEntity body, Map<String, Float> state, float slow) {
        if (!Gait.likePerson(body)) change(body, Attributes.MOVEMENT_SPEED, -slow);
        if (body instanceof EnderMan enderman) flee(enderman);
        var made = of(body);
        if (made == Kind.SLIME) change(body, Attributes.SCALE, -0.5f * state.getOrDefault("body.muscle", 0f));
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
        boolean dents = state.entrySet().removeIf(e -> (e.getKey().endsWith(".bone") || e.getKey().startsWith("heart")) && e.getValue() <= INGOT);
        for (var e : state.entrySet()) {
            if (!e.getKey().endsWith(".bone") && !e.getKey().startsWith("heart")) continue;
            e.setValue(e.getValue() - INGOT);
            dents = true;
        }
        // From the inside out: no hand without an arm.
        if (!dents) Anatomy.of(body).regions().stream().filter(r -> state.containsKey(r + ".lost")).findFirst().ifPresent(r -> state.keySet().removeIf(k -> k.startsWith(r + ".")));
        state.remove("vital.trauma");
        state.remove("vital.hurt");
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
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
