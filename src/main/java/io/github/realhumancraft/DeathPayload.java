package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** What killed a creature. The server sends only the facts; each client's Rust works out the push. */
record DeathPayload(int entity, Vec3 velocity, int kind, Vec3 origin, Vec3 direction, float damage) implements CustomPacketPayload {
    static final int NONE = 0, BLOW = 1, BLAST = 2;

    static final Type<DeathPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RealHumanCraft.ID, "death"));
    private static final StreamCodec<ByteBuf, Vec3> VEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    static final StreamCodec<ByteBuf, DeathPayload> CODEC = Net.Traffic.DEATHS.counted(StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DeathPayload::entity, VEC, DeathPayload::velocity, ByteBufCodecs.VAR_INT, DeathPayload::kind,
            VEC, DeathPayload::origin, VEC, DeathPayload::direction, ByteBufCodecs.FLOAT, DeathPayload::damage, DeathPayload::new));

    /** A death without a blow, such as drowning or falling. */
    static DeathPayload quiet(LivingEntity victim) {
        // A server player moves by packet, so only its known movement is right.
        Vec3 velocity = victim instanceof ServerPlayer p ? p.getKnownMovement() : victim.getDeltaMovement();
        return new DeathPayload(victim.getId(), velocity, NONE, victim.position(), Vec3.ZERO, 0);
    }

    static DeathPayload of(LivingEntity victim, DamageSource source) {
        var quiet = quiet(victim);
        var direct = source.getDirectEntity();
        if (source.is(DamageTypeTags.IS_EXPLOSION) && source.getSourcePosition() != null) {
            return new DeathPayload(quiet.entity, quiet.velocity, BLAST, source.getSourcePosition(), Vec3.ZERO, victim.lastHurt);
        }
        if (direct instanceof Projectile) {
            return new DeathPayload(quiet.entity, quiet.velocity, BLOW, direct.position(), direct.getDeltaMovement(), victim.lastHurt);
        }
        if (direct instanceof LivingEntity attacker) {
            Vec3 eye = attacker.getEyePosition();
            // Mobs often look past what they bite.
            Vec3 aim = attacker instanceof Player ? attacker.getLookAngle() : victim.getBoundingBox().getCenter().subtract(eye);
            return new DeathPayload(quiet.entity, quiet.velocity, BLOW, eye, aim, victim.lastHurt);
        }
        return quiet;
    }

    @Override
    public Type<DeathPayload> type() {
        return TYPE;
    }
}
