package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * A blade that stays in what it struck. The item moves at once from the hand into the one thing it is now in, a body's
 * list of what is stuck or a {@link Lodged} for wood and shields, and nothing else holds it until someone pulls it out
 * or that thing is gone, when it falls as an item. So it is never in two places and never in none.
 */
final class Wedged {
    /** What a missed blade stays in; data packs add to it. */
    static final TagKey<Block> CATCHES = TagKey.create(Registries.BLOCK, Injuries.id("catches_blades"));
    /** As strike.rs counts them. */
    static final int FLESH = 0, BONE = 1, SHIELD = 2, WOOD = 3;
    private static final double REACH = 3.2;
    /** Ticks to haul one out of a shield or wood, more for each block of depth; a mob waits a moment first. */
    private static final int HAUL = 25, DEEPER = 80, MOB_WAITS = 20;
    /** Blocks a mob walks away from its weapon before it forgets it. */
    private static final double GIVEN_UP = 16;
    /** For tests: what every roll comes out as, or below 0. */
    static float roll = -1;

    private static final ThreadLocal<ByteBuffer> BUFFER = ThreadLocal.withInitial(() -> Engine.buffer(8));

    /** Someone who is hauling at one, or a mob that means to; {@code due} is 0 until the haul has begun. */
    private static final class Haul {
        final Entity in;
        long due;
        Fighting.Blow blow;

        Haul(Entity in) {
            this.in = in;
        }
    }

    private static final Map<LivingEntity, Haul> HAULS = new HashMap<>();

    static void clear() {
        HAULS.clear();
        roll = -1;
    }

    /** How far what {@code who} holds stays in what it met, in blocks, or -1 and it comes out again. */
    static float stays(LivingEntity who, Fighting.Arm arm, int surface, boolean stabs, float deep, float charge) {
        var stack = who.getMainHandItem();
        if (stack.isEmpty() || who instanceof Player p && p.getAbilities().instabuild || !Engine.Part.MOTION.ready()
                || arm != Fighting.Arm.SWORD && arm != Fighting.Arm.AXE && arm != Fighting.Arm.KNIFE && arm != Fighting.Arm.SPEAR && arm != Fighting.Arm.GREAT) return -1;
        var sharpness = who.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        var buffer = BUFFER.get();
        buffer.asFloatBuffer().put(new float[] {surface, stabs ? 1 : 0, arm == Fighting.Arm.AXE || arm == Fighting.Arm.GREAT ? 1 : 0, deep,
                EnchantmentHelper.getItemEnchantmentLevel(sharpness, stack), stack.isDamageableItem() ? stack.getDamageValue() / (float) stack.getMaxDamage() : 0,
                charge, roll >= 0 ? roll : who.getRandom().nextFloat()});
        return NativeEngine.motionStick(buffer) == 1 ? buffer.getFloat(0) : -1;
    }

    /** Out of the hand; whoever calls this puts it somewhere in the same moment. */
    private static ItemStack take(LivingEntity who) {
        var stack = who.getMainHandItem();
        who.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return stack;
    }

    /** The blade stayed in the body where the wound of this blow is. */
    static void intoBody(LivingEntity who, LivingEntity victim, Injuries.Result wound, float depth, boolean bone) {
        var anatomy = Anatomy.of(victim);
        if (anatomy == null || victim.isRemoved() || Vitals.get(victim, wound.region() + ".lost") > 0) return;
        stick(victim, take(who), wound, depth, bone);
        stuck(who, victim, victim, SoundEvents.PLAYER_ATTACK_CRIT);
    }

    /** An item nobody holds any more goes into the body where the wound is; the thrown ones come this way. */
    static void stick(LivingEntity victim, ItemStack item, Injuries.Result wound, float depth, boolean bone) {
        Stuck.weapon(victim, Anatomy.of(victim), item, wound, depth, bone);
    }

    static void intoShield(LivingEntity who, LivingEntity victim, float depth) {
        stuck(who, Lodged.in(victim, depth, take(who)), victim, SoundEvents.SHIELD_BLOCK);
    }

    static void intoWood(LivingEntity who, BlockPos block, Vec3 at, Vec3 way, float depth) {
        var in = Lodged.in(who.level(), block, at, way, depth, take(who));
        stuck(who, in, in, SoundEvents.AXE_STRIP);
    }

    private static void stuck(LivingEntity who, Entity in, Entity heard, SoundEvent sound) {
        heard.level().playSound(null, heard.blockPosition(), sound, SoundSource.PLAYERS, 0.8f, 0.8f);
        if (who instanceof Mob mob) HAULS.put(mob, new Haul(in));
    }

    /** The newest weapon in a body, or null. */
    static Stuck in(LivingEntity body) {
        for (var s : Stuck.of(body).reversed()) if (s.weapon()) return s;
        return null;
    }

    private static boolean holds(Entity in) {
        return !in.isRemoved() && (in instanceof Lodged || in instanceof LivingEntity body && in(body) != null);
    }

    /** What this player looks at with a weapon stuck in it, or null. */
    static Entity aimed(Player player) {
        Vec3 eyes = player.getEyePosition(), to = eyes.add(player.getLookAngle().scale(REACH));
        Entity nearest = null;
        double far = REACH;
        for (var e : player.level().getEntities(player, player.getBoundingBox().inflate(REACH + 1), Wedged::holds)) {
            var box = e.getBoundingBox().inflate(0.15);
            var hit = box.contains(eyes) ? eyes : box.clip(eyes, to).orElse(null);
            if (hit != null && eyes.distanceTo(hit) < far) {
                far = eyes.distanceTo(hit);
                nearest = e;
            }
        }
        return nearest;
    }

    /** The key for pulling out, with a weapon in view: true if that is what it is for. */
    static boolean grab(ServerPlayer player) {
        var in = aimed(player);
        if (in == null || Vitals.down(player) || Vitals.out(player) || player.isSpectator()) return false;
        // Kneeling beside one who stands would put your head inside them: a standing body is hauled at like a post.
        if (in instanceof LivingEntity body && (!body.isAlive() || Vitals.down(body) || Fallen.of(body) != null)) {
            // Whoever pulls takes the newest thing in a body.
            var all = new ArrayList<>(Stuck.of(body));
            var weapon = in(body);
            all.remove(all.lastIndexOf(weapon));
            all.add(weapon);
            Stuck.set(body, all);
            Actions.start(player, body, Actions.Kind.PULL, InteractionHand.MAIN_HAND);
        } else if (!HAULS.containsKey(player) && !Actions.busy(player)) {
            var haul = new Haul(in);
            HAULS.put(player, haul);
            if (!begin(player, haul)) HAULS.remove(player);
        }
        return true;
    }

    private static Vec3 handle(Entity in) {
        return in instanceof Lodged ? in.position().add(0, 0.2, 0) : in.position().add(0, in.getBbHeight() * 0.55, 0);
    }

    private static boolean begin(LivingEntity who, Haul haul) {
        var in = haul.in;
        float depth = in instanceof Lodged l ? l.depth() : in((LivingEntity) in).depth();
        int ticks = HAUL + Math.round(DEEPER * depth) + (in instanceof LivingEntity body && in(body).bone() ? HAUL : 0);
        haul.blow = Fighting.heave(who, handle(in), ticks);
        if (haul.blow == null) return false;
        haul.due = who.level().getGameTime() + 6 + ticks;
        who.level().playSound(null, who.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, 0.7f);
        return true;
    }

    static void tick(MinecraftServer server) {
        if (HAULS.isEmpty()) return;
        for (var entry : List.copyOf(HAULS.entrySet())) {
            var who = entry.getKey();
            var haul = entry.getValue();
            boolean gone = !who.isAlive() || who.isRemoved() || Vitals.down(who) || Vitals.out(who) || !holds(haul.in) || haul.in.level() != who.level();
            double far = gone ? 0 : who.position().distanceTo(haul.in.position());
            if (haul.due == 0) {
                if (gone || far > GIVEN_UP || !who.getMainHandItem().isEmpty()) HAULS.remove(who);
                else if (far < REACH - 0.7 && (who.level().getGameTime() + who.getId()) % MOB_WAITS == 0) begin(who, haul);
                continue;
            }
            // Walked off, struck or guarded: the haul is over and it stays in.
            if (gone || far > REACH + 1 || Fighting.of(who) != haul.blow) {
                HAULS.remove(who);
                continue;
            }
            if (who.level().getGameTime() < haul.due) {
                if ((haul.due - who.level().getGameTime()) % 12 == 0) {
                    who.level().playSound(null, haul.in.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 0.5f, 0.6f);
                    if (haul.in instanceof Lodged l) l.give();
                }
                continue;
            }
            HAULS.remove(who);
            out(who, haul.in);
        }
    }

    /** It comes free, into the hand of whoever hauled. */
    private static void out(LivingEntity who, Entity in) {
        if (in instanceof Lodged l) {
            var sound = l.onShield() ? SoundEvents.SHIELD_BLOCK : SoundEvents.WOOD_BREAK;
            who.level().playSound(null, l.blockPosition(), sound, SoundSource.PLAYERS, 0.8f, 1.2f);
            give(who, l.take());
        } else if (in instanceof LivingEntity body) {
            Actions.drawn(who, body, in(body), 1);
        }
    }

    /** Into the free hand, else wherever there is room, else at the feet. */
    static void give(LivingEntity who, ItemStack stack) {
        if (who.getMainHandItem().isEmpty()) who.setItemInHand(InteractionHand.MAIN_HAND, stack);
        else if (who instanceof Player p) p.getInventory().placeItemBackInInventory(stack);
        else fall(who, stack, who.getBbHeight() * 0.5);
    }

    /** A kick at a body with a weapon in it knocks the weapon loose, towards whoever kicked. */
    static void kicked(LivingEntity who, LivingEntity victim) {
        var weapon = in(victim);
        if (weapon != null) Actions.drawn(who, victim, weapon, 1.5f);
    }

    /** As an item that waits to be picked up for as long as it takes. */
    static void fall(Entity from, ItemStack stack, double up) {
        var item = new ItemEntity(from.level(), from.getX(), from.getY() + up, from.getZ(), stack);
        item.setUnlimitedLifetime();
        item.setPickUpDelay(20);
        from.level().addFreshEntity(item);
    }

    private Wedged() {}
}
