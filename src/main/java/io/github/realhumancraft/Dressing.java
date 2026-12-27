package io.github.realhumancraft;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

/** Armour goes on and comes off one piece after the other. Until a piece is on, it saves nobody and nobody sees it. */
public final class Dressing {
    /** Which slots, as bits in the order of {@link Armor#SLOTS}, hold a piece that isn't on yet. */
    static final String KEY = "vital.dressing";
    /** The animation of each slot, and its ticks; taking off is quicker. */
    private static final String[] MOVES = {"wear_head", "wear_chest", "wear_legs", "wear_feet"};
    private static final int[] TICKS = {30, 64, 56, 48};
    private static final float OFF = 0.6f;

    private record Piece(int slot, boolean on) {}

    private static final class Busy {
        final Deque<Piece> queue = new ArrayDeque<>();
        int left;
    }

    private static final Map<ServerPlayer, Busy> BUSY = new HashMap<>();

    /** Both sides know this. */
    public static boolean waits(LivingEntity body, EquipmentSlot slot) {
        int at = Armor.SLOTS.indexOf(slot);
        return at >= 0 && ((int) Vitals.get(body, KEY) >> at & 1) == 1;
    }

    /** What counts and is seen: nothing for a piece that isn't on yet. */
    static ItemStack worn(LivingEntity body, EquipmentSlot slot) {
        return waits(body, slot) ? ItemStack.EMPTY : body.getItemBySlot(slot);
    }

    static boolean busy(ServerPlayer player) {
        return BUSY.containsKey(player);
    }

    static void onChange(LivingEquipmentChangeEvent e) {
        int slot = Armor.SLOTS.indexOf(e.getSlot());
        // Whoever has just joined is dressed already, a damaged piece is still the same one, and a broken one falls off by itself.
        if (slot < 0 || !(e.getEntity() instanceof ServerPlayer p) || p.tickCount < 5 || !p.isAlive() || p.getAbilities().instabuild
                || ItemStack.isSameItem(e.getFrom(), e.getTo()) || e.getTo().isEmpty() && p.hurtTime > 0) return;
        var busy = BUSY.computeIfAbsent(p, k -> new Busy());
        var first = busy.queue.peekFirst();
        boolean waited = busy.queue.removeIf(piece -> piece.slot == slot && piece.on);
        // What wasn't on yet doesn't have to come off.
        if (!e.getTo().isEmpty() || !waited) busy.queue.add(new Piece(slot, !e.getTo().isEmpty()));
        if (busy.queue.isEmpty()) busy.left = 0;
        else if (busy.queue.getFirst() != first) begin(p, busy);
        mark(p, busy);
    }

    private static void begin(ServerPlayer player, Busy busy) {
        var piece = busy.queue.getFirst();
        busy.left = Math.round(TICKS[piece.slot] * (piece.on ? 1 : OFF) / Gait.pace(player));
        Vitals.react(player, MOVES[piece.slot]);
    }

    static void tick() {
        if (BUSY.isEmpty()) return;
        for (var player : List.copyOf(BUSY.keySet())) {
            var busy = BUSY.get(player);
            if (player.isRemoved() || !player.isAlive()) {
                BUSY.remove(player);
                continue;
            }
            // Nobody dresses while lying there.
            if (Vitals.limp(player) || --busy.left > 0) continue;
            busy.queue.pollFirst();
            mark(player, busy);
            if (!busy.queue.isEmpty()) begin(player, busy);
            else {
                BUSY.remove(player);
                Vitals.react(player, "");
            }
        }
    }

    private static void mark(ServerPlayer player, Busy busy) {
        int bits = 0;
        for (var piece : busy.queue) if (piece.on) bits |= 1 << piece.slot;
        if (bits == (int) Vitals.get(player, KEY)) return;
        var state = Injuries.copy(Injuries.of(player));
        if (bits == 0) state.remove(KEY);
        else state.put(KEY, (float) bits);
        player.setData(Injuries.STATE, state);
    }

    /** Whoever left half dressed has it all on when they come back. */
    static void settle(ServerPlayer player) {
        if (Vitals.get(player, KEY) > 0) mark(player, new Busy());
    }

    static void clear() {
        BUSY.clear();
    }

    private Dressing() {}
}
