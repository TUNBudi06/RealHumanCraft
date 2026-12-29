package io.github.realhumancraft;

import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.Mob;
import net.minecraft.nbt.CompoundTag;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

/**
 * Nobody with a body has health points. Minecraft's number stays full and is touched nowhere but here: to end a life,
 * and to give back what something else has taken of it.
 */
public final class Health {
    /** As damage it ends a life, so drops, messages, totems and other mods see an ordinary death. */
    static final float LETHAL = Float.MAX_VALUE;
    /** Damage of so many times all health is meant to kill whatever it meets. */
    private static final float BEYOND = 10;
    private static LivingEntity ending;
    private static final Map<LivingEntity, Player> HURT_BY = new WeakHashMap<>();
    private static final Set<EntityType<?>> KEPT = new HashSet<>();

    /** A player, or a mob with an anatomy file of its own; others keep their health points. */
    static boolean hasBody(LivingEntity entity) {
        if (entity instanceof Player || Anatomy.FILES.get(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())) != null) return true;
        if (!entity.level().isClientSide && KEPT.add(entity.getType())) RealHumanCraft.LOG.info("{} has no anatomy and keeps its health points", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        return false;
    }

    /** Whether the body decides about life and death. Without Rust Minecraft does, so mobs stay mortal. */
    static boolean decides(LivingEntity entity) {
        return Engine.bodies() && hasBody(entity);
    }

    /** How much of a body still works, 1 whole. */
    public static float condition(LivingEntity entity) {
        return decides(entity) ? 1 - Vitals.get(entity, "vital.hurt") : entity.getHealth() / entity.getMaxHealth();
    }

    /**
     * What Minecraft's own rules read where they ask how hurt someone is: the condition on the scale of its health
     * points, and short of full while there is any wound. See mixin/HealthReadMixin.
     */
    public static float number(LivingEntity entity) {
        if (!decides(entity)) return entity.getHealth();
        float max = entity.getMaxHealth(), number = condition(entity) * max;
        return Vitals.injured(entity) ? Math.min(number, max - 1) : number;
    }

    /** Villagers, illagers and witches faint and hunger like players. */
    static boolean person(LivingEntity entity) {
        return entity instanceof Player || entity instanceof AbstractVillager || entity instanceof AbstractIllager || entity instanceof Witch;
    }

    private static final String BUCKET = "realhumancraft:body";

    /** Where Minecraft carries health points over, the wounds go along: a fish into its bucket and out again. */
    public static void keep(Mob mob, CompoundTag tag) {
        var wounds = new CompoundTag();
        Injuries.of(mob).forEach(wounds::putFloat);
        if (!wounds.isEmpty()) tag.put(BUCKET, wounds);
    }

    public static void restore(Mob mob, CompoundTag tag) {
        if (!tag.contains(BUCKET)) return;
        var wounds = tag.getCompound(BUCKET);
        var state = new HashMap<String, Float>();
        for (String key : wounds.getAllKeys()) state.put(Anatomy.shared(key), wounds.getFloat(key));
        mob.setData(Injuries.STATE, Injuries.copy(state));
        Vitals.watch(mob);
    }

    /** A sheared mooshroom is the same animal. */
    static void onConvert(LivingConversionEvent.Post event) {
        if (!(event.getEntity() instanceof MushroomCow) || Injuries.of(event.getEntity()).isEmpty()) return;
        event.getOutcome().setData(Injuries.STATE, Injuries.copy(Injuries.of(event.getEntity())));
        Vitals.watch(event.getOutcome());
    }

    /** True if this blow is to be left to Minecraft as it is, because it ends a life whatever the body says. */
    static boolean passes(LivingDamageEvent.Pre e) {
        var victim = e.getEntity();
        if (victim == ending) return true;
        var source = e.getSource();
        if (source.getEntity() instanceof Player p) HURT_BY.put(victim, p);
        if (!source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD) && e.getNewDamage() < victim.getMaxHealth() * BEYOND) return false;
        e.setNewDamage(LETHAL);
        return true;
    }

    /** The one place where this mod ends a life. A totem or another mod may still prevent it. */
    static void end(LivingEntity body, DamageSource source) {
        // A wound may take minutes: whoever dealt it still counts for drops and experience.
        var player = HURT_BY.get(body);
        if (player != null) body.setLastHurtByPlayer(player);
        var before = ending;
        ending = body;
        body.invulnerableTime = 0;
        body.hurt(source, LETHAL);
        ending = before;
        // Kept alive, which only makes sense if the body can go on.
        if (body.isAlive()) Vitals.stabilise(body);
    }

    /** Ends a body if what has just been done to it asks for that. */
    static void settle(LivingEntity body, DamageSource source) {
        if (decides(body) && Vitals.settle(body, 0)) end(body, source);
    }

    /** A part that has come off is a body that never lived. */
    static void dead(LivingEntity piece) {
        piece.setHealth(0);
    }

    /** Gives back what something else took of the number; totems, potions of other mods and revivals do. */
    static void fill(LivingEntity body) {
        if (body.isAlive() && body.getHealth() < body.getMaxHealth() && hasBody(body) && !Save.waits(body)) body.setHealth(body.getMaxHealth());
    }

    /** Someone dead is brought back, then {@link #fill} works again. */
    static void revive(LivingEntity body) {
        body.setHealth(body.getMaxHealth());
    }

    /**
     * Saved with health points missing, by an earlier version or before this mod: what the body does not already show
     * of that becomes harm to the whole of it.
     */
    static void moveIn(LivingEntity body) {
        if (!decides(body) || !body.isAlive() || body instanceof WitherBoss wither && wither.getInvulnerableTicks() > 0) return;
        float more = 1 - body.getHealth() / body.getMaxHealth() - Vitals.get(body, "vital.hurt");
        if (more > 0.05f) {
            Map<String, Float> state = Injuries.copy(Injuries.of(body));
            state.merge("vital.trauma", more, (a, b) -> Math.min(0.95f, a + b));
            state.put("vital.hurt", state.get("vital.trauma"));
            body.setData(Injuries.STATE, state);
            Vitals.watch(body);
        }
        fill(body);
    }

    /** Potions, regeneration of bosses and other mods speed up what the body heals. */
    static void onHeal(LivingHealEvent e) {
        var body = e.getEntity();
        if (body.level().isClientSide || !decides(body)) return;
        if (!Injuries.of(body).isEmpty()) Vitals.settle(body, e.getAmount() / body.getMaxHealth());
        // A number that is not full, such as a wither's that still grows, is left to rise.
        if (body.getHealth() >= body.getMaxHealth()) e.setCanceled(true);
    }

    /** A boss fight also ends when enough has hit it, wherever that was. */
    static boolean boss(LivingEntity body) {
        return body instanceof EnderDragon || body instanceof WitherBoss;
    }

    private Health() {}
}
