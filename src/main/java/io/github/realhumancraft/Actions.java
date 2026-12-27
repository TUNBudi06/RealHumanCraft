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
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Things a player does to a body that take a while: pulling out arrows and the like. Runs on the server. */
final class Actions {
    /** @param ticks until the arrow gives way; the movement goes on a little after that
     *  @param stops walking or being hit breaks it off */
    enum Kind {
        PULL("pull", 12, false), BREAK("pull_broken", 10, false), SNAP("snap", 15, false), TOOL("pull_tool", 68, true), OTHER("pull_other", 67, true);

        final String animation;
        final int ticks;
        final boolean stops;

        Kind(String animation, int ticks, boolean stops) {
            this.animation = animation;
            this.ticks = ticks;
            this.stops = stops;
        }
    }

    private record Running(Kind kind, LivingEntity target, int end, Vec3 place) {}

    /** What the key for arrows asks for: pull one out, or only snap off its shaft. */
    record Grab(boolean snap) implements CustomPacketPayload {
        static final Type<Grab> TYPE = new Type<>(Injuries.id("grab"));
        static final StreamCodec<ByteBuf, Grab> CODEC = ByteBufCodecs.BOOL.map(Grab::new, Grab::snap);

        @Override
        public Type<Grab> type() {
            return TYPE;
        }
    }

    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.45f, 0, 0), 1);
    /** How often a shaft breaks when it is pulled by hand. */
    private static final float BREAKS = 0.3f;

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
        else start(player, player, snap ? Kind.SNAP : player.getRandom().nextFloat() < BREAKS ? Kind.BREAK : Kind.PULL);
    }

    /** Returns false if it can't start now. */
    static boolean start(ServerPlayer player, LivingEntity target, Kind kind) {
        if (busy(player) || !hasHand(player)) return false;
        float pace = Vitals.pace(player);
        RUNNING.put(player, new Running(kind, target, player.server.getTickCount() + Math.round(kind.ticks / pace), player.position()));
        Vitals.react(player, kind.animation, pace);
        return true;
    }

    static void tick(int now) {
        if (RUNNING.isEmpty()) return;
        for (var player : List.copyOf(RUNNING.keySet())) {
            var r = RUNNING.get(player);
            boolean gone = player.isRemoved() || !player.isAlive() || !hasHand(player) || r.target.isRemoved() || r.target.distanceTo(player) > 4;
            // Just hit: Minecraft counts down from ten.
            if (gone || r.kind.stops && (player.hurtTime >= 9 || player.position().distanceTo(r.place) > 0.6)) {
                RUNNING.remove(player);
                if (!player.isRemoved()) Vitals.react(player, "");
            } else if (now >= r.end) {
                RUNNING.remove(player);
                finish(player, r);
            }
        }
    }

    private static void finish(ServerPlayer player, Running r) {
        switch (r.kind) {
            case PULL -> draw(player, r.target, true, 0.5f);
            case BREAK, SNAP -> snap(r.target, r.kind == Kind.BREAK ? 0.4f : 0.08f);
            case TOOL -> draw(player, r.target, false, 0.08f);
            case OTHER -> draw(player, r.target, !player.getMainHandItem().is(Things.TONGS), player.getMainHandItem().is(Things.TONGS) ? 0.08f : 0.3f);
        }
    }

    /** Takes the newest arrow out; bare hands get no hold on a tip. */
    private static void draw(ServerPlayer player, LivingEntity body, boolean bare, float tear) {
        List<Stuck> all = new ArrayList<>(Stuck.of(body));
        for (int i = all.size() - 1; i >= 0; i--) {
            var one = all.get(i);
            if (bare && !one.whole()) continue;
            all.remove(i);
            Stuck.set(body, all);
            open(body, one.region(), tear);
            if (one.whole() && one.returns()) player.getInventory().placeItemBackInInventory(one.item().copy());
            sound(body, SoundEvents.SLIME_BLOCK_BREAK);
            return;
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
        level.sendParticles(BLOOD, body.getX(), body.getY(0.6), body.getZ(), (int) (tear * 40), 0.15, 0.2, 0.15, 0);
    }

    static void sound(LivingEntity body, SoundEvent sound) {
        body.level().playSound(null, body.blockPosition(), sound, SoundSource.PLAYERS, 0.8f, 1);
    }

    /** Right click on another body: true if there was something to do. */
    static boolean help(ServerPlayer player, LivingEntity other, InteractionHand hand) {
        boolean tool = player.getItemInHand(hand).is(Things.TONGS);
        if (!tool && !(player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty())) return false;
        var all = Stuck.of(other);
        if (all.isEmpty() || !tool && all.stream().noneMatch(Stuck::whole)) return false;
        return start(player, other, Kind.OTHER);
    }

    static void clear() {
        RUNNING.clear();
    }

    private Actions() {}
}
