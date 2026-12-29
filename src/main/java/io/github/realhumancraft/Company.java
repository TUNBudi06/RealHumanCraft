package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Kneeling by someone who is out or badly hurt and holding their hand. It heals nothing; while it lasts, dying is a little
 * slower (COMPANY_STEADIES in native/physiology).
 */
final class Company {
    /** Set on whoever holds the hand, so that everyone sees them kneel. */
    static final String KEEPING = "vital.keeping";
    private static final double NEAR = 2.5, MOVED = 0.3;

    private record Held(LivingEntity patient, Vec3 from) {}

    private static final Map<ServerPlayer, Held> ALL = new HashMap<>();

    record Keep(int target) implements CustomPacketPayload {
        static final Type<Keep> TYPE = new Type<>(Injuries.id("keep_company"));
        static final StreamCodec<ByteBuf, Keep> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Keep::target, Keep::new);

        @Override
        public Type<Keep> type() {
            return TYPE;
        }
    }

    /** Someone who breathes and is out or badly hurt; also asked on a client. */
    static boolean needs(LivingEntity body) {
        return (body instanceof Player || body instanceof Villager) && body.isAlive() && Vitals.get(body, "vital.oxygen") < 0.85f
                && (Vitals.out(body) || Vitals.get(body, "vital.pain") >= 0.5f || Vitals.get(body, "vital.blood") >= 0.2f || Vitals.get(body, "vital.oxygen") >= 0.4f);
    }

    /** True while someone holds this one's hand. */
    static boolean held(LivingEntity body) {
        return ALL.values().stream().anyMatch(h -> h.patient == body);
    }

    static boolean keep(ServerPlayer player, int id) {
        var patient = Actions.reached(player, id);
        if (patient == null || patient == player || !needs(patient) || !free(player)) return false;
        hold(player, patient);
        Fallen.mark(player, KEEPING, 1);
        player.displayClientMessage(Component.translatable("realhumancraft.company"), true);
        Journal.note(patient, "note.company", player.getDisplayName());
        return true;
    }

    static void hold(ServerPlayer player, LivingEntity patient) {
        ALL.put(player, new Held(patient, player.position()));
    }

    /** Both hands empty and nothing else to do with them. */
    private static boolean free(ServerPlayer player) {
        return player.isAlive() && !Vitals.down(player) && !Vitals.out(player) && !player.isPassenger() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()
                && !Actions.busy(player) && Carry.by(player) == null && Conveyance.of(player) == null;
    }

    static void tick() {
        for (var e : List.copyOf(ALL.entrySet())) {
            var player = e.getKey();
            var held = e.getValue();
            // Walking away, taking something up or a blow ends it.
            if (player.isRemoved() || !free(player) || player.hurtTime >= 9 || player.position().distanceTo(held.from) > MOVED
                    || held.patient.isRemoved() || !needs(held.patient) || held.patient.level() != player.level() || held.patient.distanceTo(player) > NEAR) stop(player);
        }
    }

    static void stop(ServerPlayer player) {
        ALL.remove(player);
        if (Vitals.get(player, KEEPING) > 0) Fallen.mark(player, KEEPING, 0);
    }

    static void clear() {
        ALL.clear();
    }

    private Company() {}
}
