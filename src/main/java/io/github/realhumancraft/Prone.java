package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Flat on the belly by choice: as low as a swimmer, very slow, and hard to see. Only that someone is down is saved; the
 * server decides it, and everyone draws the way down, the crawl (native/motion/src/hobble.rs) and the roll from it.
 *
 * @param since  when it changed, for the kneel on the way down or up
 * @param rolled when the last roll to the side began, and {@code side} which way
 */
record Prone(boolean down, long since, long rolled, int side) {
    /** Ticks on the knees between standing and lying, and ticks a roll takes. */
    static final int KNEELS = 8, ROLLS = 14;
    /** Share of the crawl that is left, how much of it wounds take, and how far a shot is pulled to where one looks. */
    private static final float SLOW = 0.5f, SORE = 0.3f, STEADY = 0.6f;
    private static final String[] RUBBED = {"right_forearm", "left_forearm", "right_shin", "left_shin", "chest", "belly", "body"};
    private static final Map<Player, Vec3> LAST = new WeakHashMap<>();

    static final AttachmentType<Prone> TYPE = AttachmentType.builder(() -> new Prone(false, 0, 0, 0))
            .serialize(Codec.BOOL.xmap(b -> new Prone(b, 0, 0, 0), Prone::down), Prone::down)
            .sync(StreamCodec.<ByteBuf, Prone>of((buf, p) -> {
                buf.writeBoolean(p.down);
                buf.writeLong(p.since);
                buf.writeLong(p.rolled);
                buf.writeByte(p.side);
            }, buf -> new Prone(buf.readBoolean(), buf.readLong(), buf.readLong(), buf.readByte()))).build();

    /** 0 to get down or up, -1 or 1 to roll. */
    record Ask(int side) implements CustomPacketPayload {
        static final Type<Ask> TYPE = new Type<>(Injuries.id("prone"));
        static final StreamCodec<ByteBuf, Ask> CODEC = ByteBufCodecs.VAR_INT.map(Ask::new, Ask::side);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    static boolean down(Entity body) {
        var p = body.getExistingData(TYPE).orElse(null);
        return p != null && p.down;
    }

    /** Down, and past the knees. */
    static boolean flat(Entity body) {
        var p = body.getExistingData(TYPE).orElse(null);
        return p != null && p.down && body.level().getGameTime() - p.since >= KNEELS;
    }

    /** On the knees, on the way down or up. */
    static boolean kneeling(Entity body) {
        var p = body.getExistingData(TYPE).orElse(null);
        // The pose follows the server's word a few ticks late; the knees wait for it.
        return p != null && p.since > 0 && body.level().getGameTime() - p.since < (p.down ? KNEELS + 4 : KNEELS);
    }

    private static boolean can(Player p) {
        return p.isAlive() && !Vitals.down(p) && !Vitals.out(p) && !p.isPassenger() && !p.isSleeping() && !p.isInWater() && !p.isFallFlying()
                && !p.isSpectator() && !p.getAbilities().flying && Perch.of(p) == null && Posture.move(p) < Posture.CLINCH && Carry.by(p) == null && Carry.of(p) == null;
    }

    private static boolean fits(Player p, Pose pose) {
        return p.level().noCollision(p, p.getDimensions(pose).makeBoundingBox(p.position()).deflate(1e-7));
    }

    static void ask(ServerPlayer player, int side) {
        long now = player.level().getGameTime();
        var p = player.getData(TYPE);
        if (side != 0) {
            if (flat(player) && now - p.rolled >= ROLLS) player.setData(TYPE, new Prone(true, p.since, now, Integer.signum(side)));
        } else if (p.down) {
            if (fits(player, Pose.CROUCHING)) player.setData(TYPE, new Prone(false, now, 0, 0));
            else player.displayClientMessage(Component.translatable("realhumancraft.prone.no_room"), true);
        } else if (player.onGround() && can(player)) {
            player.setData(TYPE, new Prone(true, now, 0, 0));
        }
    }

    /** Server side, every tick. */
    static void tick(ServerPlayer player) {
        boolean down = down(player);
        if (down && !can(player)) {
            player.setData(TYPE, new Prone(false, 0, 0, 0));
            down = false;
        }
        // Left in a gap by whatever ended it: nobody gets up into a ceiling.
        if (!down && player.getPose() == Pose.SWIMMING && player.getForcedPose() == null && player.onGround() && can(player) && !fits(player, Pose.CROUCHING)) {
            player.setData(TYPE, new Prone(true, 0, 0, 0));
            down = true;
        }
        float worst = down ? sore(player) : 0;
        change(player, Attributes.MOVEMENT_SPEED, down, -SLOW - SORE * worst);
        change(player, Attributes.JUMP_STRENGTH, down, -1);
        if (down && player.tickCount % 20 == 0) {
            var last = LAST.put(player, player.position());
            if (worst > 0 && last != null && last.distanceToSqr(player.position()) > 0.04) rub(player);
        }
    }

    private static void change(Player player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, boolean on, float by) {
        var attribute = player.getAttribute(what);
        if (attribute == null) return;
        if (on) attribute.addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("prone"), by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else attribute.removeModifier(Injuries.id("prone"));
    }

    private static float wound(Player player, String region) {
        float open = 0;
        for (String kind : new String[] {".cut", ".hole", ".burn", ".bite"}) open = Math.max(open, Vitals.get(player, region + kind));
        return open;
    }

    /** How bad the worst wound is on what one crawls with. */
    private static float sore(Player player) {
        float worst = 0;
        for (String region : RUBBED) worst = Math.max(worst, Math.max(wound(player, region), Vitals.get(player, region + ".bruise") * 0.5f));
        return Math.min(1, worst);
    }

    /** Crawling on a wound hurts, opens it again, and on loose dirt gets dirt into it. */
    static void rub(ServerPlayer player) {
        var state = Injuries.copy(Injuries.of(player));
        var under = player.level().getBlockState(player.getOnPos());
        boolean dirty = under.is(BlockTags.DIRT) || under.is(Blocks.GRAVEL);
        for (String region : RUBBED) {
            float open = wound(player, region);
            if (open < 0.05f) continue;
            state.merge("vital.pain", 0.02f * open, (a, b) -> Math.min(1, a + b));
            // A dressing keeps the wound shut and clean for the most part.
            if (Vitals.get(player, region + ".bandage") > 0.3f) continue;
            state.merge(region + ".bleed", 0.02f * open, (a, b) -> Math.min(1, a + b));
            if (dirty) state.merge(region + ".infection", 0.01f, (a, b) -> Math.min(0.9f, a + b));
        }
        player.setData(Injuries.STATE, state);
        Vitals.watch(player);
    }

    /** Elbows on the ground hold a bow still. */
    static void shot(Entity entity) {
        if (!(entity instanceof AbstractArrow arrow) || !(arrow.getOwner() instanceof Player p) || !flat(p) || arrow.tickCount > 0) return;
        var v = arrow.getDeltaMovement();
        arrow.setDeltaMovement(v.lerp(p.getLookAngle().scale(v.length()), STEADY));
    }
}
