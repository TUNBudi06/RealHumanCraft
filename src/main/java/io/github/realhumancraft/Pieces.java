package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Parts that came off a body. Each is a dead copy of its owner of which all the rest is missing, so it falls, lies there and is saved like any corpse. */
final class Pieces {
    /** Marks a body as a piece: 1, plus the owner's look (0 to 15), plus 16 for each step of how badly it is torn. */
    static final String PIECE = "vital.piece";
    /** When a body died, in ticks of the world, where Minecraft keeps other mods' notes. */
    private static final String DIED = "rhc_died";
    /** Kilograms from which a piece is carried in the arms like a body, and those that slow someone down by half. */
    private static final float BIG = 16, SLOWS = 40;
    private static final float HEAD = 0.25f;
    /** Blocks per tick a piece moves away, along the blow and up. */
    private static final double AWAY = 0.07, ALONG = 0.1, UP = 0.16;
    /** Where fingers and toes begin, as a share from the top of the lowest region. */
    private static final float KNUCKLES = 0.68f;
    /** Ticks a piece still twitches and bleeds. */
    static final int FRESH = 1200;

    static boolean is(LivingEntity body) {
        return Injuries.of(body).containsKey(PIECE);
    }

    /** Whether nobody lives on without what is gone. */
    static boolean ruined(Map<String, Float> state) {
        return state.containsKey("head.lost") || state.containsKey("neck.lost") || state.containsKey("belly.lost");
    }

    /** After a blow: everything that has just come off falls to the ground on its own. */
    static void drop(LivingEntity body, Anatomy anatomy, Map<String, Float> before, Map<String, Float> after, Injuries.Blow blow) {
        if (!(body.level() instanceof ServerLevel) || !body.isAddedToLevel() || ServerConfig.PIECES.get() == 0 || !Fallen.breaksUp(body)) return;
        List<String> regions = anatomy.regions(), gone = regions.stream().filter(r -> after.containsKey(r + ".lost") && !before.containsKey(r + ".lost")).toList();
        for (String root : gone) {
            int inner = (int) anatomy.inner()[regions.indexOf(root)];
            if (inner >= 0 && gone.contains(regions.get(inner))) continue;
            Set<String> parts = new LinkedHashSet<>();
            for (String r : gone) if (hangsOn(anatomy, r, root)) parts.add(r);
            // The neck comes with the head, which is one box.
            if (parts.contains("head")) parts.remove("neck");
            make(body, anatomy, before, parts, after.getOrDefault(root + ".at", 0f), after.getOrDefault(root + ".bite", 0f), 0, blow);
        }
        for (String region : regions) {
            int fresh = Math.round(after.getOrDefault(region + ".digits", 0f) * Limbs.FIVE) & ~Math.round(before.getOrDefault(region + ".digits", 0f) * Limbs.FIVE);
            if (fresh != 0 && !region.equals("head") && !after.containsKey(region + ".lost")) make(body, anatomy, before, Set.of(region), KNUCKLES, 0, Limbs.FIVE & ~fresh, blow);
        }
    }

    private static boolean hangsOn(Anatomy anatomy, String region, String root) {
        for (int i = anatomy.regions().indexOf(region); i >= 0; i = (int) anatomy.inner()[i]) if (anatomy.regions().get(i).equals(root)) return true;
        return false;
    }

    /** @param missing fingers that are not part of it, one bit each */
    private static void make(LivingEntity body, Anatomy anatomy, Map<String, Float> before, Set<String> parts, float at, float rough, int missing, Injuries.Blow blow) {
        var piece = copy(body);
        if (piece == null) return;
        Grafts.keep(body, piece, parts);
        boolean bleeds = anatomy.blood() != Anatomy.NONE && Bodies.of(body) != Bodies.Kind.BONE && Bodies.of(body) != Bodies.Kind.METAL;
        Map<String, Float> state = Injuries.copy(Map.of());
        String root = parts.contains("head") ? "head" : parts.iterator().next();
        for (String region : anatomy.regions()) {
            boolean mine = parts.contains(region);
            if (!mine || before.containsKey(region + ".lost")) state.put(region + ".lost", 1f);
            if (!mine) continue;
            before.forEach((key, value) -> {
                if (key.startsWith(region + ".") && !key.endsWith(".hang") && !key.endsWith(".at")) state.put(key, value);
            });
            if (before.containsKey(region + ".lost") && before.containsKey(region + ".at")) state.put(region + ".at", before.get(region + ".at"));
        }
        if (at > 0 && !root.equals("head")) state.put(root + ".at", at);
        if (missing > 0) state.put(root + ".digits", missing / (float) Limbs.FIVE);
        if (bleeds) state.put(root + ".bleed", 0.6f);
        int owner = is(body) ? (int) Vitals.get(body, PIECE) - 1 : body.getUUID().hashCode();
        state.put(PIECE, 1f + Math.floorMod(owner, Limbs.SEEDS) + Limbs.SEEDS * Math.round(rough * Limbs.ROUGHEST));
        piece.setData(Injuries.STATE, state);
        var marks = Marks.of(body).stream().filter(m -> parts.contains(m.region())).toList();
        if (!marks.isEmpty()) piece.setData(Marks.MARKS, marks);
        var stuck = Stuck.of(body).stream().filter(s -> parts.contains(s.region()) && !s.weapon()).toList();
        if (!stuck.isEmpty()) Stuck.set(piece, stuck);
        if (held != null) {
            held.add(piece);
            return;
        }
        body.level().addFreshEntity(piece);
        Fallen.start(piece, fling(body, piece, anatomy.regions().indexOf(root), anatomy, blow), Fallen.of(body) instanceof Fallen f ? f.poses(anatomy) : null);
    }

    /** While this is set, what comes off is handed to it and is not in the world; see {@link #drop} and {@link #lay}. */
    static List<LivingEntity> held;

    /** One that was held and finds no hand falls where it is. */
    static void drop(LivingEntity piece) {
        piece.level().addFreshEntity(piece);
        Fallen.start(piece, DeathPayload.quiet(piece, DeathPayload.Manner.LIMP));
    }

    /** Puts one down flat, its middle at {@code at} and its far end towards {@code way}. */
    static void lay(LivingEntity piece, Vec3 at, Vec3 way) {
        var turn = new Quaternionf().rotationTo(new Vector3f(0, -1, 0), way.toVector3f());
        Vec3 middle = middle(piece);
        // Until a client has the ragdoll it draws the piece upright: that too with its middle at the spot.
        Vector3f off = middle.toVector3f().sub(turn.transform(middle.toVector3f()));
        Vec3 feet = at.subtract(middle);
        piece.moveTo(feet.x, feet.y, feet.z, 0, 0);
        piece.yBodyRot = piece.yBodyRotO = piece.yHeadRot = piece.yHeadRotO = 0;
        var anatomy = Anatomy.of(piece);
        var like = new float[anatomy.regions().size() * 7];
        for (int i = 0; i < like.length; i += 7) System.arraycopy(new float[] {turn.x, turn.y, turn.z, turn.w, off.x, off.y, off.z}, 0, like, i, 7);
        piece.level().addFreshEntity(piece);
        Fallen.start(piece, DeathPayload.quiet(piece, DeathPayload.Manner.LIMP), like);
    }

    /** The same creature again, dead and with empty hands. */
    private static LivingEntity copy(LivingEntity body) {
        LivingEntity piece;
        if (body instanceof Player p) {
            var remains = Things.REMAINS.create(body.level());
            remains.setOwner(p.getGameProfile());
            for (var slot : EquipmentSlot.values()) if (slot.isArmor()) remains.setItemSlot(slot, p.getItemBySlot(slot).copy());
            // What comes off a corpse is as old as it is.
            if (p.getPersistentData().contains(DIED)) remains.getPersistentData().putLong(DIED, p.getPersistentData().getLong(DIED));
            piece = remains;
        } else {
            if (!(body.getType().create(body.level()) instanceof LivingEntity other)) return null;
            var tag = body.saveWithoutId(new CompoundTag());
            for (String not : List.of("UUID", "Passengers", "HandItems", "CustomName", "leash")) tag.remove(not);
            other.load(tag);
            piece = other;
        }
        piece.removeData(Marks.MARKS);
        piece.removeData(Stuck.STUCK);
        // It fell off with the body it belongs to.
        piece.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        piece.moveTo(body.getX(), body.getY(), body.getZ(), body.getYRot(), 0);
        piece.yBodyRot = piece.yBodyRotO = piece.yHeadRot = piece.yHeadRotO = body.yBodyRot;
        Health.dead(piece);
        if (!piece.getPersistentData().hasUUID(Grafts.FROM)) piece.getPersistentData().putUUID(Grafts.FROM, body.getUUID());
        died(piece, body.level());
        return piece;
    }

    private static DeathPayload fling(LivingEntity body, LivingEntity piece, int region, Anatomy anatomy, Injuries.Blow blow) {
        var random = body.getRandom();
        var size = body.getDimensions(Pose.STANDING);
        Vec3 out = anatomy.point(region, new Vec3(0.5, 0.5, 0.5), size.width(), size.height()).multiply(1, 0, 1).yRot((float) Math.toRadians(-body.yBodyRot)).normalize();
        Vec3 way = blow.direction() == null ? Vec3.ZERO : blow.direction().multiply(1, 0, 1).normalize();
        Vec3 speed = body.getDeltaMovement().multiply(1, 0, 1).add(out.scale(AWAY)).add(way.scale(ALONG)).add(random.nextGaussian() * 0.03, UP * (0.5 + random.nextDouble()), random.nextGaussian() * 0.03);
        var quiet = DeathPayload.quiet(piece, DeathPayload.Manner.LIMP).acting(DeathPayload.Manner.LIMP, Orders.Act.WRITHE, "", 0.35f, 4 + random.nextInt(4));
        return blow.kind() == Injuries.Kind.BLAST && blow.origin() != null ? quiet.pushed(speed, DeathPayload.BLAST, blow.origin(), Vec3.ZERO, blow.damage())
                : quiet.pushed(speed, DeathPayload.NONE, piece.position(), Vec3.ZERO, 0);
    }

    // --- How long it has been dead ------------------------------------------

    static void died(LivingEntity body, Level level) {
        if (!body.getPersistentData().contains(DIED)) body.getPersistentData().putLong(DIED, level.getGameTime());
    }

    /** Ticks since a body died, or 0. */
    static long age(Entity body, Level level) {
        return age(body.getPersistentData(), level);
    }

    private static long age(CompoundTag data, Level level) {
        return data.contains(DIED) ? Math.max(0, level.getGameTime() - data.getLong(DIED)) : 0;
    }

    /** Makes what an item holds {@code ticks} older, or younger for a negative number. */
    static void older(ItemStack stack, long ticks) {
        var data = stack.get(DataComponents.ENTITY_DATA);
        if (data == null) return;
        var tag = data.copyTag();
        var notes = tag.getCompound("NeoForgeData");
        if (!notes.contains(DIED)) return;
        notes.putLong(DIED, notes.getLong(DIED) - ticks);
        stack.set(DataComponents.ENTITY_DATA, CustomData.of(tag));
    }

    // --- In the hand --------------------------------------------------------

    /** Kilograms of what is left, as the share its boxes have of the whole body. */
    static float mass(LivingEntity body, float whole) {
        var anatomy = Anatomy.of(body);
        var state = Injuries.of(body);
        float all = 0, left = 0;
        for (int i = 0; i < anatomy.regions().size(); i++) {
            float[] b = anatomy.box(i);
            float size = (b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2]);
            String region = anatomy.regions().get(i);
            // Minecraft's heads are far bigger than their weight.
            if (region.equals("head")) size *= HEAD;
            all += size;
            if (!state.containsKey(region + ".lost")) left += size * (1 - state.getOrDefault(region + ".at", 0f));
        }
        return whole * left / all;
    }

    /** Someone picks a piece up. False if it is no piece, or too big for one hand. */
    static boolean take(ServerPlayer player, LivingEntity piece) {
        if (!is(piece) || piece.isAlive() || piece.isRemoved()) return false;
        float mass = Carry.mass(piece);
        if (mass > BIG) return false;
        var stack = stack(piece, mass);
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        else if (!player.getInventory().add(stack)) return false;
        player.level().playSound(null, piece.blockPosition(), SoundEvents.SLIME_BLOCK_PLACE, player.getSoundSource(), 0.5f, 0.8f);
        piece.discard();
        return true;
    }

    static ItemStack stack(LivingEntity piece, float mass) {
        var stack = new ItemStack(Things.SEVERED);
        var tag = piece.saveWithoutId(new CompoundTag());
        tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(piece.getType()).toString());
        for (String not : List.of("UUID", "Pos", "Motion", "Brain", "Offers", "Inventory")) tag.remove(not);
        stack.set(DataComponents.ENTITY_DATA, CustomData.of(tag));
        var state = Injuries.of(piece);
        String region = Anatomy.of(piece).regions().stream().filter(r -> !state.containsKey(r + ".lost")).findFirst().orElse("body");
        String owner = piece instanceof Remains r && r.owner() != null ? r.owner().getName() : null;
        stack.set(DataComponents.ITEM_NAME, Component.translatable("realhumancraft.piece", Injuries.name(region), owner == null ? piece.getType().getDescription() : Component.literal(owner)));
        float slow = Mth.clamp(mass / SLOWS, 0, 0.5f);
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder().add(Attributes.MOVEMENT_SPEED,
                new AttributeModifier(Injuries.id("piece"), -slow, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.HAND).build().withTooltip(false));
        return stack;
    }

    static long age(ItemStack stack, Level level) {
        return age(stack.getOrDefault(DataComponents.ENTITY_DATA, CustomData.EMPTY).copyTag().getCompound("NeoForgeData"), level);
    }

    /** What an item holds, as a creature; null if it is empty. */
    static LivingEntity of(ItemStack stack, Level level) {
        var data = stack.getOrDefault(DataComponents.ENTITY_DATA, CustomData.EMPTY);
        return data.isEmpty() ? null : EntityType.loadEntityRecursive(data.copyTag(), level, e -> e) instanceof LivingEntity l ? l : null;
    }

    /** A dropped or thrown one lies there as a part of a body again, and not as an item. */
    static Entity put(Level level, Entity item, ItemStack stack) {
        var piece = of(stack, level);
        if (piece == null || !Fallen.breaksUp(piece)) return null;
        piece.moveTo(item.getX(), item.getY() - height(piece), item.getZ(), item.getYRot(), 0);
        piece.yBodyRot = piece.yBodyRotO = piece.yHeadRot = piece.yHeadRotO = item.getYRot();
        LANDING.add(new Landing(piece, item.getDeltaMovement()));
        return piece;
    }

    /** How high above the feet the middle of what is left of someone would be. */
    static double height(LivingEntity piece) {
        return middle(piece).y;
    }

    /** From the feet to the middle of what is left, in blocks, for a body that looks to +z. */
    static Vec3 middle(LivingEntity piece) {
        return edges(piece)[0].add(edges(piece)[1]).scale(0.5);
    }

    static double length(LivingEntity piece) {
        Vec3 size = edges(piece)[1].subtract(edges(piece)[0]);
        return Math.max(size.y, Math.max(size.x, size.z));
    }

    private static Vec3[] edges(LivingEntity piece) {
        var anatomy = Anatomy.of(piece);
        var state = Injuries.of(piece);
        var size = piece.getDimensions(Pose.STANDING);
        Vec3 low = new Vec3(9, 99, 9), high = new Vec3(-9, -9, -9);
        for (int i = 0; anatomy != null && i < anatomy.regions().size(); i++) {
            String region = anatomy.regions().get(i);
            if (state.containsKey(region + ".lost")) continue;
            Vec3 a = anatomy.point(i, Vec3.ZERO, size.width(), size.height()), b = anatomy.point(i, new Vec3(1, 1 - state.getOrDefault(region + ".at", 0f), 1), size.width(), size.height());
            low = new Vec3(Math.min(low.x, a.x), Math.min(low.y, a.y), Math.min(low.z, a.z));
            high = new Vec3(Math.max(high.x, b.x), Math.max(high.y, b.y), Math.max(high.z, b.z));
        }
        return new Vec3[] {low, high};
    }

    /** @param speed null for one that already lay there */
    private record Landing(LivingEntity piece, Vec3 speed) {}

    /** Thrown pieces that Minecraft is about to put into the world. */
    private static final List<Landing> LANDING = new ArrayList<>();

    /** A corpse that was saved with the world. */
    static void back(LivingEntity body) {
        if (Fallen.suits(body)) LANDING.add(new Landing(body, null));
    }

    static void tick() {
        LANDING.removeIf(l -> {
            if (l.piece.isRemoved()) return true;
            if (!l.piece.isAddedToLevel()) return false;
            var quiet = DeathPayload.quiet(l.piece, DeathPayload.Manner.LIMP);
            if (l.speed == null) Fallen.back(l.piece, quiet);
            else Fallen.start(l.piece, quiet.pushed(l.speed, DeathPayload.NONE, l.piece.position(), Vec3.ZERO, 0));
            return true;
        });
    }

    static void clear() {
        LANDING.clear();
    }

    private Pieces() {}
}
