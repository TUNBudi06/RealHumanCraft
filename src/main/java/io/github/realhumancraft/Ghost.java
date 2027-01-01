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
import net.minecraft.server.level.ServerPlayer;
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
        Drift ghost;

        Wait(int since) {
            this.since = since;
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

    private static final Map<ServerPlayer, Wait> WAITING = new HashMap<>();

    static void onDeath(ServerPlayer p) {
        if (ServerConfig.GHOST_MINUTES.get() > 0 && Fallen.keeps(p) && p.getY() > p.level().getMinBuildHeight() && ruined(p) == null) WAITING.put(p, new Wait(p.server.getTickCount()));
    }

    /** Minutes this player may wait, or 0. */
    static int minutes(ServerPlayer p) {
        return WAITING.containsKey(p) ? ServerConfig.GHOST_MINUTES.get() : 0;
    }

    static int secondsLeft(ServerPlayer p) {
        var wait = WAITING.get(p);
        return wait == null ? 0 : ServerConfig.GHOST_MINUTES.get() * 60 - (p.server.getTickCount() - wait.since) / 20;
    }

    /** Asked by Minecraft when it is about to scatter what a dead one carried: true keeps it on the corpse for now. */
    public static boolean keepsThings(LivingEntity body) {
        if (!(body instanceof ServerPlayer p) || !WAITING.containsKey(p)) return false;
        p.setData(LADEN, true);
        return true;
    }

    /** They get a new body, so the old one lets go of everything where it lies. */
    static void onRespawn(Player from) {
        if (!(from instanceof ServerPlayer p)) return;
        boolean shown = WAITING.remove(p) instanceof Wait w && w.ghost != null;
        if (shown) Net.tell(p, new Seen(p.getId(), new Drift(p.position(), 0, 0), true));
        Journal.forget(p);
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

    static void tick() {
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
        p.setData(Injuries.STATE, state);
        Net.now(p);
        if (wait.ghost != null) Net.tell(p, new Seen(p.getId(), wait.ghost, true));
        Journal.note(p, "note.revived");
        return true;
    }

    /** Another round has passed for them. */
    static void live(ServerPlayer p, Map<String, Float> after) {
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
