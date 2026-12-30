package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * How someone holds their body for as long as something goes on: everyone who sees them is told, and each draws it
 * from the same numbers (native/motion/src/hold.rs). Not saved; whatever lasts puts it back.
 *
 * @param partner the other one's entity id, or -1
 * @param act     what is done inside a hold right now, and {@code acts} counts them so that the same one plays again
 * @param charge  how hard: a squeeze, a wound-up arm, or 1 for hands tied while kneeling
 * @param dist    pixels ahead of the mark of a finisher or of the wrists being tied, {@code height} above the feet;
 *                in a hold {@code height} is how far gone the one in it is; wrestling, {@code dist} is which way the body is turned
 */
record Posture(int move, int partner, long since, int act, int acts, float charge, float dist, float height) {
    /** As strike.rs and hold.rs number them. */
    static final int AIM = 17, HURL = 18, CLINCH = 19, CLINCHED = 20, LOCK = 21, LOCKED = 22, KNEEL = 23, TIED = 24, TYING = 25,
            FINISH_DOWN = 26, FINISH_SLASH = 27, FINISH_SMASH = 28, ASTRIDE = 29, PINNED = 30;
    static final int KNEED = 1, BUTTED = 2, ELBOWED = 3, STAMPED = 4, BUTTED_BACK = 5, PUNCHED = 6, BUCKED = 7, STRUCK = 8;

    Posture(int move, int partner, long since, int act, float charge, float dist, float height) {
        this(move, partner, since, act, 0, charge, dist, height);
    }

    private static final StreamCodec<ByteBuf, Posture> CODEC = StreamCodec.of((buf, p) -> {
        ByteBufCodecs.VAR_INT.encode(buf, p.move);
        ByteBufCodecs.VAR_INT.encode(buf, p.partner);
        buf.writeLong(p.since);
        buf.writeByte(p.act);
        ByteBufCodecs.VAR_INT.encode(buf, p.acts);
        buf.writeFloat(p.charge);
        buf.writeFloat(p.dist);
        buf.writeFloat(p.height);
    }, buf -> new Posture(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readLong(), buf.readByte(), ByteBufCodecs.VAR_INT.decode(buf),
            buf.readFloat(), buf.readFloat(), buf.readFloat()));

    static final AttachmentType<Posture> TYPE = AttachmentType.builder(() -> new Posture(0, -1, 0, 0, 0, 0, 0)).sync(CODEC).build();

    static Posture of(LivingEntity body) {
        return body.getExistingData(TYPE).orElse(null);
    }

    /** The move someone is in, or 0. */
    static int move(LivingEntity body) {
        var p = of(body);
        return p == null ? 0 : p.move;
    }

    static void set(LivingEntity body, Posture posture) {
        body.setData(TYPE, posture);
    }

    /** Only if it is still one of these, so that nobody takes off what someone else put on. */
    static void clear(LivingEntity body, int... moves) {
        int now = move(body);
        for (int m : moves) if (m == now && now != 0) body.removeData(TYPE);
    }

    Posture acting(int what) {
        return new Posture(move, partner, since, what, acts + 1, charge, dist, height);
    }

    Posture with(float charge, float height) {
        return new Posture(move, partner, since, act, acts, charge, dist, height);
    }
}
