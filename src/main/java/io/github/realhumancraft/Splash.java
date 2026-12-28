package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Blood that a blow throws out, for everyone who can see it.
 *
 * @param way    out of the body; its length is the speed in blocks per second
 * @param volume in millilitres
 */
record Splash(int entity, Vector3f at, Vector3f way, float volume, int color) implements CustomPacketPayload {
    static final int RED = 0x780606;
    /** Not blood: a blade or an arrow marked a block, and {@code way} points out of it. */
    static final int SCRATCH = -2;
    static final Type<Splash> TYPE = new Type<>(Injuries.id("splash"));
    static final StreamCodec<ByteBuf, Splash> CODEC = Net.Traffic.REACTIONS.counted(StreamCodec.composite(ByteBufCodecs.VAR_INT, Splash::entity, ByteBufCodecs.VECTOR3F, Splash::at,
            ByteBufCodecs.VECTOR3F, Splash::way, ByteBufCodecs.FLOAT, Splash::volume, ByteBufCodecs.INT, Splash::color, Splash::new));

    static void send(Entity body, Vec3 at, Vec3 way, float volume, int color) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(body, new Splash(body.getId(), at.toVector3f(), way.toVector3f(), volume, color));
    }

    @Override
    public Type<Splash> type() {
        return TYPE;
    }
}
