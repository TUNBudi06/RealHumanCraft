package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Limbs of someone else, or one's own, sewn back on: which piece fits which stump, what the operation does, whose limb
 * each region is from then on, and how the body takes it. The sums are in native/physiology/src/transplant.rs.
 */
final class Grafts {
    /** Rot a zombie's limb gathers each second on a living body: a third of the way in about a Minecraft day. */
    static final float UNDEAD_ROTS = 0.00025f;

    /** In a piece's persistent data: whose it was. */
    static final String FROM = "rhc_from";
    /** Ticks between two looks at a limb in someone's pockets, and how long it stays sterile. */
    static final int EVERY = 100, STAYS_STERILE = 24000;
    /** Seconds until a limb in the hand is "a bit old" and "too old"; about what tuning.rs makes of them. */
    private static final int BIT_OLD = 400, TOO_OLD = 900;
    /** How much longer than the stump a donor may be cut, as a share of a region. */
    private static final float CUT_TO_LENGTH = 0.15f;
    /** Chance that an unsterile limb of the living dead brings their infection. */
    private static final float ZOMBIE_RISK = 0.35f;
    /** What a limb just sewn on loses of its muscle, and what a flaw leaves of that for good. */
    private static final float WEAK = 0.45f, FLAW = 0.3f;
    private static final TagKey<EntityType<?>> DONORS = TagKey.create(Registries.ENTITY_TYPE, Injuries.id("donors"));

    static final DataComponentType<Long> STERILE = DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build();

    /**
     * Whose limb a region is.
     *
     * @param from share of the region, from the top, that is still the patient's own; -1 where no seam runs
     * @param owner the player it was, for their skin
     */
    record Graft(String region, String type, UUID donor, Optional<ResolvableProfile> owner, float from) {
        static final Codec<Graft> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("region").forGetter(Graft::region), Codec.STRING.fieldOf("type").forGetter(Graft::type),
                UUIDUtil.CODEC.fieldOf("donor").forGetter(Graft::donor), ResolvableProfile.CODEC.optionalFieldOf("owner").forGetter(Graft::owner),
                Codec.FLOAT.fieldOf("from").forGetter(Graft::from)).apply(i, Graft::new));
    }

    static final AttachmentType<List<Graft>> GRAFTS = AttachmentType.<List<Graft>>builder(() -> List.of())
            .serialize(Save.stored("grafts", Graft.CODEC.listOf())).sync(Net.Traffic.SKIN.counted(ByteBufCodecs.fromCodec(Graft.CODEC.listOf()))).build();

    static List<Graft> of(LivingEntity body) {
        return body.getExistingData(GRAFTS).orElse(List.of());
    }

    private static void set(LivingEntity body, List<Graft> grafts) {
        if (grafts.isEmpty()) body.removeData(GRAFTS);
        else body.setData(GRAFTS, List.copyOf(grafts));
    }

    // --- The limb in the hand -----------------------------------------------

    static void sterilise(ItemStack stack, Level level) {
        stack.set(STERILE, level.getGameTime() + STAYS_STERILE);
    }

    static boolean sterile(ItemStack stack, Level level) {
        return stack.getOrDefault(STERILE, 0L) > level.getGameTime();
    }

    /** Warmth hurries a limb in someone's pockets on, frost holds it back. */
    static void weather(ItemStack stack, Level level, BlockPos at) {
        float warm = level.getBiome(at).value().getBaseTemperature();
        if (warm > 1.5f) Pieces.older(stack, EVERY / 2);
        else if (warm < 0.15f) Pieces.older(stack, -EVERY * 3 / 4);
    }

    /** What an item holds, if it is one arm or one leg that can be given to someone. */
    record Limb(LivingEntity piece, String part) {}

    private static final Map<CustomData, Optional<Limb>> READ = Collections.synchronizedMap(new WeakHashMap<>());

    static Limb read(ItemStack stack, Level level) {
        if (!stack.is(Things.SEVERED)) return null;
        var data = stack.getOrDefault(DataComponents.ENTITY_DATA, CustomData.EMPTY);
        var known = READ.get(data);
        if (known == null || known.isPresent() && known.get().piece.level() != level) READ.put(data, known = Optional.ofNullable(limb(Pieces.of(stack, level))));
        return known.orElse(null);
    }

    private static Limb limb(LivingEntity piece) {
        if (piece == null || !piece.getType().is(DONORS)) return null;
        var anatomy = Anatomy.of(piece);
        if (anatomy == null) return null;
        var state = Injuries.of(piece);
        var parts = anatomy.regions().stream().filter(r -> !state.containsKey(r + ".lost")).map(r -> part(anatomy, r)).distinct().toList();
        return parts.size() == 1 && arm(parts.getFirst()) ? new Limb(piece, parts.getFirst()) : null;
    }

    /** The arm or leg a region is of. Not Works.partOf: that class is the client's. */
    private static String part(Anatomy anatomy, String region) {
        return anatomy.parts().get(anatomy.regions().indexOf(region));
    }

    private static boolean arm(String part) {
        return part.endsWith("_arm") || part.endsWith("_leg");
    }

    private static float worst(Limb limb, String... channels) {
        var state = Injuries.of(limb.piece);
        float worst = 0;
        for (String region : Anatomy.of(limb.piece).regions()) {
            if (state.containsKey(region + ".lost")) continue;
            for (String channel : channels) worst = Math.max(worst, state.getOrDefault(region + channel, 0f));
        }
        return worst;
    }

    private static float ragged(Limb limb) {
        float piece = Vitals.get(limb.piece, Pieces.PIECE);
        return piece > 0 ? ((int) piece - 1) / Limbs.SEEDS / (float) Limbs.ROUGHEST : 0;
    }

    /** Says in words what the limb is worth; false for anything that is no donor. */
    static boolean tooltip(ItemStack stack, Level level, List<Component> lines) {
        var limb = read(stack, level);
        if (limb == null) return false;
        long seconds = Pieces.age(stack, level) / 20;
        lines.add(Component.translatable("realhumancraft.donor." + (seconds < BIT_OLD ? "fresh" : seconds < TOO_OLD ? "bitOld" : "tooOld")).withStyle(ChatFormatting.GRAY));
        if (worst(limb, ".bone") >= 0.3f || worst(limb, ".cut", ".hole", ".burn", ".bite") >= 0.2f || worst(limb, ".infection", ".rot") > 0.05f || ragged(limb) > 0)
            lines.add(Component.translatable("realhumancraft.donor.damaged").withStyle(ChatFormatting.RED));
        lines.add(Component.translatable("realhumancraft.donor." + (sterile(stack, level) ? "sterile" : "unsterile")).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("realhumancraft.donor.help", KeyPlan.keys()).withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    // --- Who fits where -----------------------------------------------------

    private static boolean blade(ItemStack stack) {
        return stack.is(Items.SHEARS) || stack.is(ItemTags.SWORDS);
    }

    /** A surgical kit, or a blade with string at hand. */
    static boolean tool(Player player, ItemStack stack) {
        return stack.is(Things.SURGICAL_KIT) || blade(stack) && player.getInventory().contains(new ItemStack(Items.STRING));
    }

    /** The donor limb, if one hand holds it and {@code hand} or the other the tool for it; else null. */
    static ItemStack pair(Player player, InteractionHand hand) {
        var one = player.getItemInHand(hand);
        var two = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (two.is(Things.SEVERED) && tool(player, one) && read(two, player.level()) != null) return two;
        return one.is(Things.SEVERED) && tool(player, two) && read(one, player.level()) != null ? one : null;
    }

    /** The topmost missing region of an arm or a leg, which is where a new one is joined. */
    static boolean stump(LivingEntity body, String region) {
        var anatomy = Anatomy.of(body);
        String part = part(anatomy, region);
        if (!arm(part) || Vitals.get(body, region + ".lost") == 0) return false;
        int inner = (int) anatomy.inner()[anatomy.regions().indexOf(region)];
        return inner < 0 || !part(anatomy, anatomy.regions().get(inner)).equals(part) || Vitals.get(body, anatomy.regions().get(inner) + ".lost") == 0;
    }

    /** Whether the limb in hand reaches this stump; says why not. */
    static boolean fits(ServerPlayer player, InteractionHand hand, LivingEntity body, String region) {
        var stack = pair(player, hand);
        var limb = stack == null ? null : read(stack, player.level());
        String why = limb == null ? "nothing" : !limb.part.equals(part(Anatomy.of(body), region)) ? "side" : !reaches(limb.piece, body, region) ? "short" : null;
        if (why != null) player.displayClientMessage(Component.translatable("realhumancraft.transplant." + why), true);
        return why == null;
    }

    private static boolean reaches(LivingEntity piece, LivingEntity body, String region) {
        return Anatomy.of(piece).regions().contains(region) && Vitals.get(piece, region + ".lost") == 0
                && Vitals.get(piece, region + ".at") <= Vitals.get(body, region + ".at") + CUT_TO_LENGTH;
    }

    // --- The operation ------------------------------------------------------

    /** All steps are done: the limb goes on, or is lost. Returns what to write into the history. */
    static String join(ServerPlayer player, InteractionHand hand, LivingEntity body, String root, float quality) {
        var stack = pair(player, hand);
        if (stack == null || !fits(player, hand, body, root)) return "partly";
        var level = player.serverLevel();
        var limb = read(stack, level);
        var piece = limb.piece;
        var toolHand = player.getMainHandItem() == stack ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var tool = player.getItemInHand(toolHand);
        var anatomy = Anatomy.of(body);
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        var theirs = Injuries.of(piece);
        var before = of(piece).stream().filter(g -> g.region.equals(root)).findFirst().orElse(null);
        var persisted = piece.getPersistentData();
        UUID donor = before != null ? before.donor : persisted.hasUUID(FROM) ? persisted.getUUID(FROM) : piece.getUUID();
        String type = before != null ? before.type : BuiltInRegistries.ENTITY_TYPE.getKey(piece.getType()).toString();
        Optional<ResolvableProfile> owner = before != null ? before.owner
                : piece instanceof Remains r && r.owner() != null ? Optional.of(new ResolvableProfile(r.owner())) : Optional.empty();
        boolean own = donor.equals(body.getUUID()), undead = Bodies.of(piece) == Bodies.Kind.UNDEAD, clean = sterile(stack, level);

        // Numbing and antiseptic can't go on what is gone, so what holds it counts.
        int inner = (int) anatomy.inner()[anatomy.regions().indexOf(root)];
        String beside = inner < 0 ? root : anatomy.regions().get(inner);
        int patient = Vitals.out(body) ? 2 : Math.max(state.getOrDefault(root + ".numb", 0f), state.getOrDefault(beside + ".numb", 0f)) >= 0.5f ? 1 : 0;
        float worth = Engine.donor(Pieces.age(stack, level) / 20f, worst(limb, ".bone"), worst(limb, ".cut", ".hole", ".burn", ".bite"), ragged(limb),
                worst(limb, ".infection"), worst(limb, ".rot"), undead);
        var at = BlockPos.containing(body.getX(), body.getY() + 0.5, body.getZ());
        var outcome = Engine.transplant(quality, patient, body == player, level.getMaxLocalRawBrightness(at) / 15f, OperatingTable.under(body),
                Math.max(state.getOrDefault(root + ".iodine", 0f), state.getOrDefault(beside + ".iodine", 0f)), state.getOrDefault("vital.pain", 0f),
                state.getOrDefault("vital.blood", 0f), worth, clean, sterile(tool, level), !tool.is(Things.SURGICAL_KIT), own, player.getRandom().nextFloat());

        stack.consume(1, player);
        if (!player.getAbilities().instabuild && !tool.is(Things.SURGICAL_KIT)) {
            var inventory = player.getInventory();
            int string = inventory.findSlotMatchingItem(new ItemStack(Items.STRING));
            if (string >= 0) inventory.removeItem(string, 1);
        }
        tool.hurtAndBreak(1, player, LivingEntity.getSlotForHand(toolHand));

        String how = "transplant_" + outcome.name().toLowerCase(java.util.Locale.ROOT);
        player.displayClientMessage(Component.translatable("realhumancraft.how." + how), true);
        if (outcome == Surgery.FAILED) {
            state.merge(root + ".bleed", 0.6f, (a, b) -> Math.min(1, a + b));
            state.merge("vital.blood", 0.04f, Float::sum);
            body.setData(Injuries.STATE, state);
            Vitals.watch(body);
            return how;
        }
        if (state.remove(root + ".tourniquet") != null && !player.getAbilities().instabuild) player.getInventory().placeItemBackInInventory(new ItemStack(Things.TOURNIQUET));
        float seam = state.getOrDefault(root + ".at", 0f);
        var records = new ArrayList<>(of(body));
        var marks = new ArrayList<>(Marks.of(body));
        for (String region : anatomy.regions()) {
            if (!hangsOn(anatomy, region, root)) continue;
            boolean there = Anatomy.of(piece).regions().contains(region) && !theirs.containsKey(region + ".lost");
            if (!there) continue;
            state.keySet().removeIf(k -> k.startsWith(region + "."));
            marks.removeIf(m -> m.region().equals(region));
            // It arrives with its own wounds, but not with what was tied on it or how its last body took it.
            theirs.forEach((key, value) -> {
                if (key.startsWith(region + ".") && !List.of("at", "bleed", "tourniquet", "slack", "bandage", "tight", "numb", "iodine", "graft", "flaw", "foreign", "reject", "seam")
                        .contains(key.substring(region.length() + 1))) state.put(key, value);
            });
            Marks.of(piece).stream().filter(m -> m.region().equals(region)).forEach(marks::add);
            state.put(region + ".graft", 1f);
            if (!own) state.put(region + ".foreign", 1f);
            // A limb of the dead stays dead: it feels nothing, and it rots unless the serum keeps it back.
            if (undead) state.put(region + ".undead", 1f);
            if (outcome == Surgery.FLAW) state.put(region + ".flaw", FLAW);
            records.removeIf(g -> g.region.equals(region));
            records.add(new Graft(region, type, donor, owner, region.equals(root) ? seam : -1));
        }
        state.put(root + ".cut", 0.15f);
        state.put(root + ".seam", 0.3f);
        if (outcome == Surgery.INFECTED) state.merge(root + ".infection", 0.4f, (a, b) -> Math.min(0.9f, a + b));
        if (undead && !clean && player.getRandom().nextFloat() < ZOMBIE_RISK) {
            state.putIfAbsent("vital.zombie", 0.01f);
            state.merge(root + ".rot", 0.02f, Math::max);
        }
        set(body, records);
        if (marks.isEmpty()) body.removeData(Marks.MARKS);
        else body.setData(Marks.MARKS, marks);
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
        return how;
    }

    private static boolean hangsOn(Anatomy anatomy, String region, String root) {
        for (int i = anatomy.regions().indexOf(region); i >= 0; i = (int) anatomy.inner()[i]) if (anatomy.regions().get(i).equals(root)) return true;
        return false;
    }

    // --- Afterwards ---------------------------------------------------------

    static void suppress(LivingEntity body) {
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        state.put("vital.immune", 1f);
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
    }

    /** One round of healing and rejection, on the state that is about to be given back to the body. */
    static void live(LivingEntity body, Map<String, Float> state, float seconds) {
        float immune = state.getOrDefault("vital.immune", 0f);
        if (immune > 0) {
            // One dose is a day of the game, and germs have it a little easier.
            immune -= seconds / 1200;
            if (immune > 0) state.put("vital.immune", immune);
            else state.remove("vital.immune");
            state.replaceAll((k, v) -> k.endsWith(".infection") && v > 0 ? Math.min(1, v + 0.001f * seconds) : v);
        }
        var grafts = of(body);
        if (grafts.isEmpty()) return;
        boolean resting = body.isSleeping() || state.containsKey(Vitals.REST);
        boolean fed = state.getOrDefault("vital.protein", 0f) < 0.4f && state.getOrDefault("vital.carbs", 0f) < 0.4f;
        for (var graft : grafts) {
            String region = graft.region;
            if (state.containsKey(region + ".lost")) continue;
            float weak = state.getOrDefault(region + ".graft", 0f);
            if (weak > 0) put(state, region + ".graft", weak = Engine.graftWeak(weak, resting, fed, seconds));
            float loses = Math.max(state.getOrDefault(region + ".flaw", 0f), WEAK * weak);
            if (loses > 0) state.merge(region + ".muscle", loses, Math::max);
            // Running and hard work pull at a fresh seam.
            if (graft.from >= 0 && weak > 0.3f) {
                state.merge(region + ".cut", 0.05f, Math::max);
                state.merge(region + ".seam", 0.3f, Math::max);
            }
            if (state.containsKey(region + ".undead")) {
                state.put(region + ".numb", 1f);
                state.merge(region + ".rot", UNDEAD_ROTS * seconds, (a, b) -> Math.min(1, a + b));
            }
            float old = state.getOrDefault(region + ".reject", 0f), reject = old;
            boolean foreign = state.containsKey(region + ".foreign");
            if (foreign || old > 0) put(state, region + ".reject", reject = Engine.graftReject(old, foreign, immune > 0, seconds));
            if (reject <= 0) continue;
            if (old < 0.25f && reject >= 0.25f && graft.from >= 0) Journal.note(body, "note.rejecting", Injuries.name(region));
            state.merge("vital.pain", 0.5f * reject, Math::max);
            if (reject > 0.3f) state.merge("vital.fever", 0.6f * reject, Math::max);
            // Left alone the limb dies, and has to come off.
            if (reject > 0.75f) state.merge(region + ".wither", 0.001f * seconds, (a, b) -> Math.min(1, a + b));
        }
    }

    private static void put(Map<String, Float> state, String key, float value) {
        if (value > 0) state.put(key, value);
        else state.remove(key);
    }

    /** After a blow: of what is gone nobody's limb is left; a remaining part is still the donor's. */
    static void cut(LivingEntity body, Anatomy anatomy, Map<String, Float> before, Map<String, Float> after) {
        var grafts = of(body);
        if (grafts.isEmpty()) return;
        var left = new ArrayList<>(grafts);
        for (var graft : grafts) {
            String region = graft.region;
            if (!after.containsKey(region + ".lost")) continue;
            for (String key : new String[] {".graft", ".flaw", ".foreign", ".reject", ".undead"}) after.remove(region + key);
            if (after.getOrDefault(region + ".at", 0f) == 0) left.remove(graft);
        }
        if (left.size() != grafts.size()) set(body, left);
    }

    /** A piece takes along whose limb its parts were, so that it looks like theirs again. */
    static void keep(LivingEntity body, LivingEntity piece, java.util.Set<String> parts) {
        set(piece, of(body).stream().filter(g -> parts.contains(g.region)).toList());
    }

    static void keepAll(LivingEntity from, LivingEntity to) {
        set(to, of(from));
    }

    private Grafts() {}
}
