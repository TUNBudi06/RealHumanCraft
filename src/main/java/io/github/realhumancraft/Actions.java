package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Things a player does to a body that take a while: pulling out arrows, injections, bandages, drips. Runs on the server.
 * How far each phase is, Rust knows (native/motion/src/work.rs); a treatment arrives bit by bit, so whoever is hit or
 * walks off keeps only what had arrived by then.
 */
final class Actions {
    enum Kind {
        PULL(0, 60), BREAK(1, 50), PAINKILLER(2, 95), BOOSTER(2, 95), EPINEPHRINE(3, 65),
        /** Into the muscle, as a painkiller: undoes anaesthesia, and kills germs in the wounds. */
        REVERSAL(2, 95), ANTIBIOTIC(2, 95),
        /** Numbs one place; it goes in as a painkiller does. */
        LOCAL(2, 95), SALINE(4, 190), BLOOD(4, 190), BANDAGE(5, 120), UNWRAP(6, 65), EXAMINE(7, 110),
        /** Done all at once at the end: broken off, nothing came of it. */
        TOURNIQUET(8, 40), UNTIE(12, 40), SPLINT(9, 110), CAST(9, 110), PROSTHETIC_ARM(9, 100), PROSTHETIC_LEG(9, 100), ANTISEPTIC(10, 60), SALVE(10, 60), SUTURE(11, 150),
        /** A first aid kit: cleans, bandages and numbs one place; it moves as a bandage does. */
        KIT(5, 220),
        /** A mask with general anaesthetic over the face, and an operation that repairs what is inside. */
        MASK(13, 120), SURGERY(14, 400),
        /** A bone saw takes an arm or a leg off. */
        SAW(15, 300),
        /** A limb of someone else, or one's own, onto a stump; it moves as an operation does. */
        TRANSPLANT(14, 600),
        /** Nothing in the hand: a joint is pulled back into its place. */
        RESET(6, 60),
        /** Quick, and an animation of its own. */
        SNAP(-1, 15), CPR(-1, 170), WASH(-1, 90), SEW(-1, 110);

        /** Its number in Rust. */
        final int work;
        final int ticks;

        Kind(int work, int ticks) {
            this.work = work;
            this.ticks = ticks;
        }

        /** Something from a hand is used up. */
        boolean isItem() {
            return this != RESET && this != UNTIE && (work > 1 && work < 6 || work >= 8);
        }

        boolean prosthetic() {
            return this == PROSTHETIC_ARM || this == PROSTHETIC_LEG;
        }

        boolean atEnd() {
            return compareTo(TOURNIQUET) >= 0 && compareTo(RESET) <= 0;
        }

        /** Something one can do to the dead. */
        boolean forDead() {
            return this == EXAMINE || this == CPR || this == SAW || this == PULL;
        }
    }

    /**
     * Tells everyone who can see it what a player starts to do, or that it is over when {@code ticks} is 0.
     *
     * @param left  the left hand holds the tool
     * @param depth of an arrow under the skin, in blocks
     * @param held  a step is being done by hand: the work goes on until the server says otherwise
     */
    record Working(int entity, int target, Kind kind, String region, int ticks, boolean left, float depth, boolean held) implements CustomPacketPayload {
        Working(int entity, int target, Kind kind, String region, int ticks, boolean left, float depth) {
            this(entity, target, kind, region, ticks, left, depth, false);
        }

        static final Type<Working> TYPE = new Type<>(Injuries.id("working"));
        static final StreamCodec<ByteBuf, Working> CODEC = Net.Traffic.REACTIONS.counted(StreamCodec.of((buf, w) -> {
            ByteBufCodecs.VAR_INT.encode(buf, w.entity);
            ByteBufCodecs.VAR_INT.encode(buf, w.target);
            ByteBufCodecs.VAR_INT.encode(buf, w.kind.ordinal());
            ByteBufCodecs.STRING_UTF8.encode(buf, w.region);
            ByteBufCodecs.VAR_INT.encode(buf, w.ticks);
            buf.writeBoolean(w.left);
            buf.writeFloat(w.depth);
            buf.writeBoolean(w.held);
        }, buf -> new Working(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), Kind.values()[ByteBufCodecs.VAR_INT.decode(buf)],
                ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readBoolean(), buf.readFloat(), buf.readBoolean())));

        @Override
        public Type<Working> type() {
            return TYPE;
        }
    }

    /** What came off and is in the other hand of the one who sawed, or nothing once it is put down. */
    record Held(int entity, ItemStack piece) implements CustomPacketPayload {
        static final Type<Held> TYPE = new Type<>(Injuries.id("held"));
        static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, Held> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Held::entity, ItemStack.OPTIONAL_STREAM_CODEC, Held::piece, Held::new);

        @Override
        public Type<Held> type() {
            return TYPE;
        }
    }

    /** What the key for arrows asks for: pull one out, or only snap off its shaft. */
    record Grab(boolean snap) implements CustomPacketPayload {
        static final Type<Grab> TYPE = new Type<>(Injuries.id("grab"));
        static final StreamCodec<ByteBuf, Grab> CODEC = ByteBufCodecs.BOOL.map(Grab::new, Grab::snap);

        @Override
        public Type<Grab> type() {
            return TYPE;
        }
    }

    /**
     * What a client wants done with the item in one hand. Only a wish: {@link #ask} decides.
     *
     * @param region "" for wherever the crosshair points or it is needed most
     * @param wound  which arrow, as a place in the body's list, or -1
     * @param steps  the client does the step by hand and will report how it went
     */
    record Ask(boolean offhand, int target, String region, int wound, boolean steps) implements CustomPacketPayload {
        static final Type<Ask> TYPE = new Type<>(Injuries.id("treat"));
        static final StreamCodec<ByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Ask::offhand, ByteBufCodecs.VAR_INT, Ask::target,
                ByteBufCodecs.stringUtf8(64), Ask::region, ByteBufCodecs.VAR_INT, Ask::wound, ByteBufCodecs.BOOL, Ask::steps, Ask::new);

        Ask(boolean offhand, int target, String region, int wound) {
            this(offhand, target, region, wound, false);
        }

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /**
     * How a step by hand went. Only a claim: {@link #step} decides what it is worth.
     *
     * @param quality 0 to 1
     * @param tight   for a bandage, how hard it was pulled, 0 to 1
     * @param off     broken off
     */
    record Step(int target, String region, float quality, float tight, boolean off) implements CustomPacketPayload {
        static final Type<Step> TYPE = new Type<>(Injuries.id("step"));
        static final StreamCodec<ByteBuf, Step> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Step::target, ByteBufCodecs.stringUtf8(64), Step::region,
                ByteBufCodecs.FLOAT, Step::quality, ByteBufCodecs.FLOAT, Step::tight, ByteBufCodecs.BOOL, Step::off, Step::new);

        @Override
        public Type<Step> type() {
            return TYPE;
        }
    }

    private static final class Running {
        final LivingEntity target;
        Working what;
        int start;
        final int slot;
        /** How well it is done; a tap does it fairly. */
        float quality = FAIR, tight = 0.5f;
        /** A step by hand has not been reported yet. */
        boolean waiting;
        final InteractionHand hand;
        final Vec3 place;
        /** Share of the time and of the treatment so far. */
        float time, done;
        boolean used;
        /** When the patient may next flinch, and how often they have. */
        int next, struggles;
        /** For the history: whether hands did a step, and what was in them. */
        boolean byHand;
        final Component item;
        /** What was in the hand; an operation wears it out even when it is broken off. */
        final ItemStack tool;
        /** What it was; a stack that has been used up forgets. */
        final Item kindOfTool;
        /** What the other hand held, for what takes both. */
        ItemStack other;
        /** Where the patient lay or stood when it began. */
        final Vec3 patientPlace;
        /** An operation has cut the body open, and how it then ended. */
        boolean opened;
        String how;
        /** A saw has come through, and what came off is in the other hand until it is put down. */
        boolean off;
        LivingEntity limb;

        Running(ServerPlayer player, LivingEntity target, Working what, InteractionHand hand) {
            this.target = target;
            this.what = what;
            this.hand = hand;
            var held = player.getItemInHand(hand);
            tool = held;
            kindOfTool = held.getItem();
            patientPlace = target.position();
            item = held.isEmpty() ? Component.translatable("realhumancraft.hands") : held.getHoverName().copy();
            start = player.server.getTickCount();
            slot = player.getInventory().selected;
            place = player.position();
        }
    }

    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.45f, 0, 0), 1);
    /** How often a shaft breaks when it is pulled by hand. */
    private static final float BREAKS = 0.3f;
    /** Ticks to pull out the least deep arrow, and more for each block of depth. */
    private static final float SHALLOW = 34, DEEPER = 260;
    /** What a whole dose adds: painkiller above 1 is too much; the bags as shares of all blood. */
    private static final float NUMBS = 0.7f, SALINE = 0.12f, BLOOD_BAG = 0.3f;

    /** What a tap or the simple mode is worth: from here up nothing goes wrong. */
    static final float FAIR = 0.6f;
    /** A needle further off than this has missed. */
    static final float MISSED = 0.25f;
    /** From here on the history says it went well. */
    static final float WELL = 0.85f;
    /** A bandage looser than the first holds back less, one tighter than the second cuts a limb off. */
    static final float LOOSE = 0.3f, TIGHT = 0.75f;
    /** Ticks no hand does a step in, and after which it is given up. */
    static final int LEAST = 15, MOST = 600;
    /** Ticks a mask is held to be at its fullest; {@link #FAIR} of that is one dose. */
    static final int HOLD_FULL = 100;
    /** Ticks into an operation at which the body is cut open. */
    static final int OPENS = 80;
    /** Ticks into sawing from which the flesh and bone are hurt, and ticks a corpse takes. */
    static final int SAWS = 60, CORPSE_SAWS = 160;
    /** Shares of a saw's work: where a step by hand waits, the limb comes free and it is put down; as in work.rs. */
    static final float SAW_HELD = 0.34f, SAW_OFF = 0.7f, SAW_LAID = 0.82f;

    private static final Map<ServerPlayer, Running> RUNNING = new HashMap<>();

    /** How long this player's work takes; for tests. */
    static int ticks(ServerPlayer player) {
        return RUNNING.get(player).what.ticks;
    }

    static boolean busy(ServerPlayer player) {
        return RUNNING.containsKey(player);
    }

    static boolean waiting(ServerPlayer player) {
        var r = RUNNING.get(player);
        return r != null && r.waiting;
    }

    /** True if this is done by hand: all that the body screen starts, except taking something off. */
    static boolean stepped(Kind kind, LivingEntity body, String region) {
        return switch (kind) {
            case TOURNIQUET -> Vitals.get(body, region + ".tourniquet") == 0;
            case SAW -> body.isAlive();
            case BANDAGE, KIT, SPLINT, CAST, ANTISEPTIC, SALVE, SUTURE, RESET, PAINKILLER, REVERSAL, ANTIBIOTIC, LOCAL, MASK, SURGERY, TRANSPLANT, BOOSTER, EPINEPHRINE, SALINE, BLOOD, PULL, BREAK -> true;
            default -> false;
        };
    }

    private static boolean needle(Kind kind) {
        return kind.work > 1 && kind.work < 5;
    }

    /**
     * How a step went, from a client. It must belong to the work that runs; one that comes too early is worth no more
     * than a tap. True if it was taken.
     */
    static boolean step(ServerPlayer player, Step step, int now) {
        var r = RUNNING.get(player);
        if (r == null || !r.waiting || r.what.target != step.target || !r.what.region.equals(step.region)) return false;
        if (step.off) {
            stop(player, r);
            return true;
        }
        if (Float.isNaN(step.quality) || Float.isNaN(step.tight)) return false;
        r.quality = Math.clamp(step.quality, 0, 1);
        r.tight = Math.clamp(step.tight, 0, 1);
        int spent = now - r.start;
        if (spent < LEAST) {
            r.quality = Math.min(r.quality, FAIR);
            r.tight = 0.5f;
        }
        // A mask can't have been held longer than the work has run.
        if (r.what.kind == Kind.MASK) r.quality = Math.min(r.quality, spent / (float) HOLD_FULL);
        // Nor can anyone operate well in a moment.
        if (((r.what.kind == Kind.SURGERY || r.what.kind == Kind.TRANSPLANT) && spent < OPENS) || (r.what.kind == Kind.SAW && spent < SAWS)) r.quality = Math.min(r.quality, FAIR);
        if (needle(r.what.kind) && r.quality < MISSED) {
            add(r.target, r.what.region + ".bruise", 0.3f, 1);
            record(player, r, "missed");
            stop(player, r);
            player.displayClientMessage(Component.translatable("realhumancraft.missed"), true);
            return true;
        }
        // The new bandage goes where the old one was.
        if (r.what.kind == Kind.BANDAGE) remove(r.target, r.what.region + ".bandage", r.what.region + ".tight");
        r.waiting = false;
        if (r.quality >= FAIR) Care.calm(r.target);
        // Never done sooner than by a tap, and the hands still have to finish.
        var w = r.what;
        int ticks = spent < w.ticks / 2 ? w.ticks : spent + w.ticks / 2;
        // A saw goes on from the stroke it is at, so that nothing of it is left out.
        if (w.kind == Kind.SAW) {
            ticks = w.ticks;
            r.start = now - Math.min(spent, Math.round(SAW_HELD * ticks));
        }
        r.what = new Working(w.entity, w.target, w.kind, w.region, ticks, w.left, w.depth);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, r.what);
        return true;
    }

    private static void remove(LivingEntity body, String... keys) {
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        for (String key : keys) state.remove(key);
        body.setData(Injuries.STATE, state);
    }

    /** A wound that only hands behind one's own back would reach: every open one in the chest or belly is there. */
    static boolean onBack(LivingEntity body, String region) {
        if (!region.equals("chest") && !region.equals("belly")) return false;
        var open = Marks.of(body).stream().filter(m -> m.region().equals(region) && m.peak() > 0 && m.kind() > 0).toList();
        return !open.isEmpty() && open.stream().allMatch(m -> m.spot().z < 0.3);
    }

    private static boolean hasHand(ServerPlayer player) {
        return !Vitals.out(player) && !(Vitals.armLost(player, HumanoidArm.LEFT) && Vitals.armLost(player, HumanoidArm.RIGHT));
    }

    /** Depth past which what is stuck had better stay in until a doctor takes it out, and when someone was told so. */
    static final float DEEP = 0.5f;
    private static final Map<ServerPlayer, Long> WARNED = new java.util.WeakHashMap<>();

    /**
     * One who reaches for something stuck deep is told first to leave it in: out, the wound bleeds freely (tahap 6,
     * L4-140). A second try within five seconds pulls it anyway. True while it waits for that.
     */
    static boolean warned(ServerPlayer player, Stuck stuck) {
        if (stuck.depth() < DEEP || stuck.sting()) return false;
        long now = player.level().getGameTime();
        Long at = WARNED.get(player);
        if (at != null && now - at < 100) {
            WARNED.remove(player);
            return false;
        }
        WARNED.put(player, now);
        player.displayClientMessage(Component.translatable("realhumancraft.stuck.leave_it", Injuries.name(stuck.region())), true);
        return true;
    }

    static void grab(ServerPlayer player, boolean snap) {
        // A weapon someone looks at comes before what is in their own body.
        if (Wedged.grab(player)) return;
        var all = Stuck.of(player);
        if (all.isEmpty()) return;
        var first = next(player, ItemStack.EMPTY);
        if (first != null && !snap && warned(player, first)) return;
        if (all.stream().noneMatch(Stuck::whole)) player.displayClientMessage(Component.translatable("realhumancraft.needsTool"), true);
        // A stinger has no shaft to break.
        else if (next(player, ItemStack.EMPTY).weapon()) start(player, player, Kind.PULL, InteractionHand.MAIN_HAND);
        else start(player, player, next(player, ItemStack.EMPTY).sting() ? Kind.PULL : snap ? Kind.SNAP : player.getRandom().nextFloat() < BREAKS ? Kind.BREAK : Kind.PULL, InteractionHand.MAIN_HAND);
    }

    /** For the key hints: true if there is something for this treatment to do, or a client can't tell. */
    static boolean treats(Kind kind, LivingEntity body) {
        return Anatomy.of(body) == null || place(kind, body, false) != null;
    }

    /** What the item would do; null for what has no body screen. */
    static Kind kindOf(ItemStack stack) {
        return stack.getItem() instanceof Things.Treatment t ? t.kind : stack.is(Things.TONGS) || stack.is(Things.TWEEZERS) ? Kind.PULL : null;
    }

    /** What the item in this hand would do with what the other one holds. */
    static Kind kindOf(net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        return Grafts.pair(player, hand) != null ? Kind.TRANSPLANT : kindOf(player.getItemInHand(hand));
    }

    /**
     * Whether an item makes sense on a region. The one rule for this: the body screen darkens what it refuses and the
     * server refuses it too.
     */
    static boolean fits(Kind kind, LivingEntity body, String region) {
        var anatomy = Anatomy.of(body);
        if (anatomy == null || !anatomy.regions().contains(region)) return false;
        boolean lost = Vitals.get(body, region + ".lost") > 0, limb = region.contains("arm") || region.contains("thigh") || region.contains("shin") || region.contains("leg");
        return switch (kind) {
            // Goes anywhere, also on a stump; on a whole place it does nothing.
            case BANDAGE, UNWRAP -> true;
            // One tied on what is left of a sawn limb can still come off.
            case TOURNIQUET -> limb && (!lost || Vitals.get(body, region + ".tourniquet") > 0);
            case UNTIE -> limb && (!lost || Vitals.get(body, region + ".tourniquet") > 0 || Prosthetics.on(body, region));
            case PROSTHETIC_ARM, PROSTHETIC_LEG -> Prosthetics.takes(body, region, kind == Kind.PROSTHETIC_LEG) || wears(kind, body, region);
            case SAW -> limb && !lost && severable(body);
            // Which limb fits depends on what is in the hand: see Grafts.
            case TRANSPLANT -> flesh(body) && Grafts.stump(body, region) && !Prosthetics.on(body, region);
            case SPLINT -> !lost && limb && Vitals.get(body, region + ".splint") == 0 && Vitals.get(body, region + ".cast") == 0;
            case CAST -> !lost && limb && Vitals.get(body, region + ".cast") == 0;
            case ANTISEPTIC, SALVE, SUTURE, RESET, KIT -> need(kind, body, region) > 0;
            case LOCAL, MASK, SURGERY -> need(kind, body, region) > 0;
            case PULL, BREAK, SNAP -> Stuck.of(body).stream().anyMatch(s -> s.region().equals(region) && (kind == Kind.PULL || !s.sting()));
            // A body without the usual place takes it anywhere.
            default -> !lost && (site(kind, region) || anatomy.regions().stream().noneMatch(r -> site(kind, r)));
        };
    }

    /** A prosthetic of this kind sits there; the item takes it off again. */
    private static boolean wears(Kind kind, LivingEntity body, String region) {
        return kind.prosthetic() && Prosthetics.on(body, region) && Prosthetics.leg(region) == (kind == Kind.PROSTHETIC_LEG);
    }

    /** Flesh one can saw through: nothing of bone, metal or slime; the living dead only once they are down for good. */
    private static boolean severable(LivingEntity body) {
        var made = Bodies.of(body);
        return made == Bodies.Kind.FLESH || made == Bodies.Kind.UNDEAD && !body.isAlive();
    }

    /** Where a needle goes. */
    private static boolean site(Kind kind, String region) {
        return switch (kind) {
            case PAINKILLER, REVERSAL, ANTIBIOTIC -> region.contains("upper_arm") || region.contains("thigh");
            case BOOSTER -> region.equals("belly");
            case EPINEPHRINE -> region.contains("thigh") || region.equals("belly");
            case SALINE, BLOOD -> region.contains("forearm") || region.contains("thigh");
            default -> true;
        };
    }

    /** True if aiming at this region sends the item there; also what lights up under the crosshair. */
    static boolean takes(Kind kind, LivingEntity body, String region) {
        return fits(kind, body, region) && (needle(kind) || kind == Kind.PULL || urgency(kind, body, region) > 0);
    }

    /** How much a region calls for this item, to order the choices; 0 when nothing there asks for it. */
    static float urgency(Kind kind, LivingEntity body, String region) {
        if (kind == Kind.TRANSPLANT) return 1;
        if (kind.atEnd() || kind == Kind.LOCAL) return need(kind, body, region);
        if (kind == Kind.BANDAGE && Vitals.get(body, region + ".bandage") > 0.6f) return 0;
        float open = 0;
        for (String wound : List.of(".cut", ".hole", ".burn", ".bite", ".infection")) open = Math.max(open, Vitals.get(body, region + wound));
        return 2 * Vitals.get(body, region + ".bleed") + open;
    }

    /** The body a wish from a client is about, if this player can get their hands on it; also a dead one. */
    static LivingEntity reached(ServerPlayer player, int id) {
        var target = id == player.getId() ? player : player.level().getEntity(id) instanceof LivingEntity l ? l : null;
        if (target == null || !player.isAlive() || player.isSpectator() || !hasHand(player)) return null;
        if (target != player && (target.distanceTo(player) > 3.5 || !player.canInteractWithEntity(target, 1) || !player.hasLineOfSight(target))) return null;
        return target;
    }

    /** A wish from a client, or a tap. Everything in it is checked; a wrong one changes nothing. */
    static boolean ask(ServerPlayer player, Ask ask) {
        var hand = ask.offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var kind = kindOf(player, hand);
        var target = reached(player, ask.target);
        // An empty hand has one thing to do by itself, and only by hand.
        if (kind == null && player.getItemInHand(hand).isEmpty() && !ask.region.isEmpty() && target != null)
            kind = Prosthetics.on(target, ask.region) ? Kind.UNTIE : ask.steps ? Kind.RESET : null;
        if (kind == Kind.TRANSPLANT && target != null && Prosthetics.on(target, ask.region)) {
            player.displayClientMessage(Component.translatable("realhumancraft.prostheticFirst"), true);
            return false;
        }
        if (kind == null || target == null || !target.isAlive() && kind != Kind.SAW && kind != Kind.PULL || Vitals.useless(player, hand)) return false;
        String region = ask.region.isEmpty() ? null : ask.region;
        if (region != null && !fits(kind, target, region)) return false;
        // Aiming counts only where there is something for the item to do, or a healthy part would swallow it.
        // A living limb is never taken off by aim alone.
        if (kind == Kind.TRANSPLANT) {
            if (region == null || !ask.steps) {
                player.displayClientMessage(Component.translatable("realhumancraft.transplantScreen", KeyPlan.keys()), true);
                return false;
            }
            if (!Grafts.fits(player, hand, target, region)) return false;
        }
        if (region == null && ask.wound < 0 && target != player && (kind != Kind.SAW || !target.isAlive()) && Hitboxes.aimed(target, player) instanceof String aimed && takes(kind, target, aimed)) region = aimed;
        if (kind == Kind.PULL) {
            var all = new ArrayList<>(Stuck.of(target));
            int at = ask.wound;
            var tool = tool(player, hand);
            if (at >= all.size() || at >= 0 && region != null && !all.get(at).region().equals(region)) return false;
            if (at >= 0 && tool.is(Things.TWEEZERS) && !holds(tool, all.get(at))) {
                player.displayClientMessage(Component.translatable("realhumancraft.tweezersWhole"), true);
                return false;
            }
            for (int i = all.size() - 1; at < 0 && region != null && i >= 0; i--) if (all.get(i).region().equals(region) && holds(tool, all.get(i))) at = i;
            if (at < 0 && region != null) return false;
            if (at >= 0 && at < all.size() - 1) {
                // Whoever pulls takes the newest one, so the chosen one becomes that.
                all.add(all.remove(at));
                Stuck.set(target, all);
            }
            region = null;
        }
        return start(player, target, kind, hand, region, ask.steps);
    }

    /** Returns false if it can't start now. */
    static boolean start(ServerPlayer player, LivingEntity target, Kind kind, InteractionHand hand) {
        return start(player, target, kind, hand, null, false);
    }

    /** @param chosen the region, or null for the one that needs it most */
    private static boolean start(ServerPlayer player, LivingEntity target, Kind kind, InteractionHand hand, String chosen, boolean steps) {
        if (busy(player) || Dressing.busy(player) || !hasHand(player)) return false;
        boolean left = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.LEFT);
        // A hand that is gone leaves the work to the other one.
        if (Vitals.armLost(player, left ? HumanoidArm.LEFT : HumanoidArm.RIGHT)) left = !left;
        var tool = tool(player, hand);
        var arrow = kind.work >= 0 && kind.work <= 1 ? next(target, tool) : null;
        if (kind.work >= 0 && kind.work <= 1 && arrow == null) {
            if (tool.is(Things.TWEEZERS) && !Stuck.of(target).isEmpty()) player.displayClientMessage(Component.translatable("realhumancraft.tweezersWhole"), true);
            return false;
        }
        if (kind == Kind.SAW && chosen == null) {
            if (target.isAlive()) {
                player.displayClientMessage(Component.translatable("realhumancraft.sawChoose"), true);
                return false;
            }
            if (Hitboxes.aimed(target, player) instanceof String aimed && fits(kind, target, aimed)) chosen = aimed;
        }
        String region = arrow != null ? arrow.region() : chosen != null ? chosen : place(kind, target, left);
        if (region == null) {
            player.displayClientMessage(Component.translatable(kind.atEnd() || kind == Kind.LOCAL ? "realhumancraft.nothingToDo" : "realhumancraft.noWound"), true);
            return false;
        }
        // Nobody saws off the arm that holds the saw.
        if (kind == Kind.TRANSPLANT && target == player && region.contains("arm") && region.startsWith(left ? "left_" : "right_")) left = !left;
        if (kind == Kind.SAW && target == player && region.contains("arm") && region.startsWith(left ? "left_" : "right_")) {
            player.displayClientMessage(Component.translatable("realhumancraft.sawOwnArm"), true);
            return false;
        }
        if (kind.prosthetic() && !wears(kind, target, region) && !Prosthetics.healed(target, region)) {
            player.displayClientMessage(Component.translatable("realhumancraft.stumpOpen"), true);
            return false;
        }
        boolean own = target == player && region.contains("arm");
        if (own && region.startsWith(left ? "left_" : "right_")) {
            // No hand reaches its own arm.
            left = !left;
            if (Vitals.armLost(player, left ? HumanoidArm.LEFT : HumanoidArm.RIGHT)) return false;
        }
        if ((kind == Kind.BANDAGE || kind == Kind.KIT || kind == Kind.SURGERY) && target == player && onBack(target, region)) {
            player.displayClientMessage(Component.translatable("realhumancraft.screen.noback"), true);
            return false;
        }
        // By hand, the old one comes off and the new one goes on in one step.
        steps &= stepped(kind, target, region);
        if (kind == Kind.BANDAGE && !steps && Vitals.get(target, region + ".bandage") > 0.02f) kind = Kind.UNWRAP;
        if (kind == Kind.TOURNIQUET && Vitals.get(target, region + ".tourniquet") > 0 || wears(kind, target, region)) kind = Kind.UNTIE;
        float ticks = arrow != null ? (SHALLOW + DEEPER * Math.max(0, arrow.depth() - 0.08f)) * (tool.is(Things.TWEEZERS) ? 1.5f : 1) * (arrow.bone() ? 1.7f : 1)
                : kind == Kind.SAW && !target.isAlive() ? CORPSE_SAWS : kind.ticks, pace = Vitals.pace(player) * Gait.pace(player);
        var what = new Working(player.getId(), target.getId(), kind, region, Math.round(ticks / pace), left, arrow == null ? 0 : arrow.depth(), steps);
        var running = new Running(player, target, what, hand);
        if (kind == Kind.TRANSPLANT) running.other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        running.waiting = running.byHand = steps;
        running.next = running.start + Care.FIRST;
        RUNNING.put(player, running);
        if (kind == Kind.SNAP) Vitals.react(player, "snap", pace);
        else PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, what);
        return true;
    }

    /** Where a treatment goes, or null when there is nothing to treat. */
    private static String place(Kind kind, LivingEntity body, boolean left) {
        var anatomy = Anatomy.of(body);
        if (anatomy == null) return null;
        if (kind.atEnd() || kind == Kind.LOCAL) return needs(kind, body, anatomy);
        String own = left ? "left_" : "right_", other = left ? "right_" : "left_";
        List<String> wished = switch (kind) {
            case PAINKILLER, REVERSAL, ANTIBIOTIC -> List.of(other + "upper_arm", own + "thigh", other + "thigh");
            case BOOSTER, WASH -> List.of("belly");
            case SEW -> Clothes.torn(body) instanceof String hole ? List.of(hole) : List.of();
            case EXAMINE, CPR -> List.of("chest");
            case EPINEPHRINE -> List.of(own + "thigh", other + "thigh", "belly");
            case SALINE, BLOOD -> List.of(other + "forearm", own + "thigh", other + "thigh");
            case BANDAGE -> Bodies.toBandage(body) instanceof String wound ? List.of(wound) : List.of();
            default -> anatomy.regions();
        };
        var found = wished.stream().filter(r -> anatomy.regions().contains(r) && Vitals.get(body, r + ".lost") == 0 || kind == Kind.BANDAGE).findFirst();
        return found.orElse(kind == Kind.BANDAGE ? null : anatomy.regions().getFirst());
    }

    /** The region that needs this most, or null; a tourniquet with nothing left to stop is one to take off. */
    private static String needs(Kind kind, LivingEntity body, Anatomy anatomy) {
        String worst = null, tied = null;
        float most = 0;
        for (int i = 0; i < anatomy.regions().size(); i++) {
            String region = anatomy.regions().get(i);
            if (kind == Kind.TOURNIQUET && Vitals.get(body, region + ".tourniquet") > 0 || wears(kind, body, region)) tied = region;
            boolean lost = Vitals.get(body, region + ".lost") > 0;
            float need = need(kind, body, region);
            if (need <= most) continue;
            most = need;
            // What is gone cannot be tied; the next one towards the torso can.
            int inner = (int) anatomy.inner()[i];
            worst = lost && inner >= 0 && kind != Kind.KIT && !kind.prosthetic() ? anatomy.regions().get(inner) : region;
        }
        return worst != null ? worst : tied;
    }

    /** How much one region needs one of the things that are done all at once. */
    private static float need(Kind kind, LivingEntity body, String region) {
        boolean limb = region.contains("arm") || region.contains("thigh") || region.contains("shin"), lost = Vitals.get(body, region + ".lost") > 0;
        return switch (kind) {
            case TOURNIQUET -> {
                String artery = region.contains("upper_arm") ? "artery_arm_" : region.contains("thigh") ? "artery_thigh_" : null;
                float torn = artery == null ? 0 : Vitals.get(body, artery + (region.startsWith("left_") ? "left" : "right"));
                float bleeds = Math.max(Vitals.get(body, region + ".bleed"), torn);
                yield limb && bleeds > 0.1f && Vitals.get(body, region + ".tourniquet") == 0 ? bleeds : 0;
            }
            // A stump that is still open is found too, so that it can say why not.
            case PROSTHETIC_ARM, PROSTHETIC_LEG -> Prosthetics.takes(body, region, kind == Kind.PROSTHETIC_LEG) ? Prosthetics.healed(body, region) ? 1 : 0.1f : 0;
            // A broken bone, or a joint that was just put back.
            case SPLINT, CAST -> limb && !lost && (kind == Kind.CAST || Vitals.get(body, region + ".splint") == 0) && Vitals.get(body, region + ".cast") == 0
                    ? Math.max(Vitals.get(body, region + ".bone") >= 0.5f ? Vitals.get(body, region + ".bone") : 0, Vitals.get(body, region + ".loose")) : 0;
            // Not while most of the last lot is still there.
            case SALVE -> !lost && Vitals.get(body, region + ".salve") < 0.5f ? Vitals.get(body, region + ".burn") : 0;
            case RESET -> lost ? 0 : Vitals.get(body, region + ".dislocated");
            case ANTISEPTIC -> {
                float open = 0;
                for (String wound : List.of(".cut", ".hole", ".burn", ".bite")) open = Math.max(open, Vitals.get(body, region + wound));
                float germs = Vitals.get(body, region + ".infection");
                yield lost ? 0 : germs > 0 ? 1 + germs : open > 0.1f ? open : 0;
            }
            case SUTURE -> !lost && Vitals.get(body, region + ".stuck") == 0 && Vitals.get(body, region + ".cut") >= 0.2f ? Vitals.get(body, region + ".cut") : 0;
            // Where a bandage has something to do: it bleeds or lies open, also on a stump.
            case KIT -> {
                float open = Vitals.get(body, region + ".bleed");
                for (String wound : List.of(".cut", ".hole", ".burn", ".bite")) open = Math.max(open, Vitals.get(body, region + wound));
                yield open > 0.1f ? open : 0;
            }
            // Any living place that is not already numb; a tap takes the one that hurts most.
            case LOCAL -> flesh(body) && !lost && Vitals.get(body, region + ".numb") < 0.5f ? 0.01f + Vitals.pain(body, region) : 0;
            case MASK -> flesh(body) && region.equals("head") && !lost ? 1 : 0;
            // The limb that is poisoned or dead calls for it.
            case SAW -> fits(kind, body, region) ? 0.01f + Math.max(Vitals.get(body, region + ".rot"), Math.max(Vitals.get(body, region + ".wither"), Vitals.get(body, region + ".infection"))) : 0;
            case SURGERY -> flesh(body) && !lost ? Math.max(organHurt(Injuries.of(body), Anatomy.of(body), region), Vitals.get(body, region + ".crooked")) : 0;
            default -> 0;
        };
    }

    /** Living flesh; nothing else feels a needle or needs to sleep. */
    static boolean flesh(LivingEntity body) {
        return Bodies.of(body) == Bodies.Kind.FLESH;
    }

    /** The worst hurt of an organ or artery in a region, healed for good or not; 0 when all are whole. */
    static float organHurt(Map<String, Float> state, Anatomy anatomy, String region) {
        float worst = 0;
        for (String organ : anatomy.organsIn(region)) worst = Math.max(worst, Math.max(state.getOrDefault(organ, 0f), state.getOrDefault(organ + Anatomy.LASTING, 0f)));
        return worst > 0.05f ? worst : 0;
    }

    /** A moment of pain from work on a region: less on a numbed one, none for whoever is out. */
    private static float dulled(LivingEntity body, String region, float pain) {
        return Vitals.out(body) ? 0 : pain * (1 - 0.9f * Vitals.get(body, region + ".numb"));
    }

    /** The body is cut open; broken off from here, it stays open and the tool is worn all the same. */
    private static void incise(ServerPlayer player, Running r) {
        var body = r.target;
        String region = r.what.region;
        r.opened = r.used = true;
        float pain = dulled(body, region, 0.5f);
        open(body, region, 0.25f);
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        state.merge(region + ".cut", 0.5f, Math::max);
        state.merge("vital.blood", 0.04f, Float::sum);
        shock(player, body, state, pain);
        body.setData(Injuries.STATE, state);
        Marks.cut(body, region, state.get(region + ".cut"));
        Vitals.watch(body);
    }

    /** The end of the stump is cut fresh, so that there is something to join to. */
    private static void freshen(ServerPlayer player, Running r) {
        var body = r.target;
        float pain = dulled(body, r.what.region, 0.5f);
        r.opened = true;
        open(body, r.what.region, 0.15f);
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        state.merge("vital.blood", 0.04f, Float::sum);
        shock(player, body, state, pain);
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
    }

    private static void shock(ServerPlayer player, LivingEntity body, Map<String, Float> state, float pain) {
        if (pain <= 0.1f) return;
        state.merge("vital.pain", pain, (a, b) -> Math.min(1, a + b));
        // Awake it is a shock: the heart races, the legs give, and some pass out.
        state.merge("vital.adrenaline", 0.25f, (a, b) -> Math.min(1, a + b));
        state.merge("vital.weak", 0.3f, Math::max);
        if (body instanceof ServerPlayer && state.get("vital.pain") >= 0.8f && player.getRandom().nextBoolean()) state.put("vital.out", 12f);
    }

    /** The saw is in: broken off from here, a deep cut and a hurt bone stay. */
    private static void sawIn(ServerPlayer player, Running r) {
        var body = r.target;
        String region = r.what.region;
        r.opened = r.used = true;
        float pain = dulled(body, region, 0.5f);
        open(body, region, 0.3f);
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        state.merge(region + ".cut", 0.8f, Math::max);
        state.merge(region + ".bone", 0.6f, Math::max);
        shock(player, body, state, pain);
        body.setData(Injuries.STATE, state);
        Marks.cut(body, region, state.get(region + ".cut"));
        Vitals.watch(body);
    }

    /** Where the hand puts down what it sawed off: beside the patient, on the side of that hand. */
    static Vec3 laySpot(LivingEntity helper, LivingEntity patient, boolean left) {
        Vec3 ahead = patient.position().subtract(helper.position()).multiply(1, 0, 1);
        ahead = ahead.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, helper.getYRot()) : ahead.normalize();
        boolean high = patient != helper && (OperatingTable.under(patient) || Stretcher.carrying(patient) != null);
        Vec3 at = helper.position().add(ahead.scale(patient == helper ? 0.2 : 0.4)).add(layWay(ahead, left).scale(patient == helper ? 0.6 : 0.4));
        return new Vec3(at.x, high ? patient.getY() + 0.15 : helper.getY() + 0.2, at.z);
    }

    /** To the side of the hand that does not hold the tool. */
    private static Vec3 layWay(Vec3 ahead, boolean left) {
        return new Vec3(ahead.z, 0, -ahead.x).scale(left ? -1 : 1);
    }

    /** What was held is put down; off a corpse it goes into the pack, and nowhere else if that has room. */
    private static void lay(ServerPlayer player, Running r) {
        var piece = r.limb;
        r.limb = null;
        if (!player.isRemoved()) PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Held(player.getId(), ItemStack.EMPTY));
        Vec3 ahead = r.target.position().subtract(player.position()).multiply(1, 0, 1);
        ahead = ahead.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, player.getYRot()) : ahead.normalize();
        if (!r.target.isAlive() && !player.isRemoved() && Pieces.take(player, piece)) return;
        Pieces.lay(piece, laySpot(player, r.target, r.what.left), layWay(ahead, r.what.left));
    }

    /** The limb comes off as by any blade: stump, falling part and all that follows from them. */
    private static void amputate(ServerPlayer player, Running r) {
        var body = r.target;
        String region = r.what.region;
        if (!fits(Kind.SAW, body, region)) return;
        float bad = Math.max(0, FAIR - r.quality) / FAIR, pain = dulled(body, region, 0.6f);
        // Where `/bodysim amputate` takes off the middle of an upper or a lower part.
        float at = region.contains("upper_arm") || region.contains("thigh") ? 0.6f : 0.42f;
        var came = new ArrayList<LivingEntity>();
        Pieces.held = came;
        try {
            Injuries.hit(body, new Injuries.Blow(Injuries.Kind.SEVER, at * body.getMaxHealth() / 20, region, null, null, null, false, 0.67f * bad), false);
        } finally {
            Pieces.held = null;
        }
        // The other hand keeps hold of it, unless there is none or it is the arm being sawn.
        boolean free = !Vitals.armLost(player, r.what.left ? HumanoidArm.RIGHT : HumanoidArm.LEFT) && !(body == player && region.contains("arm"));
        for (var piece : came) {
            if (free && r.limb == null) r.limb = piece;
            else if (body.isAlive() || !Pieces.take(player, piece)) Pieces.drop(piece);
        }
        if (r.limb != null) PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Held(player.getId(), Pieces.stack(r.limb, Carry.mass(r.limb))));
        if (!body.isAlive()) return;
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        shock(player, body, state, pain);
        if (bad > 0 && !state.containsKey(region + ".tourniquet")) state.merge("vital.blood", 0.06f * bad, Float::sum);
        // With the last infected limb gone, so is the infection; Rust would find the same a moment later.
        state.keySet().removeIf(k -> k.endsWith(".rot") && state.containsKey(k.substring(0, k.length() - 4) + ".lost"));
        if (state.containsKey("vital.zombie") && state.keySet().stream().noneMatch(k -> k.endsWith(".rot"))) {
            state.remove("vital.zombie");
            state.remove("vital.bites");
        }
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
    }

    /** How the operation ends; Rust decides from all that helps or hinders. */
    private static void operate(ServerPlayer player, Running r, Map<String, Float> state) {
        var body = r.target;
        String region = r.what.region;
        var at = net.minecraft.core.BlockPos.containing(body.getX(), body.getY() + 0.5, body.getZ());
        int patient = Vitals.out(body) ? 2 : state.getOrDefault(region + ".numb", 0f) >= 0.5f ? 1 : 0;
        var outcome = Engine.surgery(r.quality, patient, body == player, body.level().getMaxLocalRawBrightness(at) / 15f, OperatingTable.under(body),
                state.getOrDefault(region + ".iodine", 0f), state.getOrDefault("vital.pain", 0f), state.getOrDefault("vital.blood", 0f), player.getRandom().nextFloat());
        float mends = outcome == Surgery.FAILED ? 0 : outcome == Surgery.FLAW ? 0.5f : 1;
        for (String organ : Anatomy.of(body).organsIn(region)) {
            float damage = state.getOrDefault(organ, 0f), lasting = state.getOrDefault(organ + Anatomy.LASTING, 0f);
            // Nerves and senses come back only partly.
            boolean fine = organ.startsWith("brain") || organ.startsWith("eye") || organ.startsWith("ear") || organ.startsWith("spine");
            float kept = lasting * (fine ? 0.5f : 0.3f), left = fine ? Math.max(kept, damage / 2) : kept;
            set(state, organ, damage + (left - damage) * mends);
            set(state, organ + Anatomy.LASTING, lasting + (kept - lasting) * mends);
        }
        set(state, region + ".crooked", state.getOrDefault(region + ".crooked", 0f) * (1 - mends));
        if (outcome == Surgery.FAILED) {
            state.merge(region + ".bleed", 0.4f, (a, b) -> Math.min(1, a + b));
            state.merge("vital.blood", 0.03f, Float::sum);
        } else state.remove(region + ".bleed");
        if (outcome == Surgery.INFECTED) state.merge(region + ".infection", 0.3f, (a, b) -> Math.min(0.9f, a + b));
        // Sewn up whatever came of it.
        state.computeIfPresent(region + ".cut", (k, v) -> Math.min(v, 0.25f));
        Marks.stitch(body, region, state, outcome == Surgery.FLAW ? 1.6f : 1);
        r.how = "surgery_" + outcome.name().toLowerCase(java.util.Locale.ROOT);
        player.displayClientMessage(Component.translatable("realhumancraft.how." + r.how), true);
    }

    private static void set(Map<String, Float> state, String key, float value) {
        if (value > 0.001f) state.put(key, value);
        else state.remove(key);
    }

    /** What the whole treatment does, all at once. */
    /** How practised someone is at treating, 0 to 1 (tahap 6, L4-135): it steadies the hand. */
    static final String MEDIC = "vital.medic";
    /** Treatments to go from nothing to as good as it gets, done well. */
    private static final float PRACTICE = 150;

    private static void finish(ServerPlayer player, Running r) {
        // Each treatment done by hand teaches a little, more when done well; a tap teaches nothing.
        if (r.quality != FAIR) Fallen.mark(player, MEDIC, Math.min(1, Vitals.get(player, MEDIC) + (0.3f + r.quality) / PRACTICE));
        var body = r.target;
        String region = r.what.region;
        // Its limb came off on the way.
        if (r.what.kind == Kind.SAW) return;
        if (r.what.kind == Kind.TRANSPLANT) {
            r.how = Grafts.join(player, r.hand, body, region, r.quality);
            return;
        }
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        switch (r.what.kind) {
            case TOURNIQUET -> {
                state.put(region + ".tourniquet", 0.01f);
                if (r.quality < FAIR) state.put(region + ".slack", 1 - r.quality / FAIR);
                else state.remove(region + ".slack");
            }
            case UNTIE -> {
                if (state.remove(region + Prosthetics.KEY) instanceof Float grade) {
                    if (!player.getAbilities().instabuild) player.getInventory().placeItemBackInInventory(new ItemStack(Prosthetics.item(Prosthetics.leg(region), Math.round(grade))));
                    break;
                }
                state.remove(region + ".tourniquet");
                state.remove(region + ".slack");
                if (!player.getAbilities().instabuild) player.getInventory().placeItemBackInInventory(new ItemStack(Things.TOURNIQUET));
            }
            case PROSTHETIC_ARM, PROSTHETIC_LEG -> {
                if (r.kindOfTool instanceof Prosthetics.Prosthetic p) state.put(region + Prosthetics.KEY, (float) p.grade);
            }
            case SPLINT, CAST -> {
                // A cast takes the place of a splint, which goes back to whoever treats.
                if (r.what.kind == Kind.CAST && state.remove(region + ".splint") != null && !player.getAbilities().instabuild)
                    player.getInventory().placeItemBackInInventory(new ItemStack(Things.SPLINT));
                state.put(region + (r.what.kind == Kind.CAST ? ".cast" : ".splint"), 1f);
                if (r.quality >= FAIR) state.remove(region + ".crooked");
                // Splinted as it lay, a broken bone sets that way.
                else if (state.getOrDefault(region + ".bone", 0f) >= 0.5f) state.merge(region + ".crooked", 0.5f * (1 - r.quality / FAIR), Math::max);
            }
            case ANTISEPTIC -> disinfect(state, region, r.quality);
            case KIT -> {
                disinfect(state, region, r.quality);
                // The new bandage goes where the old one was.
                state.remove(region + ".bandage");
                state.remove(region + ".tight");
            }
            case SALVE -> {
                float covered = Math.min(1, r.quality / FAIR);
                if (covered > 0) state.put(region + ".salve", covered);
            }
            case SUTURE -> {
                // Neat stitches leave less of a scar, ragged ones more, and may give way.
                Marks.stitch(body, region, state, r.quality > FAIR ? 1 - (r.quality - FAIR) : 1 + (FAIR - r.quality) / 2);
                if (r.quality < FAIR) state.put(region + ".seam", 1 - r.quality / FAIR);
                else state.remove(region + ".seam");
                state.computeIfPresent(region + ".cut", (k, v) -> Math.min(v, 0.1f));
                state.remove(region + ".bleed");
            }
            case RESET -> {
                boolean right = r.quality >= FAIR;
                if (right) {
                    state.remove(region + ".dislocated");
                    state.put(region + ".loose", 1f);
                    sound(body, SoundEvents.BAMBOO_BREAK);
                }
                // The wrong way round it grinds, and in the end the bone gives.
                else if (r.quality < MISSED) state.merge(region + ".bone", 0.35f, (a, b) -> Math.min(1, a + b));
                float hurts = dulled(body, region, right ? 0.15f : 0.4f);
                if (hurts > 0) state.merge("vital.pain", hurts, (a, b) -> Math.min(1, a + b));
            }
            case MASK -> {
                var size = body.getDimensions(net.minecraft.world.entity.Pose.STANDING);
                // About the weight, from a person's 70 kilos in a person's box.
                float kilos = 70 * size.width() * size.width() * size.height() / (0.6f * 0.6f * 1.8f);
                state.merge("vital.inhaled", Engine.dose(r.quality / FAIR, kilos, state.getOrDefault("vital.blood", 0f)), (a, b) -> Math.min(4, a + b));
            }
            case SURGERY -> operate(player, r, state);
            default -> {}
        }
        var before = Injuries.of(body);
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
        // A hand that is taken off drops what it held.
        if (r.what.kind == Kind.UNTIE && body instanceof net.minecraft.world.entity.player.Player p) Gait.letGo(p, before);
        // The new speed is there at once, not only with the next round.
        if (Gait.likePerson(body) && (r.what.kind == Kind.UNTIE || r.what.kind.prosthetic())) Gait.apply(body);
        if (r.what.kind == Kind.KIT) {
            wrap(body, region, 1, FAIR, 0.5f);
            // A third of an injection, and it counts towards too much in the same way.
            add(body, "vital.numb", NUMBS / 3, 2);
        }
    }

    private static void disinfect(Map<String, Float> state, String region, float quality) {
        float germs = state.getOrDefault(region + ".infection", 0f), covered = Math.min(1, quality / FAIR);
        if (germs < 0.3f * covered * covered) state.remove(region + ".infection");
        else if (germs > 0) state.put(region + ".infection", Math.max(0.01f, germs - 0.2f * covered));
        // A brown stain that wears off.
        if (covered > 0) state.put(region + ".iodine", covered);
    }

    /** {@code share} of a whole bandage goes on. */
    /** One bandage put on by someone who is not a player, a villager, fairly and neither loose nor tight. */
    static void wrapped(LivingEntity body, String region) {
        wrap(body, region, 1, FAIR, 0.5f);
    }

    private static void wrap(LivingEntity body, String region, float share, float quality, float tight) {
        float layers = Math.max(0.1f, Math.min(1, quality / FAIR)) * (tight < LOOSE ? 0.5f : 1);
        add(body, region + ".bandage", share * layers, 1);
        boolean limb = region.contains("arm") || region.contains("thigh") || region.contains("shin");
        if (limb && tight > TIGHT) add(body, region + ".tight", share * (tight - TIGHT) / (1 - TIGHT), 1);
    }

    static void tick(int now) {
        if (RUNNING.isEmpty()) return;
        for (var player : List.copyOf(RUNNING.keySet())) {
            var r = RUNNING.get(player);
            if (r == null) continue;
            if (stops(player, r)) {
                stop(player, r);
                continue;
            }
            // While Rust rests the action waits, its clock with it.
            if (!Engine.Part.MOTION.ready() || !Engine.Part.VITALS.ready()) {
                r.start++;
                continue;
            }
            float before = r.time;
            r.time = Math.min(1, (now - r.start) / (float) r.what.ticks);
            hear(player, r.what.kind, before, r.time);
            if (r.what.kind == Kind.SURGERY && !r.opened && now - r.start >= OPENS) incise(player, r);
            if (r.what.kind == Kind.TRANSPLANT && !r.opened && now - r.start >= OPENS) freshen(player, r);
            if (r.what.kind == Kind.SAW && !r.opened && r.target.isAlive() && now - r.start >= SAWS) sawIn(player, r);
            // Nothing arrives before the step is done.
            if (r.waiting) {
                if (now >= r.next) {
                    r.next = now + Care.EVERY;
                    if (player.getRandom().nextFloat() < Care.chance(r.target, r.what.region)) {
                        boolean over = ++r.struggles >= Care.STRUGGLES;
                        Care.struggle(r.target, over);
                        if (over) {
                            record(player, r, "struggled");
                            stop(player, r);
                            player.displayClientMessage(Component.translatable("realhumancraft.struggled"), true);
                            continue;
                        }
                    }
                }
                if (now - r.start > (r.what.kind == Kind.TRANSPLANT ? 4 * MOST : r.what.kind == Kind.SURGERY ? 2 * MOST : MOST)) stop(player, r);
                continue;
            }
            if (r.what.kind == Kind.SAW && !r.off && r.time >= SAW_OFF) {
                r.off = r.opened = r.used = true;
                amputate(player, r);
            }
            if (r.limb != null && r.time >= SAW_LAID) lay(player, r);
            float done;
            try {
                done = r.what.kind.work < 0 ? (float) Math.floor(r.time) : Engine.workDone(r.what.kind.work, r.time);
            } catch (Engine.Waits w) {
                continue;
            }
            if (done > r.done && !r.what.kind.atEnd()) {
                if (!r.used) use(player, r);
                r.used = true;
                treat(player, r, done - r.done);
                r.done = done;
            }
            if (r.time < 1) continue;
            RUNNING.remove(player);
            if (r.what.kind.atEnd()) {
                // Nothing is done or used up before Rust has answered.
                try {
                    finish(player, r);
                } catch (Engine.Waits w) {
                    RUNNING.put(player, r);
                    continue;
                }
                // A transplant takes the limb and wears the tools itself.
                if (r.what.kind.isItem() && r.what.kind != Kind.TRANSPLANT) use(player, r);
            }
            record(player, r, r.how != null ? r.how : !r.byHand || r.what.kind == Kind.MASK ? "done" : r.quality >= WELL ? "well" : r.quality >= FAIR ? "fair" : "badly");
            // The old one is off, now the new one.
            if (r.what.kind == Kind.EXAMINE) Journal.examine(player, r.target);
            if (r.what.kind == Kind.UNWRAP) start(player, r.target, Kind.BANDAGE, r.hand, r.what.region, false);
        }
    }

    private static boolean stops(ServerPlayer player, Running r) {
        if (player.isRemoved() || !player.isAlive() || !hasHand(player) || r.target.isRemoved() || !r.target.isAlive() && !r.what.kind.forDead() || r.target.distanceTo(player) > 3.5) return true;
        if (r.what.kind == Kind.SNAP) return false;
        // A mask on someone else: a blow wakes them up to it, and whoever is awake can get away or fight it off.
        if ((r.what.kind == Kind.MASK || r.what.kind == Kind.SAW && !r.off) && r.target != player && r.target.isAlive() && (r.target.hurtTime >= 9
                || r.target instanceof ServerPlayer && !Vitals.out(r.target) && (r.target.swinging || r.target.position().distanceTo(r.patientPlace) > 1))) return true;
        // Nobody walks about while operating. Once a saw is through, the limb that is put down may nudge the feet.
        if ((r.what.kind == Kind.SURGERY || r.what.kind == Kind.SAW && !r.off || r.what.kind == Kind.TRANSPLANT) && (player.position().distanceTo(r.place) > 0.25 || player.getItemInHand(r.hand) != r.tool)) return true;
        if (r.what.kind == Kind.TRANSPLANT && player.getItemInHand(r.hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND) != r.other) return true;
        // Just hit, and not before it began: Minecraft counts down from ten.
        return player.hurtTime >= 9 && player.server.getTickCount() > r.start + 2 || player.position().distanceTo(r.place) > 0.6 || player.getInventory().selected != r.slot
                || !r.used && r.what.kind.isItem() && r.what.kind != Kind.TRANSPLANT && !(player.getItemInHand(r.hand).getItem() instanceof Things.Treatment);
    }

    private static void stop(ServerPlayer player, Running r) {
        RUNNING.remove(player);
        // Once it is off, it is off: the hand puts it down at once.
        if (r.limb != null) lay(player, r);
        // A limb that was not sewn on is still in the hand.
        if (r.opened && r.what.kind != Kind.TRANSPLANT) use(player, r);
        // Half a pull still tears, but not at a stinger, which sits in the skin.
        if (r.what.kind.work == 0 && r.what.depth > Stings.DEPTH && !r.waiting && r.done == 0 && r.time > 0.2f) open(r.target, r.what.region, r.time * 0.25f);
        if (r.used) record(player, r, "partly");
        if (player.isRemoved()) return;
        var w = r.what;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Working(w.entity, w.target, w.kind, w.region, 0, w.left, 0));
        player.displayClientMessage(Component.translatable(r.done > 0 && w.kind.isItem() ? "realhumancraft.partly" : "realhumancraft.stopped"), true);
    }

    /** One line in the patient's history: who, with what, where, and how it went. */
    private static void record(ServerPlayer player, Running r, String how) {
        Journal.note(r.target, "note.treated", player.getDisplayName(), r.item, Injuries.name(r.what.region), Component.translatable("realhumancraft.how." + how));
    }

    private static void use(ServerPlayer player, Running r) {
        if (r.what.kind.isItem()) {
            var stack = r.what.kind == Kind.SURGERY || r.what.kind == Kind.SAW ? r.tool : player.getItemInHand(r.hand);
            // What has several uses wears down instead; neither happens in creative.
            if (stack.isDamageableItem()) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(r.hand));
            else stack.consume(1, player);
            // A needle that was not quite on the spot.
            if (needle(r.what.kind) && r.quality < FAIR) add(r.target, r.what.region + ".bruise", (FAIR - r.quality) / 2, 1);
        }
        else if (r.what.kind.work == 0) {
            var tool = tool(player, r.hand);
            if (tool.is(Things.TONGS) || tool.is(Things.TWEEZERS)) tool.hurtAndBreak(1, player, tool == player.getMainHandItem() ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
    }

    private static void hear(ServerPlayer player, Kind kind, float before, float now) {
        if (kind == Kind.WASH) {
            if ((int) (before * 6) < (int) (now * 6)) sound(player, SoundEvents.PLAYER_SWIM);
        } else if (kind == Kind.ANTISEPTIC) {
            if (before < 0.3f && now >= 0.3f) sound(player, SoundEvents.BOTTLE_EMPTY);
        } else if (kind == Kind.SAW) {
            if ((int) (before * 16) < (int) (now * 16)) sound(player, SoundEvents.GRINDSTONE_USE);
        } else if (kind.work == 5 || kind.work == 6 || kind.work >= 8 || kind == Kind.SEW) {
            if ((int) (before * 8) < (int) (now * 8)) sound(player, SoundEvents.WOOL_PLACE);
        } else if (kind.work > 1) {
            if (before < 0.14f && now >= 0.14f) sound(player, SoundEvents.ITEM_FRAME_REMOVE_ITEM);
            if (kind == Kind.EPINEPHRINE && before < 0.38f && now >= 0.38f) sound(player, SoundEvents.TRIPWIRE_CLICK_ON);
        }
    }

    /** {@code share} of the whole treatment arrives. */
    private static void treat(ServerPlayer player, Running r, float share) {
        var body = r.target;
        String bandage = r.what.region + ".bandage";
        switch (r.what.kind) {
            case EXAMINE -> {}
            case WASH -> Clothes.washed(player, 1);
            case SEW -> {
                if (!player.getItemInHand(r.hand).is(Items.STRING)) return;
                player.getItemInHand(r.hand).consume(1, player);
                Clothes.sewn(player, r.what.region);
            }
            case CPR -> {
                if (body instanceof ServerPlayer p) Ghost.told(player, p, Ghost.attempt(p, Ghost.Way.CPR, player.getRandom().nextFloat()));
            }
            // Slow and along the way it went in tears less, yanked or slanted tears more.
            case PULL -> draw(player, body, tool(player, r.hand), r.quality < FAIR ? 1 + 2 * (FAIR - r.quality) : 1 - (r.quality - FAIR) / 2);
            case BREAK, SNAP -> snap(body, r.what.kind == Kind.BREAK ? 0.4f : 0.08f);
            case PAINKILLER -> add(body, "vital.numb", NUMBS * share, 2);
            // A second dose soon after is too much at once: see mind.rs.
            case REVERSAL -> add(body, "vital.reversal", share, 2);
            case ANTIBIOTIC -> add(body, "vital.antibiotic", share, 1);
            case LOCAL -> add(body, r.what.region + ".numb", share * Math.min(1, r.quality / FAIR), 1);
            case EPINEPHRINE -> add(body, "vital.adrenaline", share, 1);
            case BOOSTER -> add(body, "vital.boost", share, 1);
            case SALINE -> add(body, "vital.saline", SALINE * share, 0.5f);
            case BLOOD -> add(body, "vital.transfused", BLOOD_BAG * share, 0.6f);
            case BANDAGE -> wrap(body, r.what.region, share, r.quality, r.tight);
            case UNWRAP -> {
                add(body, bandage, -Vitals.get(body, bandage) * share / (1 - r.done), 1);
                remove(body, r.what.region + ".tight");
            }
        }
    }

    private static void add(LivingEntity body, String key, float by, float most) {
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        float now = Math.min(most, state.getOrDefault(key, 0f) + by);
        if (now > 0.001f) state.put(key, now);
        else state.remove(key);
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
    }

    /** What takes things out: tweezers in whichever hand was used, else what the main hand holds. */
    private static ItemStack tool(ServerPlayer player, InteractionHand hand) {
        var used = player.getItemInHand(hand);
        return used.is(Things.TWEEZERS) ? used : player.getMainHandItem();
    }

    /** Fingers hold what still has a shaft or is a stinger, tongs anything, tweezers only the small: tips and stingers. */
    static boolean holds(ItemStack tool, Stuck one) {
        return tool.is(Things.TWEEZERS) ? one.sting() || !one.whole() : tool.is(Things.TONGS) || one.whole();
    }

    /** The one that comes out next: the newest that the tool can hold on to, or null. */
    static Stuck next(LivingEntity body, ItemStack tool) {
        for (var s : Stuck.of(body).reversed()) if (holds(tool, s)) return s;
        return null;
    }

    /** Takes an arrow out. The deeper it was, the more it tears and hurts; tweezers are the gentlest. */
    private static void draw(ServerPlayer player, LivingEntity body, ItemStack tool, float rough) {
        var one = next(body, tool);
        if (one != null) drawn(player, body, tool, one, rough);
    }

    /** Hauled out by someone's bare hands, a mob's too, or kicked loose. */
    static void drawn(LivingEntity player, LivingEntity body, Stuck one, float rough) {
        drawn(player, body, ItemStack.EMPTY, one, rough);
    }

    private static void drawn(LivingEntity player, LivingEntity body, ItemStack tool, Stuck one, float rough) {
        boolean fine = tool.is(Things.TWEEZERS), bare = !fine && !tool.is(Things.TONGS);
        List<Stuck> all = new ArrayList<>(Stuck.of(body));
        all.remove(all.lastIndexOf(one));
        Stuck.set(body, all);
        if (one.sting()) {
            Stings.pulled(body);
            return;
        }
        open(body, one.region(), rough * (bare ? 0.35f + one.depth() : fine ? 0.02f + 0.2f * one.depth() : 0.06f + 0.4f * one.depth()));
        float hurts = dulled(body, one.region(), rough * (fine ? 0.05f + 0.5f * one.depth() : (bare ? 0.3f : 0.15f) + one.depth()));
        add(body, "vital.pain", hurts, Math.max(0.7f, Vitals.get(body, "vital.pain")));
        if (one.weapon()) Wedged.give(player, one.item());
        else if (one.whole() && one.returns() && player instanceof ServerPlayer p) p.getInventory().placeItemBackInInventory(one.item().copy());
        sound(body, SoundEvents.SLIME_BLOCK_BREAK);
        if (body instanceof ServerPlayer other && other != player && hurts > 0 && Vitals.get(body, one.region() + ".numb") < 0.5f) {
            var anatomy = Anatomy.of(body);
            Vitals.react(other, "hit_" + anatomy.parts().get(anatomy.regions().indexOf(one.region())));
        }
    }

    /** The shaft comes off and the tip stays in. */
    private static void snap(LivingEntity body, float tear) {
        List<Stuck> all = new ArrayList<>(Stuck.of(body));
        for (int i = all.size() - 1; i >= 0; i--) {
            var s = all.get(i);
            if (!s.whole() || s.sting() || s.weapon()) continue;
            all.set(i, new Stuck(s.item(), s.region(), s.point(), s.way(), s.depth(), false, false));
            Stuck.set(body, all);
            open(body, s.region(), tear);
            sound(body, SoundEvents.BAMBOO_BREAK);
            return;
        }
    }

    private static void open(LivingEntity body, String region, float tear) {
        if (!(body.level() instanceof ServerLevel level) || tear <= 0) return;
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        state.merge(region + ".bleed", tear, (a, b) -> Math.min(1, a + b));
        state.merge(region + ".muscle", tear * 0.2f, (a, b) -> Math.min(1, a + b));
        body.setData(Injuries.STATE, state);
        Vec3 ahead = Vec3.directionFromRotation(0, body.yBodyRot);
        Splash.send(body, body.position().add(0, body.getBbHeight() * Bodies.height(region), 0).add(ahead.scale(body.getBbWidth() * 0.4)), ahead.scale(0.6), tear * 12, Splash.RED);
    }

    static void sound(LivingEntity body, SoundEvent sound) {
        body.level().playSound(null, body.blockPosition(), sound, SoundSource.PLAYERS, 0.8f, 1);
    }

    /** Right click on another body: true if there was something to do. */
    static boolean help(ServerPlayer player, LivingEntity other, InteractionHand hand) {
        if (player.getItemInHand(hand).getItem() instanceof Things.Treatment t) return start(player, other, t.kind, hand);
        if (player.getItemInHand(hand).is(Things.STETHOSCOPE)) return start(player, other, Kind.EXAMINE, hand);
        if (other instanceof ServerPlayer dead && !dead.isAlive() && player.getItemInHand(hand).is(Things.DEFIBRILLATOR)) return Ghost.shock(player, dead, hand);
        // What the dead one carried can be taken while they still float about it (2458).
        if (other instanceof ServerPlayer dead && !dead.isAlive() && !player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty() && hand == InteractionHand.MAIN_HAND && Ghost.loot(player, dead)) return true;
        if (other instanceof ServerPlayer dead && !dead.isAlive() && player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
            String why = Ghost.hopeless(dead);
            if (why == null) return start(player, dead, Kind.CPR, hand);
            player.displayClientMessage(Component.translatable("realhumancraft.hopeless." + why), true);
            return true;
        }
        boolean tool = player.getItemInHand(hand).is(Things.TONGS) || player.getItemInHand(hand).is(Things.TWEEZERS);
        if (!tool && !(player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty())) return false;
        var all = Stuck.of(other);
        if (all.isEmpty() || !tool && all.stream().noneMatch(Stuck::whole)) return false;
        return start(player, other, Kind.PULL, hand);
    }

    static void clear() {
        RUNNING.clear();
    }

    private Actions() {}
}
