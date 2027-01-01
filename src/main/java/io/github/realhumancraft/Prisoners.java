package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * What goes on with someone who is tied up (2471-2480): a sack over the head, a search of what they carry, a try to
 * get free when nobody watches, the grudge of one who was taken, and at last, for a raider kept long enough by a
 * village, a change of heart. Grapple does the tying itself.
 */
final class Prisoners {
    /** Chance that a search misses one thing they hid. */
    static final float HIDES = 0.3f;
    /** Blocks within which a guard who can see them keeps them from working at the rope. */
    static final double WATCHED = 10;
    /** How much faster the rope gives when nobody watches, and how much slower with a sack over the head. */
    static final float UNWATCHED = 2.5f, BLIND = 0.6f;
    /** Game time a raider must be kept near a village before they may turn; blocks to the village bell. */
    static final long REPENTS = 48000;
    static final int VILLAGE = 48;
    /** Blocks within which one with a grudge goes for whoever took them. */
    static final double GRUDGE = 16;

    private static final Map<LivingEntity, UUID> GRUDGES = new HashMap<>();

    static boolean hooded(LivingEntity body) {
        var posture = Posture.of(body);
        if (body.level().isClientSide) return posture != null && posture.move() == Posture.TIED && (posture.act() & Grapple.HOOD) != 0;
        return body.hasData(Grapple.BOUND) && (body.getData(Grapple.BOUND).how() & Grapple.HOOD) != 0;
    }

    // --- The sack (2471) ---------------------------------------------------------------

    static void hood(ServerPlayer who, LivingEntity target, ItemStack sack) {
        var bound = target.getData(Grapple.BOUND);
        target.setData(Grapple.BOUND, new Grapple.Bound(bound.loose(), bound.leader(), bound.rope(), bound.how() | Grapple.HOOD, bound.post()));
        if (!who.getAbilities().instabuild) sack.shrink(1);
        if (target instanceof Mob mob) mob.setTarget(null);
        target.level().playSound(null, target.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.8f, 0.8f);
    }

    static void unhood(ServerPlayer who, LivingEntity target) {
        var bound = target.getData(Grapple.BOUND);
        target.setData(Grapple.BOUND, new Grapple.Bound(bound.loose(), bound.leader(), bound.rope(), bound.how() & ~Grapple.HOOD, bound.post()));
        target.removeEffect(MobEffects.BLINDNESS);
        Wedged.give(who, new ItemStack(Things.SACK));
        target.level().playSound(null, target.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.8f, 1);
    }

    /** What a shout under the sack comes out as. */
    static String muffled(String said) {
        var out = new StringBuilder();
        for (char c : said.toCharArray()) out.append(Character.isLetter(c) ? "mhm".charAt(Math.abs(c) % 3) : c);
        return out.toString();
    }

    // --- The search (2472) -------------------------------------------------------------

    /** A player's things, seen as a chest while they are still tied; the one they hid is not there. */
    private static final class Pockets implements Container {
        private final Player held;
        private final int hidden;

        Pockets(Player held, int hidden) {
            this.held = held;
            this.hidden = hidden;
        }

        private boolean shown(int slot) {
            return slot < held.getInventory().getContainerSize() && slot != hidden;
        }

        @Override
        public int getContainerSize() {
            return 45;
        }

        @Override
        public boolean isEmpty() {
            for (int i = 0; i < 45; i++) if (!getItem(i).isEmpty()) return false;
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return shown(slot) ? held.getInventory().getItem(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            return shown(slot) ? held.getInventory().removeItem(slot, count) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return shown(slot) ? held.getInventory().removeItemNoUpdate(slot) : ItemStack.EMPTY;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (shown(slot)) held.getInventory().setItem(slot, stack);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return shown(slot);
        }

        @Override
        public void setChanged() {}

        @Override
        public boolean stillValid(Player player) {
            return held.isAlive() && held.hasData(Grapple.BOUND) && player.distanceTo(held) < 4;
        }

        @Override
        public void clearContent() {}
    }

    /** Goes through what a tied one carries: a player's things open as a chest, a mob's fall at its feet. */
    static void frisk(ServerPlayer who, LivingEntity target) {
        if (!target.isAlive() || !target.hasData(Grapple.BOUND) || who.distanceTo(target) > 3 || !who.getMainHandItem().isEmpty() || Grapple.occupied(who)) return;
        boolean hides = target.getRandom().nextFloat() < HIDES && !Vitals.out(target);
        target.level().playSound(null, target.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.7f, 0.9f);
        if (target instanceof Player held) {
            List<Integer> full = new ArrayList<>();
            for (int i = 0; i < held.getInventory().getContainerSize(); i++) if (!held.getInventory().getItem(i).isEmpty()) full.add(i);
            int hidden = hides && !full.isEmpty() ? full.get(target.getRandom().nextInt(full.size())) : -1;
            who.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChestMenu(MenuType.GENERIC_9x5, id, inventory, new Pockets(held, hidden), 5), held.getDisplayName()));
            return;
        }
        List<ItemStack> found = new ArrayList<>();
        var slots = new ArrayList<EquipmentSlot>(List.of(EquipmentSlot.values()));
        if (hides) slots.remove(target.getRandom().nextInt(slots.size()));
        for (var slot : slots) {
            if (slot == EquipmentSlot.BODY) continue;
            var stack = target.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            found.add(stack.copy());
            target.setItemSlot(slot, ItemStack.EMPTY);
        }
        if (target instanceof InventoryCarrier carrier) {
            var inv = carrier.getInventory();
            int skip = hides && !inv.isEmpty() ? target.getRandom().nextInt(inv.getContainerSize()) : -1;
            for (int i = 0; i < inv.getContainerSize(); i++) if (i != skip && !inv.getItem(i).isEmpty()) found.add(inv.removeItemNoUpdate(i));
        }
        for (var stack : found) Wedged.fall(target, stack, 0.2);
        who.displayClientMessage(Component.translatable(found.isEmpty() ? "realhumancraft.prisoner.frisked_nothing" : "realhumancraft.prisoner.frisked", target.getDisplayName(), found.size()), true);
    }

    // --- Held, watched and let go (2473, 2479, 2480) -----------------------------------------

    static void taken(ServerPlayer who, LivingEntity target) {
        target.setData(Grapple.CAPTOR, who.getStringUUID());
        target.setData(Grapple.CAPTIVE, target.level().getGameTime());
        GRUDGES.remove(target);
    }

    /** How fast the rope gives: faster when no guard sees them, slower in the dark of a sack. */
    static float watched(LivingEntity body, Grapple.Bound bound) {
        boolean blind = (bound.how() & Grapple.HOOD) != 0;
        // Under the sack they cannot tell whether anyone is there, and work slowly either way.
        if (blind) return BLIND;
        for (var p : body.level().getEntitiesOfClass(Player.class, body.getBoundingBox().inflate(WATCHED), p -> p.isAlive() && !p.isSpectator() && !p.isSleeping())) {
            if (body.hasLineOfSight(p)) return 1;
        }
        return UNWATCHED;
    }

    /** Once a second for one who is tied. */
    static void held(LivingEntity body, Grapple.Bound bound, long now) {
        if ((bound.how() & Grapple.HOOD) != 0) {
            if (body instanceof Player) body.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, false));
            else if (body instanceof Mob mob) mob.setTarget(null);
        }
        if (body instanceof AbstractIllager raider && body.hasData(Grapple.CAPTIVE) && now - body.getData(Grapple.CAPTIVE) > REPENTS && body.level() instanceof ServerLevel level
                && level.getPoiManager().findClosest(p -> p.is(PoiTypes.MEETING), body.blockPosition(), VILLAGE, PoiManager.Occupancy.ANY).isPresent()) {
            repent(raider, level);
        }
    }

    /** Kept long enough among villagers, a raider lays down the axe and becomes one of them (2480). */
    private static void repent(AbstractIllager raider, ServerLevel level) {
        var captor = raider.getData(Grapple.CAPTOR);
        Grapple.freed(raider);
        var villager = raider.convertTo(EntityType.VILLAGER, false);
        if (villager == null) return;
        villager.removeData(Grapple.CAPTOR);
        villager.removeData(Grapple.CAPTIVE);
        GRUDGES.remove(villager);
        if (!captor.isEmpty()) villager.getGossips().add(UUID.fromString(captor), GossipType.MINOR_POSITIVE, 25);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.5, villager.getZ(), 12, 0.4, 0.4, 0.4, 0);
        level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1, 1);
    }

    /** Let go: the sack falls off, and whoever took them is not forgotten. */
    static void freed(LivingEntity body) {
        if (body.level().isClientSide || !body.hasData(Grapple.BOUND)) return;
        if ((body.getData(Grapple.BOUND).how() & Grapple.HOOD) != 0) {
            body.removeEffect(MobEffects.BLINDNESS);
            if (body.isAlive()) Wedged.fall(body, new ItemStack(Things.SACK), 0.3);
        }
        var captor = body.getExistingData(Grapple.CAPTOR).orElse("");
        body.removeData(Grapple.CAPTIVE);
        if (captor.isEmpty() || !body.isAlive() || !(body instanceof Mob)) return;
        var id = UUID.fromString(captor);
        // A villager tells the others, and the village's golem takes that ill of whoever it was.
        if (body instanceof Villager villager) villager.getGossips().add(id, GossipType.MAJOR_NEGATIVE, 25);
        else GRUDGES.put(body, id);
    }

    /** Every two seconds: one with a grudge who sees the one who took them goes for them. */
    static void tick(net.minecraft.server.MinecraftServer server) {
        if (GRUDGES.isEmpty() || server.getTickCount() % 40 != 0) return;
        GRUDGES.entrySet().removeIf(e -> {
            var body = e.getKey();
            if (!body.isAlive() || body.isRemoved()) return true;
            if (body.hasData(Grapple.BOUND) || !(body instanceof Mob mob)) return false;
            var captor = body.level().getPlayerByUUID(e.getValue());
            if (captor != null && captor.isAlive() && !captor.isCreative() && body.distanceTo(captor) < GRUDGE && mob.hasLineOfSight(captor) && mob.getTarget() == null) mob.setTarget(captor);
            return false;
        });
    }

    static boolean holdsGrudge(LivingEntity body, Player against) {
        return against.getUUID().equals(GRUDGES.get(body));
    }

    static void clear() {
        GRUDGES.clear();
    }

    private Prisoners() {}
}
