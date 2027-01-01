package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/**
 * Things on the ground are not taken by walking over them, as in shooters where you loot: a key takes the one you
 * look at, with the whole body bending down for it, and the list beside the inventory takes any that lie close, into
 * the slot you drag it to. Who wants the old way back turns it on for themselves.
 */
final class Pickup {
    /** Whether this player takes what they walk over; unset, the server's choice holds. */
    static final AttachmentType<Boolean> AUTO = AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build();
    /** Blocks from the feet to a thing that can still be taken. */
    static final double REACH = 3;
    /** Ticks of the whole bend, and from its start until the hand is at the thing. */
    static final int TAKES = 14, AT_IT = 6;
    /** Taken from the list beside the inventory: there and then, into any slot. */
    static final int ANY = -1;

    /** Take a thing off the ground: by the key (with the bend first), or from the list into a slot of the inventory. */
    record Take(int item, int slot, boolean bend) implements CustomPacketPayload {
        static final Type<Take> TYPE = new Type<>(Injuries.id("take_item"));
        static final StreamCodec<ByteBuf, Take> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Take::item, ByteBufCodecs.INT, Take::slot, ByteBufCodecs.BOOL, Take::bend, Take::new);

        @Override
        public Type<Take> type() {
            return TYPE;
        }
    }

    /** Turn taking what one walks over round: on if it was off, off if it was on. */
    record Auto(boolean on) implements CustomPacketPayload {
        static final Type<Auto> TYPE = new Type<>(Injuries.id("auto_pickup"));
        static final StreamCodec<ByteBuf, Auto> CODEC = ByteBufCodecs.BOOL.map(Auto::new, Auto::on);

        @Override
        public Type<Auto> type() {
            return TYPE;
        }
    }

    /** Someone bends down for a thing there, with the right hand or the left. */
    record Seen(int body, float x, float y, float z, boolean right) implements CustomPacketPayload {
        static final Type<Seen> TYPE = new Type<>(Injuries.id("picks_up"));
        static final StreamCodec<ByteBuf, Seen> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Seen::body, ByteBufCodecs.FLOAT, Seen::x, ByteBufCodecs.FLOAT, Seen::y,
                ByteBufCodecs.FLOAT, Seen::z, ByteBufCodecs.BOOL, Seen::right, Seen::new);

        @Override
        public Type<Seen> type() {
            return TYPE;
        }
    }

    private record Bend(int item, int slot, int since) {}

    private static final Map<ServerPlayer, Bend> BENDS = new HashMap<>();

    static boolean auto(net.minecraft.world.entity.player.Player player) {
        return player.getExistingData(AUTO).orElseGet(ServerConfig.AUTO_PICKUP::get);
    }

    /** Walking over a thing takes it only for whoever wants that. */
    static void walkedOver(ItemEntityPickupEvent.Pre e) {
        if (e.getPlayer() instanceof ServerPlayer p && !(p instanceof FakePlayer) && !auto(p)) e.setCanPickup(TriState.FALSE);
    }

    static void auto(ServerPlayer player, boolean on) {
        player.setData(AUTO, on);
        player.displayClientMessage(Component.translatable(on ? "realhumancraft.pickup.auto_on" : "realhumancraft.pickup.auto_off"), true);
    }

    static void take(ServerPlayer player, Take ask) {
        if (!able(player) || BENDS.containsKey(player)) return;
        if (!(player.serverLevel().getEntity(ask.item) instanceof ItemEntity item) || !near(player, item)) return;
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        Net.tell(player, new Seen(player.getId(), (float) item.getX(), (float) item.getY(), (float) item.getZ(), right));
        if (ask.bend) BENDS.put(player, new Bend(ask.item, ask.slot, player.server.getTickCount()));
        else into(player, item, ask.slot);
    }

    /** The hand gets to the thing on the way down. */
    static void tick(net.minecraft.server.MinecraftServer server) {
        if (BENDS.isEmpty()) return;
        for (var e : List.copyOf(BENDS.entrySet())) {
            var player = e.getKey();
            var bend = e.getValue();
            int t = server.getTickCount() - bend.since;
            if (t == AT_IT && able(player) && player.serverLevel().getEntity(bend.item) instanceof ItemEntity item && near(player, item)) into(player, item, bend.slot);
            if (t >= TAKES || player.isRemoved()) BENDS.remove(player);
        }
    }

    static void clear() {
        BENDS.clear();
    }

    private static boolean able(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !Vitals.out(player);
    }


    static boolean near(ServerPlayer player, ItemEntity item) {
        return item.isAlive() && !item.getItem().isEmpty() && item.level() == player.level() && player.distanceToSqr(item) <= REACH * REACH;
    }

    /** Moves what it can of the thing into the inventory, into the slot asked for first. */
    static int into(ServerPlayer player, ItemEntity item, int slot) {
        var stack = item.getItem();
        var kind = stack.getItem();
        int before = stack.getCount();
        var inv = player.getInventory();
        var moving = stack.copy();
        // The slots one can put anything in: the main ones and the other hand; armour goes where it belongs by itself.
        if (slot >= 0 && (slot < inv.items.size() || slot == OFFHAND)) {
            var there = inv.getItem(slot);
            if (there.isEmpty()) {
                inv.setItem(slot, moving.split(Math.min(moving.getCount(), moving.getMaxStackSize())));
            } else if (ItemStack.isSameItemSameComponents(there, moving) && there.getCount() < there.getMaxStackSize()) {
                int n = Math.min(moving.getCount(), there.getMaxStackSize() - there.getCount());
                there.grow(n);
                moving.shrink(n);
            }
        }
        if (!moving.isEmpty()) inv.add(moving);
        int taken = before - moving.getCount();
        if (taken <= 0) {
            player.displayClientMessage(Component.translatable("realhumancraft.pickup.full"), true);
            return 0;
        }
        player.take(item, taken);
        stack.shrink(taken);
        if (stack.isEmpty()) item.discard();
        else item.setItem(stack);
        player.awardStat(Stats.ITEM_PICKED_UP.get(kind), taken);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2f,
                (player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 1.4f + 2);
        player.inventoryMenu.broadcastChanges();
        player.containerMenu.broadcastChanges();
        return taken;
    }

    private static final int OFFHAND = 40;

    private Pickup() {}
}
