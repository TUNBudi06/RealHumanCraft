package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import io.github.realhumancraft.mixin.DeathLootInvoker;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Dead players who may still come back: they float around their corpse until someone brings them back to life or their
 * time is over. Until then the corpse keeps what it carries. The server decides who may, for how long and how far.
 */
public final class Ghost {
    /** Where the reader's ghost is; the first one says that they stay. */
    record Drift(Vec3 at, float yaw, float pitch) implements CustomPacketPayload {
        static final Type<Drift> TYPE = new Type<>(Injuries.id("drift"));
        static final StreamCodec<ByteBuf, Drift> CODEC = StreamCodec.composite(DeathPayload.VEC, Drift::at, ByteBufCodecs.FLOAT, Drift::yaw, ByteBufCodecs.FLOAT, Drift::pitch, Drift::new);

        @Override
        public Type<Drift> type() {
            return TYPE;
        }
    }

    /** A ghost as everyone sees it. It leaves when it goes back into its body, or for good. */
    record Seen(int entity, Drift where, boolean leaves) implements CustomPacketPayload {
        static final Type<Seen> TYPE = new Type<>(Injuries.id("ghost"));
        static final StreamCodec<ByteBuf, Seen> CODEC = Net.Traffic.DEATHS.counted(StreamCodec.composite(ByteBufCodecs.VAR_INT, Seen::entity, Drift.CODEC, Seen::where, ByteBufCodecs.BOOL, Seen::leaves, Seen::new));

        @Override
        public Type<Seen> type() {
            return TYPE;
        }
    }

    private static final class Wait {
        final int since;
        /** Seconds this one may wait: fewer the worse the body is (2454). */
        final int seconds;
        Drift ghost;

        Wait(int since, int seconds) {
            this.since = since;
            this.seconds = seconds;
        }
    }

    /** Set while a dead player's things are still on the corpse; saved, so leaving the game loses nothing. */
    static final AttachmentType<Boolean> LADEN = AttachmentType.builder(() -> false).serialize(Codec.BOOL).build();
    /** Rounds of the body until someone who was brought back clutches their chest, once they stand again. */
    private static final String REVIVED = "vital.revived";
    private static final float GASPS_AFTER = 12;

    /** Blocks a ghost can leave its corpse. */
    static final double RADIUS = 12;
    /** Shares from which a brain is gone, and from which a body is burnt. */
    private static final float NO_BRAIN = 0.95f, BURNT = 0.65f;
    /** Seconds someone stays unconscious who has just been brought back, and how weak they are then. */
    private static final float DAZED = 7;
    /** Limbs gone from which a body is eaten past saving; the shortest wait. */
    private static final int EATEN = 4, MIN_SECONDS = 20;
    /** Rounds after coming back in which someone faints easily, the chance each round, and seconds of it (2456). */
    private static final String FRAIL = "vital.frail";
    private static final float FRAIL_ROUNDS = 60, FAINTS = 0.04f, FAINT = 3;

    /** What brings the heart back, and how sure: CPR, or the defibrillator. */
    enum Way { CPR, DEFIBRILLATOR }

    /**
     * Someone tries to bring them back (2455). The bleeding has to be stopped first, and too much blood lost leaves
     * nothing to beat with. Then it works by chance: better with a defibrillator where the heart has stopped, better
     * with CPR where the breath stopped, less the longer they have been dead. Returns the end of a text's key: "" for
     * back to life, "tried" for a try that did not work yet, or why it cannot work now.
     */
    static String attempt(ServerPlayer p, Way way, float roll) {
        if (p.isAlive() || p.isRemoved()) return "alive";
        String why = hopeless(p);
        if (why != null) return why;
        if (Vitals.bleeding(p)) return "bleeding";
        var state = Injuries.of(p);
        float blood = state.getOrDefault("vital.blood", 0f);
        if (blood > 0.7f) return "bloodless";
        boolean heart = state.getOrDefault("heart", 0f) > 0.2f || state.containsKey("vital.heart_stopped");
        boolean breath = state.getOrDefault("vital.oxygen", 0f) > 0.4f || state.getOrDefault("lung", 0f) > 0.3f;
        float base = way == Way.DEFIBRILLATOR ? heart ? 0.75f : 0.55f : breath ? 0.55f : heart ? 0.15f : 0.3f;
        float chance = base * (1 - 0.7f * late(p)) * (1 - 0.6f * blood);
        if (roll >= chance) return "tried";
        return revive(p) ? "" : "alive";
    }

    private static final Map<ServerPlayer, Wait> WAITING = new HashMap<>();

    static void onDeath(ServerPlayer p) {
        if (ServerConfig.GHOST_MINUTES.get() > 0 && Fallen.keeps(p) && p.getY() > p.level().getMinBuildHeight() && ruined(p) == null) {
            WAITING.put(p, new Wait(p.server.getTickCount(), Math.max(MIN_SECONDS, Math.round(ServerConfig.GHOST_MINUTES.get() * 60 * whole(p)))));
        }
    }

    /** How whole a body is to come back to, 0.3 to 1: blood lost, burns, and the organs that are hurt (2454). */
    static float whole(LivingEntity body) {
        var state = Injuries.of(body);
        float blood = state.getOrDefault("vital.blood", 0f);
        double burnt = Anatomy.of(body).regions().stream().mapToDouble(r -> state.getOrDefault(r + ".burn", 0f)).average().orElse(0);
        float organs = 0;
        for (String organ : List.of("heart", "lung", "liver", "brain")) organs += Math.min(1, state.getOrDefault(organ, 0f));
        return Mth.clamp(1 - 0.5f * blood - 0.6f * (float) burnt - 0.15f * organs, 0.3f, 1);
    }

    /** Seconds this player may wait, or 0. */
    static int seconds(ServerPlayer p) {
        var wait = WAITING.get(p);
        return wait == null ? 0 : wait.seconds;
    }

    static int secondsLeft(ServerPlayer p) {
        var wait = WAITING.get(p);
        return wait == null ? 0 : wait.seconds - (p.server.getTickCount() - wait.since) / 20;
    }

    /** How far through their time they are, 0 to 1. */
    static float late(ServerPlayer p) {
        var wait = WAITING.get(p);
        return wait == null ? 1 : Mth.clamp((p.server.getTickCount() - wait.since) / 20f / wait.seconds, 0, 1);
    }

    /** Asked by Minecraft when it is about to scatter what a dead one carried: true keeps it on the corpse for now. */
    public static boolean keepsThings(LivingEntity body) {
        if (!(body instanceof ServerPlayer p) || !WAITING.containsKey(p)) return false;
        p.setData(LADEN, true);
        return true;
    }

    /** They get a new body, so the old one stays where it lies (2460) and lets go of everything there. */
    static void onRespawn(Player from) {
        if (!(from instanceof ServerPlayer p)) return;
        boolean shown = WAITING.remove(p) instanceof Wait w && w.ghost != null;
        if (shown) Net.tell(p, new Seen(p.getId(), new Drift(p.position(), 0, 0), true));
        Journal.forget(p);
        leaveCorpse(p);
        if (!p.getExistingData(LADEN).orElse(false)) return;
        p.removeData(LADEN);
        ((DeathLootInvoker) p).rhc$dropAllDeathLoot((ServerLevel) p.level(), p.getLastDamageSource() == null ? p.damageSources().generic() : p.getLastDamageSource());
    }

    /**
     * A new body after a respawn: healthy and whole, unless the server keeps disabilities on respawn. Only a ghost that
     * is brought back to life keeps its own body with what it had ({@link #revive}).
     */
    static void reborn(Player old, Player fresh) {
        if (ServerConfig.KEEP_DISABILITIES.get()) Vitals.keepDisabilities(old, fresh);
        else {
            fresh.removeData(Injuries.STATE);
            Prosthetics.leftBehind(old);
        }
    }

    /** The old body, left behind as a corpse of its own, wounds and all. */
    static void leaveCorpse(ServerPlayer old) {
        if (ServerConfig.CORPSE_MINUTES.get() == 0 || !(old.level() instanceof ServerLevel level) || old.getY() <= level.getMinBuildHeight()) return;
        var corpse = Things.REMAINS.create(level);
        if (corpse == null) return;
        corpse.setOwner(old.getGameProfile());
        corpse.moveTo(old.getX(), old.getY(), old.getZ(), old.getYRot(), 0);
        corpse.yBodyRot = corpse.yBodyRotO = corpse.yHeadRot = corpse.yHeadRotO = old.yBodyRot;
        corpse.setData(Injuries.STATE, Injuries.copy(Injuries.of(old)));
        old.getExistingData(Marks.MARKS).ifPresent(m -> corpse.setData(Marks.MARKS, m));
        Health.dead(corpse);
        Pieces.died(corpse, level);
        level.addFreshEntity(corpse);
        Fallen.start(corpse, DeathPayload.quiet(corpse, DeathPayload.Manner.LIMP));
    }

    static void tick() {
        charging();
        if (WAITING.isEmpty()) return;
        for (var p : List.copyOf(WAITING.keySet())) {
            if (p.isRemoved() || p.isAlive()) WAITING.remove(p);
            else if (WAITING.get(p).ghost != null && secondsLeft(p) <= 0) {
                p.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            }
        }
    }

    static void clear() {
        WAITING.clear();
        SHOCKS.clear();
    }

    static void drift(ServerPlayer p, Drift to) {
        var wait = WAITING.get(p);
        if (wait == null || p.isAlive() || !Double.isFinite(to.at.lengthSqr()) || !Float.isFinite(to.yaw) || !Float.isFinite(to.pitch)) return;
        Vec3 off = to.at.subtract(p.position());
        // A little more than it allows itself, since corpses move.
        if (off.length() > RADIUS + 2) to = new Drift(p.position().add(off.normalize().scale(RADIUS)), to.yaw, to.pitch);
        wait.ghost = to;
        Net.tell(p, new Seen(p.getId(), to, false));
    }

    // --- Coming back --------------------------------------------------------------

    /** Why nobody can bring this one back, as the end of a text's key, or null. */
    static String hopeless(ServerPlayer p) {
        String ruined = ruined(p);
        return ruined != null ? ruined : secondsLeft(p) <= 0 ? "late" : null;
    }

    private static String ruined(LivingEntity body) {
        var state = Injuries.of(body);
        if (state.getOrDefault("brain", 0f) >= NO_BRAIN || state.containsKey("head.lost")) return "brain";
        if (state.getOrDefault("vital.zombie", 0f) >= 1) return "zombie";
        // Eaten down to little that is whole (2459).
        if (state.keySet().stream().filter(k -> k.endsWith(".lost")).count() >= EATEN || state.getOrDefault(Rot.ROT, 0f) >= 0.3f) return "eaten";
        double burnt = Anatomy.of(body).regions().stream().mapToDouble(r -> state.getOrDefault(r + ".burn", 0f)).average().orElse(0);
        return burnt >= BURNT ? "burnt" : null;
    }

    /** Back in the same body, with every wound that can be lived with. */
    static boolean revive(ServerPlayer p) {
        if (p.isAlive() || p.isRemoved() || hopeless(p) != null) return false;
        var wait = WAITING.remove(p);
        p.removeData(LADEN);
        ((DeathLootInvoker) p).rhc$dead(false);
        p.deathTime = 0;
        Health.revive(p);
        p.setPose(Pose.STANDING);
        Vitals.stabilise(p);
        var state = Injuries.copy(Injuries.of(p));
        state.remove("vital.rigor");
        state.put("vital.out", DAZED);
        state.put("vital.weak", 0.8f);
        state.put(REVIVED, GASPS_AFTER);
        state.put(FRAIL, FRAIL_ROUNDS);
        p.setData(Injuries.STATE, state);
        Net.now(p);
        if (wait.ghost != null) Net.tell(p, new Seen(p.getId(), wait.ghost, true));
        // What just happened is a blur, and the world turns for a while (2457).
        Journal.forget(p);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION, 240, 0, false, false, true));
        Journal.note(p, "note.revived");
        return true;
    }

    /** Tells the helper how the try went. */
    static void told(ServerPlayer helper, ServerPlayer dead, String how) {
        var key = how.isEmpty() ? "realhumancraft.revived" : List.of("tried", "bleeding", "bloodless", "alive").contains(how) ? "realhumancraft.revive." + how : "realhumancraft.hopeless." + how;
        helper.displayClientMessage(net.minecraft.network.chat.Component.translatable(key, dead.getDisplayName()), true);
    }

    // --- The defibrillator --------------------------------------------------------

    private record Shock(ServerPlayer dead, int since, InteractionHand hand) {}

    private static final Map<ServerPlayer, Shock> SHOCKS = new HashMap<>();
    /** Ticks it charges before the shock; blocks the helper may be from the body. */
    private static final int CHARGES = 30;
    private static final double PADS = 3;

    /** Right click on a dead one with the defibrillator: it charges, then shocks. */
    static boolean shock(ServerPlayer helper, ServerPlayer dead, InteractionHand hand) {
        if (SHOCKS.containsKey(helper) || helper.getCooldowns().isOnCooldown(Things.DEFIBRILLATOR)) return true;
        String why = hopeless(dead);
        if (why != null) {
            told(helper, dead, why);
            return true;
        }
        SHOCKS.put(helper, new Shock(dead, helper.server.getTickCount(), hand));
        helper.level().playSound(null, dead.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.8f);
        return true;
    }

    private static void charging() {
        if (SHOCKS.isEmpty()) return;
        for (var e : List.copyOf(SHOCKS.entrySet())) {
            var helper = e.getKey();
            var s = e.getValue();
            int t = helper.server.getTickCount() - s.since;
            var held = helper.getItemInHand(s.hand);
            if (!helper.isAlive() || helper.isRemoved() || s.dead.isAlive() || s.dead.isRemoved() || !held.is(Things.DEFIBRILLATOR) || helper.distanceTo(s.dead) > PADS) {
                SHOCKS.remove(helper);
                continue;
            }
            if (t % 10 == 5 && t < CHARGES) helper.level().playSound(null, s.dead.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.5f, 1.2f + t / 30f);
            if (t < CHARGES) continue;
            SHOCKS.remove(helper);
            // The shock: the body jumps, sparks, and the heart answers or not.
            helper.level().playSound(null, s.dead.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.35f, 1.6f);
            if (helper.level() instanceof ServerLevel level) level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, s.dead.getX(), s.dead.getY() + 0.3, s.dead.getZ(), 20, 0.3, 0.1, 0.3, 0.1);
            held.hurtAndBreak(1, helper, s.hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            helper.getCooldowns().addCooldown(Things.DEFIBRILLATOR, 40);
            told(helper, s.dead, attempt(s.dead, Way.DEFIBRILLATOR, helper.getRandom().nextFloat()));
        }
    }

    // --- What the dead carried ----------------------------------------------------

    /** The dead one's things, seen as a chest while they are on the corpse: five rows, the last four slots empty. */
    private static final class Carried implements net.minecraft.world.Container {
        private final ServerPlayer dead;

        Carried(ServerPlayer dead) {
            this.dead = dead;
        }

        private net.minecraft.world.entity.player.Inventory inv() {
            return dead.getInventory();
        }

        @Override
        public int getContainerSize() {
            return 45;
        }

        @Override
        public boolean isEmpty() {
            return inv().isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return slot < inv().getContainerSize() ? inv().getItem(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            return slot < inv().getContainerSize() ? inv().removeItem(slot, count) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return slot < inv().getContainerSize() ? inv().removeItemNoUpdate(slot) : ItemStack.EMPTY;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot < inv().getContainerSize()) inv().setItem(slot, stack);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot < inv().getContainerSize();
        }

        @Override
        public void setChanged() {}

        @Override
        public boolean stillValid(Player player) {
            return !dead.isAlive() && !dead.isRemoved() && dead.getExistingData(LADEN).orElse(false) && player.distanceTo(dead) < 5;
        }

        @Override
        public void clearContent() {}
    }

    /** Opens what a dead one still carries to someone else. True if it did. */
    static boolean loot(ServerPlayer looter, ServerPlayer dead) {
        if (looter == dead || dead.isAlive() || !dead.getExistingData(LADEN).orElse(false)) return false;
        looter.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> new net.minecraft.world.inventory.ChestMenu(net.minecraft.world.inventory.MenuType.GENERIC_9x5, id, inventory, new Carried(dead), 5), dead.getDisplayName()));
        return true;
    }

    /** Another round has passed for them. */
    static void live(ServerPlayer p, Map<String, Float> after) {
        // Weak for a while after: a dizzy spell now and then (2456).
        float frail = after.getOrDefault(FRAIL, 0f);
        if (frail > 0) {
            if (frail > 1) after.put(FRAIL, frail - 1);
            else after.remove(FRAIL);
            if (!after.containsKey("vital.out") && p.getRandom().nextFloat() < FAINTS) after.put("vital.out", FAINT);
        }
        float left = after.getOrDefault(REVIVED, 0f);
        if (left == 0 || after.containsKey("vital.out")) return;
        if (left > 1) after.put(REVIVED, left - 1);
        else {
            after.remove(REVIVED);
            Vitals.react(p, "revived");
        }
    }

    private Ghost() {}
}
