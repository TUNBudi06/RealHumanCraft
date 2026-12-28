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
        PULL(0, 60), BREAK(1, 50), PAINKILLER(2, 95), BOOSTER(2, 95), EPINEPHRINE(3, 65), SALINE(4, 190), BLOOD(4, 190), BANDAGE(5, 120), UNWRAP(6, 65), EXAMINE(7, 110),
        /** Done all at once at the end: broken off, nothing came of it. */
        TOURNIQUET(8, 40), UNTIE(6, 40), SPLINT(9, 110), ANTISEPTIC(10, 60), SUTURE(11, 150),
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
            return work > 1 && work < 6 || work >= 8;
        }

        boolean atEnd() {
            return compareTo(TOURNIQUET) >= 0 && compareTo(SUTURE) <= 0;
        }

        /** Something one can do to the dead. */
        boolean forDead() {
            return this == EXAMINE || this == CPR;
        }
    }

    /**
     * Tells everyone who can see it what a player starts to do, or that it is over when {@code ticks} is 0.
     *
     * @param left  the left hand holds the tool
     * @param depth of an arrow under the skin, in blocks
     */
    record Working(int entity, int target, Kind kind, String region, int ticks, boolean left, float depth) implements CustomPacketPayload {
        static final Type<Working> TYPE = new Type<>(Injuries.id("working"));
        static final StreamCodec<ByteBuf, Working> CODEC = Net.Traffic.REACTIONS.counted(StreamCodec.of((buf, w) -> {
            ByteBufCodecs.VAR_INT.encode(buf, w.entity);
            ByteBufCodecs.VAR_INT.encode(buf, w.target);
            ByteBufCodecs.VAR_INT.encode(buf, w.kind.ordinal());
            ByteBufCodecs.STRING_UTF8.encode(buf, w.region);
            ByteBufCodecs.VAR_INT.encode(buf, w.ticks);
            buf.writeBoolean(w.left);
            buf.writeFloat(w.depth);
        }, buf -> new Working(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), Kind.values()[ByteBufCodecs.VAR_INT.decode(buf)],
                ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readBoolean(), buf.readFloat())));

        @Override
        public Type<Working> type() {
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
     */
    record Ask(boolean offhand, int target, String region, int wound) implements CustomPacketPayload {
        static final Type<Ask> TYPE = new Type<>(Injuries.id("treat"));
        static final StreamCodec<ByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Ask::offhand, ByteBufCodecs.VAR_INT, Ask::target,
                ByteBufCodecs.stringUtf8(64), Ask::region, ByteBufCodecs.VAR_INT, Ask::wound, Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    private static final class Running {
        final LivingEntity target;
        final Working what;
        final int start, slot;
        final InteractionHand hand;
        final Vec3 place;
        /** Share of the time and of the treatment so far. */
        float time, done;
        boolean used;

        Running(ServerPlayer player, LivingEntity target, Working what, InteractionHand hand) {
            this.target = target;
            this.what = what;
            this.hand = hand;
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

    private static final Map<ServerPlayer, Running> RUNNING = new HashMap<>();

    static boolean busy(ServerPlayer player) {
        return RUNNING.containsKey(player);
    }

    private static boolean hasHand(ServerPlayer player) {
        return !Vitals.out(player) && !(Vitals.armLost(player, HumanoidArm.LEFT) && Vitals.armLost(player, HumanoidArm.RIGHT));
    }

    static void grab(ServerPlayer player, boolean snap) {
        var all = Stuck.of(player);
        if (all.isEmpty()) return;
        if (all.stream().noneMatch(Stuck::whole)) player.displayClientMessage(Component.translatable("realhumancraft.needsTool"), true);
        else start(player, player, snap ? Kind.SNAP : player.getRandom().nextFloat() < BREAKS ? Kind.BREAK : Kind.PULL, InteractionHand.MAIN_HAND);
    }

    /** For the key hints: true if there is something for this treatment to do, or a client can't tell. */
    static boolean treats(Kind kind, LivingEntity body) {
        return Anatomy.of(body) == null || place(kind, body, false) != null;
    }

    /** What the item would do; null for what has no body screen. */
    static Kind kindOf(ItemStack stack) {
        return stack.getItem() instanceof Things.Treatment t ? t.kind : stack.is(Things.TONGS) ? Kind.PULL : null;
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
            case TOURNIQUET, UNTIE -> !lost && limb;
            case SPLINT -> !lost && limb && Vitals.get(body, region + ".splint") == 0;
            case ANTISEPTIC, SUTURE -> need(kind, body, region) > 0;
            case PULL, BREAK, SNAP -> Stuck.of(body).stream().anyMatch(s -> s.region().equals(region));
            // A body without the usual place takes it anywhere.
            default -> !lost && (site(kind, region) || anatomy.regions().stream().noneMatch(r -> site(kind, r)));
        };
    }

    /** Where a needle goes. */
    private static boolean site(Kind kind, String region) {
        return switch (kind) {
            case PAINKILLER -> region.contains("upper_arm") || region.contains("thigh");
            case BOOSTER -> region.equals("belly");
            case EPINEPHRINE -> region.contains("thigh") || region.equals("belly");
            case SALINE, BLOOD -> region.contains("forearm") || region.contains("thigh");
            default -> true;
        };
    }

    /** How much a region calls for this item, to order the choices; 0 when nothing there asks for it. */
    static float urgency(Kind kind, LivingEntity body, String region) {
        if (kind.atEnd()) return need(kind, body, region);
        if (kind == Kind.BANDAGE && Vitals.get(body, region + ".bandage") > 0.6f) return 0;
        float open = 0;
        for (String wound : List.of(".cut", ".hole", ".burn", ".bite", ".infection")) open = Math.max(open, Vitals.get(body, region + wound));
        return 2 * Vitals.get(body, region + ".bleed") + open;
    }

    /** A wish from a client, or a tap. Everything in it is checked; a wrong one changes nothing. */
    static boolean ask(ServerPlayer player, Ask ask) {
        var hand = ask.offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var kind = kindOf(player.getItemInHand(hand));
        var target = ask.target == player.getId() ? player : player.level().getEntity(ask.target) instanceof LivingEntity l ? l : null;
        if (kind == null || target == null || !target.isAlive() || Vitals.useless(player, hand)) return false;
        if (target != player && (target.distanceTo(player) > 3.5 || !player.canInteractWithEntity(target, 1) || !player.hasLineOfSight(target))) return false;
        String region = ask.region.isEmpty() ? null : ask.region;
        if (region != null && !fits(kind, target, region)) return false;
        // Aiming counts only where there is something for the item to do, or a healthy part would swallow it.
        if (region == null && ask.wound < 0 && target != player && Hitboxes.aimed(target, player) instanceof String aimed && fits(kind, target, aimed)
                && (kind.work > 1 && kind.work < 5 || kind == Kind.PULL || urgency(kind, target, aimed) > 0)) region = aimed;
        if (kind == Kind.PULL) {
            var all = new ArrayList<>(Stuck.of(target));
            int at = ask.wound;
            if (at >= all.size() || at >= 0 && region != null && !all.get(at).region().equals(region)) return false;
            for (int i = all.size() - 1; at < 0 && region != null && i >= 0; i--) if (all.get(i).region().equals(region)) at = i;
            if (at >= 0 && at < all.size() - 1) {
                // Whoever pulls takes the newest one, so the chosen one becomes that.
                all.add(all.remove(at));
                Stuck.set(target, all);
            }
            region = null;
        }
        return start(player, target, kind, hand, region);
    }

    /** Returns false if it can't start now. */
    static boolean start(ServerPlayer player, LivingEntity target, Kind kind, InteractionHand hand) {
        return start(player, target, kind, hand, null);
    }

    /** @param chosen the region, or null for the one that needs it most */
    private static boolean start(ServerPlayer player, LivingEntity target, Kind kind, InteractionHand hand, String chosen) {
        if (busy(player) || Dressing.busy(player) || !hasHand(player)) return false;
        boolean left = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.LEFT);
        // A hand that is gone leaves the work to the other one.
        if (Vitals.armLost(player, left ? HumanoidArm.LEFT : HumanoidArm.RIGHT)) left = !left;
        var arrow = kind.work >= 0 && kind.work <= 1 ? next(target, bare(player)) : null;
        if (kind.work >= 0 && kind.work <= 1 && arrow == null) return false;
        String region = arrow != null ? arrow.region() : chosen != null ? chosen : place(kind, target, left);
        if (region == null) {
            player.displayClientMessage(Component.translatable(kind.atEnd() ? "realhumancraft.nothingToDo" : "realhumancraft.noWound"), true);
            return false;
        }
        boolean own = target == player && region.contains("arm");
        if (own && region.startsWith(left ? "left_" : "right_")) {
            // No hand reaches its own arm.
            left = !left;
            if (Vitals.armLost(player, left ? HumanoidArm.LEFT : HumanoidArm.RIGHT)) return false;
        }
        if (kind == Kind.BANDAGE && Vitals.get(target, region + ".bandage") > 0.02f) kind = Kind.UNWRAP;
        if (kind == Kind.TOURNIQUET && Vitals.get(target, region + ".tourniquet") > 0) kind = Kind.UNTIE;
        float ticks = arrow == null ? kind.ticks : SHALLOW + DEEPER * Math.max(0, arrow.depth() - 0.08f), pace = Vitals.pace(player) * Gait.pace(player);
        var what = new Working(player.getId(), target.getId(), kind, region, Math.round(ticks / pace), left, arrow == null ? 0 : arrow.depth());
        RUNNING.put(player, new Running(player, target, what, hand));
        if (kind == Kind.SNAP) Vitals.react(player, "snap", pace);
        else PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, what);
        return true;
    }

    /** Where a treatment goes, or null when there is nothing to treat. */
    private static String place(Kind kind, LivingEntity body, boolean left) {
        var anatomy = Anatomy.of(body);
        if (anatomy == null) return null;
        if (kind.atEnd()) return needs(kind, body, anatomy);
        String own = left ? "left_" : "right_", other = left ? "right_" : "left_";
        List<String> wished = switch (kind) {
            case PAINKILLER -> List.of(other + "upper_arm", own + "thigh", other + "thigh");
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
            if (kind == Kind.TOURNIQUET && Vitals.get(body, region + ".tourniquet") > 0) tied = region;
            boolean lost = Vitals.get(body, region + ".lost") > 0;
            float need = need(kind, body, region);
            if (need <= most) continue;
            most = need;
            // What is gone cannot be tied; the next one towards the torso can.
            int inner = (int) anatomy.inner()[i];
            worst = lost && inner >= 0 ? anatomy.regions().get(inner) : region;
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
            case SPLINT -> limb && !lost && Vitals.get(body, region + ".splint") == 0 && Vitals.get(body, region + ".bone") >= 0.5f ? Vitals.get(body, region + ".bone") : 0;
            case ANTISEPTIC -> {
                float open = 0;
                for (String wound : List.of(".cut", ".hole", ".burn", ".bite")) open = Math.max(open, Vitals.get(body, region + wound));
                float germs = Vitals.get(body, region + ".infection");
                yield lost ? 0 : germs > 0 ? 1 + germs : open > 0.1f ? open : 0;
            }
            case SUTURE -> !lost && Vitals.get(body, region + ".stuck") == 0 && Vitals.get(body, region + ".cut") >= 0.2f ? Vitals.get(body, region + ".cut") : 0;
            default -> 0;
        };
    }

    /** What the whole treatment does, all at once. */
    private static void finish(ServerPlayer player, Running r) {
        var body = r.target;
        String region = r.what.region;
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        switch (r.what.kind) {
            case TOURNIQUET -> state.put(region + ".tourniquet", 0.01f);
            case UNTIE -> {
                state.remove(region + ".tourniquet");
                if (!player.getAbilities().instabuild) player.getInventory().placeItemBackInInventory(new ItemStack(Things.TOURNIQUET));
            }
            case SPLINT -> {
                state.put(region + ".splint", 1f);
                state.remove(region + ".crooked");
            }
            case ANTISEPTIC -> {
                float germs = state.getOrDefault(region + ".infection", 0f);
                if (germs < 0.3f) state.remove(region + ".infection");
                else state.put(region + ".infection", germs - 0.2f);
                // A brown stain that wears off.
                state.put(region + ".iodine", 1f);
            }
            case SUTURE -> {
                Marks.stitch(body, region, state);
                state.computeIfPresent(region + ".cut", (k, v) -> Math.min(v, 0.1f));
                state.remove(region + ".bleed");
            }
            default -> {}
        }
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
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
            float before = r.time;
            r.time = Math.min(1, (now - r.start) / (float) r.what.ticks);
            hear(player, r.what.kind, before, r.time);
            float done = r.what.kind.work < 0 ? (float) Math.floor(r.time) : Engine.workDone(r.what.kind.work, r.time);
            if (done > r.done && !r.what.kind.atEnd()) {
                if (!r.used) use(player, r);
                r.used = true;
                treat(player, r, done - r.done);
                r.done = done;
            }
            if (r.time < 1) continue;
            RUNNING.remove(player);
            if (r.what.kind.atEnd()) {
                if (r.what.kind.isItem()) use(player, r);
                finish(player, r);
            }
            // The old one is off, now the new one.
            if (r.what.kind == Kind.EXAMINE) Journal.examine(player, r.target);
            if (r.what.kind == Kind.UNWRAP) start(player, r.target, Kind.BANDAGE, r.hand, r.what.region);
        }
    }

    private static boolean stops(ServerPlayer player, Running r) {
        if (player.isRemoved() || !player.isAlive() || !hasHand(player) || r.target.isRemoved() || !r.target.isAlive() && !r.what.kind.forDead() || r.target.distanceTo(player) > 3.5) return true;
        if (r.what.kind == Kind.SNAP) return false;
        // Just hit, and not before it began: Minecraft counts down from ten.
        return player.hurtTime >= 9 && player.server.getTickCount() > r.start + 2 || player.position().distanceTo(r.place) > 0.6 || player.getInventory().selected != r.slot
                || !r.used && r.what.kind.isItem() && !(player.getItemInHand(r.hand).getItem() instanceof Things.Treatment);
    }

    private static void stop(ServerPlayer player, Running r) {
        RUNNING.remove(player);
        // Half a pull still tears.
        if (r.what.kind.work == 0 && r.done == 0 && r.time > 0.2f) open(r.target, r.what.region, r.time * 0.25f);
        if (player.isRemoved()) return;
        var w = r.what;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Working(w.entity, w.target, w.kind, w.region, 0, w.left, 0));
        player.displayClientMessage(Component.translatable(r.done > 0 && w.kind.isItem() ? "realhumancraft.partly" : "realhumancraft.stopped"), true);
    }

    private static void use(ServerPlayer player, Running r) {
        if (r.what.kind.isItem()) {
            Journal.note(r.target, r.target == player ? "note.used" : "note.given", player.getItemInHand(r.hand).getHoverName(), player.getDisplayName());
            player.getItemInHand(r.hand).consume(1, player);
        }
        else if (r.what.kind.work == 0 && !bare(player)) player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }

    private static void hear(ServerPlayer player, Kind kind, float before, float now) {
        if (kind == Kind.WASH) {
            if ((int) (before * 6) < (int) (now * 6)) sound(player, SoundEvents.PLAYER_SWIM);
        } else if (kind == Kind.ANTISEPTIC) {
            if (before < 0.3f && now >= 0.3f) sound(player, SoundEvents.BOTTLE_EMPTY);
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
                if (body instanceof ServerPlayer p && Ghost.revive(p)) player.displayClientMessage(Component.translatable("realhumancraft.revived", p.getDisplayName()), true);
            }
            case PULL -> draw(player, body, bare(player));
            case BREAK, SNAP -> snap(body, r.what.kind == Kind.BREAK ? 0.4f : 0.08f);
            case PAINKILLER -> add(body, "vital.numb", NUMBS * share, 2);
            case EPINEPHRINE -> add(body, "vital.adrenaline", share, 1);
            case BOOSTER -> add(body, "vital.boost", share, 1);
            case SALINE -> add(body, "vital.saline", SALINE * share, 0.5f);
            case BLOOD -> add(body, "vital.transfused", BLOOD_BAG * share, 0.6f);
            case BANDAGE -> add(body, bandage, share, 1);
            case UNWRAP -> add(body, bandage, -Vitals.get(body, bandage) * share / (1 - r.done), 1);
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

    private static boolean bare(ServerPlayer player) {
        return !player.getMainHandItem().is(Things.TONGS);
    }

    /** The one that comes out next: the newest that fingers or tongs can hold on to, or null. */
    static Stuck next(LivingEntity body, boolean bare) {
        for (var s : Stuck.of(body).reversed()) if (!bare || s.whole()) return s;
        return null;
    }

    /** Takes an arrow out. The deeper it was, the more it tears and hurts. */
    private static void draw(ServerPlayer player, LivingEntity body, boolean bare) {
        var one = next(body, bare);
        if (one == null) return;
        List<Stuck> all = new ArrayList<>(Stuck.of(body));
        all.remove(all.lastIndexOf(one));
        Stuck.set(body, all);
        open(body, one.region(), bare ? 0.35f + one.depth() : 0.06f + 0.4f * one.depth());
        add(body, "vital.pain", (bare ? 0.3f : 0.15f) + one.depth(), Math.max(0.7f, Vitals.get(body, "vital.pain")));
        if (one.whole() && one.returns()) player.getInventory().placeItemBackInInventory(one.item().copy());
        sound(body, SoundEvents.SLIME_BLOCK_BREAK);
        if (body instanceof ServerPlayer other && other != player) {
            var anatomy = Anatomy.of(body);
            Vitals.react(other, "hit_" + anatomy.parts().get(anatomy.regions().indexOf(one.region())));
        }
    }

    /** The shaft comes off and the tip stays in. */
    private static void snap(LivingEntity body, float tear) {
        List<Stuck> all = new ArrayList<>(Stuck.of(body));
        for (int i = all.size() - 1; i >= 0; i--) {
            var s = all.get(i);
            if (!s.whole()) continue;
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
        if (other instanceof ServerPlayer dead && !dead.isAlive() && player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
            String why = Ghost.hopeless(dead);
            if (why == null) return start(player, dead, Kind.CPR, hand);
            player.displayClientMessage(Component.translatable("realhumancraft.hopeless." + why), true);
            return true;
        }
        boolean tool = player.getItemInHand(hand).is(Things.TONGS);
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
