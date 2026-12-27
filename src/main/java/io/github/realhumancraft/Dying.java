package io.github.realhumancraft;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** Why someone goes down decides how. The server chooses, from the wounds and what the body was doing. */
final class Dying {
    /** Blocks per second from which someone trips over their own feet, and damage to an organ that switches it off. */
    private static final double RUNS = 3.4;
    private static final float DESTROYED = 0.7f;
    /** How often a damaged brain ends in a seizure. */
    private static final float SEIZURE = 0.3f;

    /** The next one dies this way whatever killed them; for pictures. */
    static DeathPayload.Manner forced;

    static DeathPayload of(LivingEntity victim, DamageSource source) {
        if (forced != null) {
            var d = pushed(victim, source).acting(forced, Orders.Act.CLUTCH, "chest", 0.6f, 2);
            forced = null;
            return d;
        }
        var push = pushed(victim, source);
        var random = victim.getRandom();
        // Never twice the same.
        float seconds = ServerConfig.DYING_SECONDS.get().floatValue() * (0.75f + 0.5f * random.nextFloat()), power = power(victim);
        String region = Injuries.lastHit(victim);
        boolean headless = region.equals("head") && push.kind() == DeathPayload.BLOW;
        if (Vitals.limp(victim)) return push.acting(DeathPayload.Manner.LIMP, Orders.Act.WRITHE, "", power * 0.3f, seconds * 0.6f);
        if (push.kind() == DeathPayload.BLAST) return push.acting(DeathPayload.Manner.LIMP, Orders.Act.GUARD, "", power * 0.3f, seconds * 0.4f);
        if (headless || Vitals.get(victim, "brain") >= DESTROYED) {
            boolean seizure = !headless && random.nextFloat() < SEIZURE;
            return push.acting(DeathPayload.Manner.LIMP, seizure ? Orders.Act.SEIZE : Orders.Act.NONE, "", 0.5f, seizure ? seconds * 0.7f : 0);
        }
        if (Vitals.get(victim, "spine_neck") >= DESTROYED) return push.acting(DeathPayload.Manner.LIMP, Orders.Act.NONE, "", 0, 0);
        if (Injuries.of(victim).entrySet().stream().anyMatch(e -> e.getKey().startsWith("spine") && e.getValue() >= DESTROYED)) {
            return push.acting(DeathPayload.Manner.LEGS, Orders.Act.GUARD, "", power, seconds);
        }
        if (source.is(DamageTypes.DROWN)) {
            var d = push.acting(DeathPayload.Manner.LIMP, Orders.Act.FLAIL, "", 0.9f, seconds * 1.6f);
            return new DeathPayload(d.entity(), d.velocity(), d.kind(), d.origin(), d.direction(), d.damage(), d.manner(), d.act(), d.wound(), d.strength(), d.seconds(), true);
        }
        if (source.is(DamageTypeTags.IS_FALL)) return push.acting(DeathPayload.Manner.LIMP, Orders.Act.WRITHE, "", power * 0.4f, seconds * 0.5f);
        if (poisoned(victim, source)) {
            return push.acting(DeathPayload.Manner.KNEEL, random.nextFloat() < 0.5f ? Orders.Act.SEIZE : Orders.Act.CURL, "belly", 0.7f, seconds * 1.3f);
        }
        if (runs(victim)) return push.acting(DeathPayload.Manner.TRIP, Orders.Act.GUARD, region, power, seconds);
        String bleeds = Bodies.worstBleeding(victim);
        if (source.is(id("bled_out")) && bleeds != null) {
            return push.acting(DeathPayload.Manner.KNEEL, Orders.Act.CLUTCH, bleeds, 0.35f, seconds);
        }
        boolean chest = region.equals("chest") || region.equals("belly");
        if (chest && source.getDirectEntity() instanceof Projectile) return push.acting(DeathPayload.Manner.STAGGER, Orders.Act.CLUTCH, region, power, seconds);
        return push.acting(DeathPayload.Manner.SINK, bleeds != null || chest ? Orders.Act.CLUTCH : Orders.Act.GUARD, bleeds != null ? bleeds : region, power * 0.7f, seconds);
    }

    /** Someone faints: whoever still stands sways and sinks, anyone who runs falls on. */
    static DeathPayload faint(LivingEntity victim) {
        var quiet = DeathPayload.quiet(victim, DeathPayload.Manner.SINK);
        String bleeds = Bodies.worstBleeding(victim);
        boolean shaken = Vitals.get(victim, "vital.concussion") > 0.6f || Vitals.get(victim, "vital.venom") > 0.6f;
        if (shaken && victim.getRandom().nextFloat() < SEIZURE) return quiet.acting(DeathPayload.Manner.LIMP, Orders.Act.SEIZE, "", 0.6f, 3);
        if (runs(victim)) return quiet.acting(DeathPayload.Manner.TRIP, Orders.Act.GUARD, "", 0.4f, 1);
        // Out of breath or blood, the body fights for its balance first.
        boolean slowly = Vitals.get(victim, "vital.blood") > 0.25f || Vitals.get(victim, "vital.oxygen") > 0.25f;
        return quiet.acting(slowly ? DeathPayload.Manner.KNEEL : DeathPayload.Manner.SINK, bleeds == null ? Orders.Act.GUARD : Orders.Act.CLUTCH, bleeds == null ? "" : bleeds, 0.3f, 1.2f);
    }

    static boolean runs(LivingEntity e) {
        return Orders.speed(e).horizontalDistance() > RUNS;
    }

    /** What strength the muscles have left. */
    private static float power(LivingEntity e) {
        float gone = Vitals.get(e, "vital.blood") * 1.3f + Vitals.get(e, "vital.oxygen") * 0.7f + Vitals.get(e, "brain");
        return Math.clamp(1 - gone, 0.1f, 1);
    }

    private static boolean poisoned(LivingEntity victim, DamageSource source) {
        return source.is(id("blood_poisoning")) || source.is(id("zombie_infection")) || source.is(id("organ_failure"))
                || source.is(DamageTypes.WITHER) || source.is(DamageTypes.MAGIC) && victim.hasEffect(MobEffects.POISON);
    }

    private static ResourceKey<DamageType> id(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Injuries.id(name));
    }

    private static DeathPayload pushed(LivingEntity victim, DamageSource source) {
        var quiet = DeathPayload.quiet(victim, DeathPayload.Manner.SINK);
        var direct = source.getDirectEntity();
        if (source.is(DamageTypeTags.IS_EXPLOSION) && source.getSourcePosition() != null) {
            return quiet.pushed(quiet.velocity(), DeathPayload.BLAST, source.getSourcePosition(), Vec3.ZERO, victim.lastHurt);
        }
        if (direct instanceof Projectile) {
            return quiet.pushed(quiet.velocity(), DeathPayload.BLOW, direct.position(), direct.getDeltaMovement(), victim.lastHurt);
        }
        if (direct instanceof LivingEntity attacker) {
            Vec3 eye = attacker.getEyePosition();
            // Mobs often look past what they bite.
            Vec3 aim = attacker instanceof Player ? attacker.getLookAngle() : victim.getBoundingBox().getCenter().subtract(eye);
            return quiet.pushed(quiet.velocity(), DeathPayload.BLOW, eye, aim, victim.lastHurt);
        }
        return quiet;
    }

    private Dying() {}
}
