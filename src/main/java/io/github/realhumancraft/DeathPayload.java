package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Someone dies, faints or is knocked over. The server says why and how; Rust works out the movement on every side.
 *
 * @param kind     what pushed: nothing, a blow along {@code direction} from {@code origin}, or a blast at {@code origin}
 * @param manner   what comes before the fall itself
 * @param act      what the muscles still try while the body falls
 * @param wound    the region that hurts, or ""
 * @param strength of the muscles, 0 to 1, and the seconds until they are gone
 */
record DeathPayload(int entity, Vec3 velocity, int kind, Vec3 origin, Vec3 direction, float damage, Manner manner, Orders.Act act, String wound, float strength, float seconds,
        boolean drowned) implements CustomPacketPayload {
    static final int NONE = 0, BLOW = 1, BLAST = 2;

    /** How someone goes down; the numbers follow native/motion/src/fall.rs. The ticks are those until the server lets the body fall. */
    enum Manner {
        /** At once, without any resistance. */
        LIMP(0),
        /** A start, then the knees give way. */
        SINK(16),
        /** Weaker and weaker, down on the knees, one hand on the floor, and over. */
        KNEEL(44),
        /** A few steps back with a hand on the chest. */
        STAGGER(26),
        /** The legs are gone first, the upper body still fights. */
        LEGS(6),
        /** Forward over one's own feet. */
        TRIP(0);

        final int ticks;

        Manner(int ticks) {
            this.ticks = ticks;
        }
    }

    static final Type<DeathPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RealHumanCraft.ID, "death"));
    private static final StreamCodec<ByteBuf, Vec3> VEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    static final StreamCodec<ByteBuf, DeathPayload> CODEC = Net.Traffic.DEATHS.counted(StreamCodec.of((buf, d) -> {
        ByteBufCodecs.VAR_INT.encode(buf, d.entity);
        VEC.encode(buf, d.velocity);
        buf.writeByte(d.kind);
        VEC.encode(buf, d.origin);
        VEC.encode(buf, d.direction);
        buf.writeFloat(d.damage);
        buf.writeByte(d.manner.ordinal());
        buf.writeByte(d.act.ordinal());
        ByteBufCodecs.STRING_UTF8.encode(buf, d.wound);
        buf.writeFloat(d.strength);
        buf.writeFloat(d.seconds);
        buf.writeBoolean(d.drowned);
    }, buf -> new DeathPayload(ByteBufCodecs.VAR_INT.decode(buf), VEC.decode(buf), buf.readByte(), VEC.decode(buf), VEC.decode(buf), buf.readFloat(), Manner.values()[buf.readByte()],
            Orders.Act.values()[buf.readByte()], ByteBufCodecs.STRING_UTF8.decode(buf), buf.readFloat(), buf.readFloat(), buf.readBoolean())));

    /** Nothing pushed, and nothing resists. */
    static DeathPayload quiet(LivingEntity victim, Manner manner) {
        // A server player moves by packet, so only its known movement is right.
        Vec3 velocity = victim instanceof ServerPlayer p ? p.getKnownMovement() : victim.getDeltaMovement();
        return new DeathPayload(victim.getId(), velocity, NONE, victim.position(), Vec3.ZERO, 0, manner, Orders.Act.NONE, "", 0, 0, false);
    }

    DeathPayload pushed(Vec3 velocity, int kind, Vec3 origin, Vec3 direction, float damage) {
        return new DeathPayload(entity, velocity, kind, origin, direction, damage, manner, act, wound, strength, seconds, drowned);
    }

    DeathPayload acting(Manner manner, Orders.Act act, String wound, float strength, float seconds) {
        return new DeathPayload(entity, velocity, kind, origin, direction, damage, manner, act, wound, strength, seconds, drowned);
    }

    @Override
    public Type<DeathPayload> type() {
        return TYPE;
    }
}
