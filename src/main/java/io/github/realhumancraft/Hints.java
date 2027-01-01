package io.github.realhumancraft;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.loading.FMLPaths;

/** The keys that do something right now, small at the edge of the screen. */
final class Hints {
    /** @param sneak pressed together with the sneak key; urgent ones never fade */
    record Row(KeyMapping key, boolean sneak, String label, boolean urgent, boolean sprint) {
        Row(KeyMapping key, boolean sneak, String label, boolean urgent) {
            this(key, sneak, label, urgent, false);
        }

        Component cap() {
            var own = key.getTranslatedKeyMessage();
            var options = Minecraft.getInstance().options;
            if (sprint) return options.keySprint.getTranslatedKeyMessage().copy().append(" + ").append(own);
            return sneak ? options.keyShift.getTranslatedKeyMessage().copy().append(" + ").append(own) : own;
        }

        Component text() {
            return Component.translatable("realhumancraft.hint." + label);
        }
    }

    /** One line of a file in assets/&lt;namespace&gt;/key_hints. */
    record ItemHint(List<String> items, String key, String label, String at, String block, String when, boolean sneak) {}

    static List<ItemHint> items = List.of();
    /** Rows shown at once. */
    static final int MOST = 7;
    private static List<Row> rows = List.of();
    /** A zombie has hold of you; only the server knows. */
    static boolean gripped;
    private static int ticks;

    // --- What to show --------------------------------------------------------

    static void tick(Minecraft mc) {
        played++;
        if (++ticks % 600 == 0) save();
        if (ticks % 4 == 0) RealHumanCraft.timed(Cost.HINTS, () -> rows = rows(mc));
    }

    static List<Row> shown() {
        return rows;
    }

    static List<Row> rows(Minecraft mc) {
        var player = mc.player;
        var mode = ClientConfig.HINTS.get();
        if (player == null || mode == ClientConfig.Hinting.OFF || player.isSpectator()) return List.of();
        List<Row> all = new ArrayList<>();
        // Keys already taken, so that only what a press really does is shown.
        Set<String> taken = new HashSet<>();
        var keys = mc.options;
        if (GrabWheel.open()) {
            // The wheel names its own choices; these are the keys that take or drop the one pointed at.
            add(all, taken, new Row(keys.keyAttack, false, "wheel_do", true));
            add(all, taken, new Row(keys.keyUse, false, "wheel_cancel", true));
        } else if (GhostView.floats()) {
            add(all, taken, new Row(keys.keyJump, false, "float_up", false));
            add(all, taken, new Row(keys.keyShift, false, "float_down", false));
        } else if (player.isAlive()) {
            if (gripped && !Vitals.down(player)) {
                add(all, taken, new Row(keys.keyShift, false, "break_free", true));
                add(all, taken, new Row(keys.keyAttack, false, "hit_it", true));
            }
            hands(mc, player, all, taken);
            if (Perch.kind(player) == Perch.HANG) {
                add(all, taken, new Row(keys.keyJump, false, "climb_up", true));
                add(all, taken, new Row(keys.keyShift, false, "drop_off", true));
                add(all, taken, new Row(keys.keyLeft, false, "shuffle", true));
                add(all, taken, new Row(keys.keyRight, false, "shuffle", true));
            } else if (player.isShiftKeyDown() && PerchView.canLower(player)) {
                add(all, taken, new Row(keys.keyJump, true, "hang_down", false));
            }
            var held = Carry.by(player);
            if (held != null) add(all, taken, new Row(keys.keyAttack, false, held.mode() == Carry.Mode.SHOULDER ? "throw" : "let_go", false));
            if (held != null) add(all, taken, new Row(Senses.CARRY, true, "let_go", false));
            if (Prone.flat(player)) {
                add(all, taken, new Row(keys.keyLeft, false, "roll_twice", false));
                add(all, taken, new Row(keys.keyRight, false, "roll_twice", false));
            }
            fight(player, all, taken);
            if (held != null && (OperatingTable.looked(player) != null || mc.crosshairPickEntity instanceof Stretcher)) add(all, taken, new Row(keys.keyUse, false, "lay_body", false));
            if (held == null && player.getMainHandItem().isEmpty() && mc.crosshairPickEntity instanceof Stretcher stretcher) {
                add(all, taken, new Row(keys.keyUse, false, stretcher.end(player) < 0 ? "take_end" : "drop_end", false));
            }
            if (player.getVehicle() instanceof Conveyance) add(all, taken, new Row(keys.keyShift, false, "get_off", false));
            else if (mc.crosshairPickEntity instanceof Wheelchair chair && held == null) {
                String label = chair.pushedBy(player) ? "stop_pushing" : chair.behind(player) && player.getMainHandItem().isEmpty() ? "push" : chair.getPassengers().isEmpty() ? "sit" : null;
                if (label != null) add(all, taken, new Row(keys.keyUse, false, label, false));
            }
            Set<Object> claimed = new HashSet<>();
            // The least urgent, so it goes after what the hands hold.
            Row watch = null;
            for (var a : Keys.ALL) {
                String hint = a.hint().apply(player);
                if (hint == null || !claimed.add(a.key().getKey()) || hint.isEmpty() || a.key().isUnbound()) continue;
                boolean urgent = a.name().startsWith("pull");
                var row = new Row(a.key(), (urgent || a.name().equals("frisk")) && player.isShiftKeyDown(), hint, urgent);
                if (hint.equals("watch")) watch = row;
                else add(all, taken, row);
                if (a.name().equals("pull") && !player.isShiftKeyDown()) add(all, taken, new Row(a.key(), true, "snap", true));
            }
            for (var hand : InteractionHand.values()) items(mc, hand, all, taken);
            if (watch != null) add(all, taken, watch);
            // What the body's own keys do, last: they fade once known.
            if (!Vitals.down(player) && !Vitals.out(player) && !player.isPassenger() && Perch.of(player) == null && !Prone.down(player)) {
                if (Vitals.get(player, Vitals.REST) == 0 && !Senses.LIE.isUnbound()) add(all, taken, new Row(Senses.LIE, false, "lie_down", false));
                if (!Senses.PRONE.isUnbound()) add(all, taken, new Row(Senses.PRONE, false, "go_prone", false));
            }
        }
        if (mode == ClientConfig.Hinting.NEW_ONLY) all.removeIf(r -> !r.urgent && faded(r.label));
        return List.copyOf(all.subList(0, Math.min(MOST, all.size())));
    }

    /** Throwing, holding, being held, wrestling and rope: what the hands are busy with comes first. */
    private static void hands(Minecraft mc, net.minecraft.client.player.LocalPlayer player, List<Row> all, Set<String> taken) {
        var keys = mc.options;
        if (HandsView.aiming()) {
            add(all, taken, new Row(keys.keyAttack, false, "throw_now", true));
            add(all, taken, new Row(keys.keyUse, false, "let_go_cancels", true));
        } else if (HandsView.wrestles(player)) {
            add(all, taken, new Row(keys.keyAttack, false, "punch", true));
            add(all, taken, new Row(keys.keyJump, false, Posture.move(player) == Posture.ASTRIDE ? "get_up" : "break_free", true));
            add(all, taken, new Row(keys.keyShift, false, "wriggle", true));
        } else if (HandsView.holds(player)) {
            add(all, taken, new Row(keys.keyAttack, false, Posture.move(player) == Posture.LOCK ? "choke" : "knee", true));
            add(all, taken, new Row(keys.keyUse, false, "throw_body", true));
            add(all, taken, new Row(keys.keyShift, false, "take_down", true));
            } else if (HandsView.gripped(player)) {
            add(all, taken, new Row(keys.keyAttack, false, "struggle_free", true));
            add(all, taken, new Row(keys.keyShift, false, "break_free", true));
        }
        if (mc.crosshairPickEntity instanceof LivingEntity target && !Vitals.down(player)) {
            var hand = player.getMainHandItem();
            boolean rope = hand.is(Grapple.TIES) || player.getOffhandItem().is(Grapple.TIES), cuffs = hand.is(Things.HANDCUFFS);
            int move = Posture.move(target);
            var posture = Posture.of(target);
            int how = posture == null ? 0 : posture.act();
            boolean tied = move == Posture.TIED && (how & Grapple.FIGHTS) == 0;
            if (tied && hand.is(Things.SACK) && (how & Grapple.HOOD) == 0) {
                add(all, taken, new Row(keys.keyUse, false, "hood", false));
            } else if (tied && hand.isEmpty()) {
                add(all, taken, new Row(keys.keyUse, false, "lead", false));
                if ((how & Grapple.HOOD) != 0) add(all, taken, new Row(keys.keyUse, true, "unhood", false));
                else if ((how & Grapple.CUFFS) == 0) add(all, taken, new Row(keys.keyUse, true, "untie", false));
                add(all, taken, new Row(Senses.CARRY, true, "frisk", false));
            } else if (tied && hand.is(Things.HANDCUFF_KEY) && (how & Grapple.CUFFS) != 0) {
                add(all, taken, new Row(keys.keyUse, false, "unlock", false));
            } else if (tied && (how & Grapple.CUFFS) == 0 && Grapple.cuts(hand)) {
                add(all, taken, new Row(keys.keyUse, true, "cut_rope", false));
            } else if (tied && rope && (how & Grapple.FEET) == 0) {
                add(all, taken, new Row(keys.keyUse, false, "tie_feet", false));
            } else if ((rope || cuffs) && move != Posture.TIED && Grapple.person(target) && (move == Posture.KNEEL || move == Posture.CLINCHED || move == Posture.LOCKED || Vitals.down(target))) {
                add(all, taken, new Row(keys.keyUse, false, cuffs ? "cuff" : "tie", false));
                add(all, taken, new Row(keys.keyUse, true, cuffs ? "cuff_front" : "tie_front", false));
            }
        }
        // Leading someone tied, by a fence: make them fast to it.
        if (player.getMainHandItem().isEmpty() && mc.hitResult instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK
                && player.level().getBlockState(block.getBlockPos()).getBlock() instanceof net.minecraft.world.level.block.FenceBlock
                && !player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(8), b -> Posture.move(b) == Posture.TIED && Posture.of(b).partner() == player.getId()).isEmpty()) {
            add(all, taken, new Row(keys.keyUse, true, "tie_to_post", false));
        }
        // A torch, lantern or campfire: put out or lit by hand.
        if (player.getMainHandItem().isEmpty() && mc.hitResult instanceof BlockHitResult lamp && lamp.getType() == HitResult.Type.BLOCK && Lamps.toggles(player.level().getBlockState(lamp.getBlockPos()))) {
            add(all, taken, new Row(keys.keyUse, true, Lamps.lit(player.level().getBlockState(lamp.getBlockPos())) ? "put_out" : "light", false));
        }
        if (!HandsView.aiming() && Throws.takes(player, mc.hitResult)) add(all, taken, new Row(keys.keyUse, false, "aim_throw", false));
    }

    /** A weapon or bare fists: the guard, and from behind it the parry. */
    private static void fight(net.minecraft.client.player.LocalPlayer player, List<Row> all, Set<String> taken) {
        if (!Fighting.enabled() || Vitals.down(player) || FightingView.GUARD.isUnbound() || HandsView.holds(player) || HandsView.wrestles(player)) return;
        var arm = Fighting.Arm.of(player.getMainHandItem());
        if (arm == Fighting.Arm.BOW || arm == Fighting.Arm.IMPROVISED) return;
        if (FightingView.GUARD.isDown()) add(all, taken, new Row(Minecraft.getInstance().options.keyAttack, false, "parry", false));
        else add(all, taken, new Row(FightingView.GUARD, false, "guard_or_dodge", false));
    }

    private static void add(List<Row> all, Set<String> taken, Row row) {
        if (taken.add(row.key.getName() + row.sneak + row.sprint)) all.add(row);
    }

    /** What the item in one hand does; the other hand only gets a use that the main hand leaves over. */
    private static void items(Minecraft mc, InteractionHand hand, List<Row> all, Set<String> taken) {
        var player = mc.player;
        var stack = player.getItemInHand(hand);
        boolean off = hand == InteractionHand.OFF_HAND, sneaking = player.isShiftKeyDown();
        if (Vitals.useless(player, hand) || off && stack.isEmpty()) return;
        var target = mc.crosshairPickEntity instanceof LivingEntity l ? l : null;
        var block = mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? player.level().getBlockState(b.getBlockPos()) : null;
        // Sneaking, the sneaking use of a key replaces the plain one.
        for (var h : sneaking ? items.stream().sorted(Comparator.comparing((ItemHint h) -> !h.sneak)).toList() : items) {
            var key = mapping(h.key);
            if (key == null || off && key != mc.options.keyUse || !matches(h, stack, player) || !fits(h, stack, player, target, block)) continue;
            add(all, taken, new Row(key, h.sneak, h.label, false));
            if (sneaking && h.sneak) taken.add(key.getName() + false);
        }
    }

    static KeyMapping mapping(String name) {
        for (var key : Minecraft.getInstance().options.keyMappings) if (key.getName().equals(name)) return key;
        return null;
    }

    private static boolean matches(ItemHint h, ItemStack stack, Player player) {
        return h.items.stream().anyMatch(name -> switch (name) {
            case "@block" -> stack.getItem() instanceof BlockItem;
            case "@drink" -> stack.getUseAnimation() == UseAnim.DRINK;
            // Nobody eats on a full stomach.
            case "@food" -> stack.get(DataComponents.FOOD) instanceof net.minecraft.world.food.FoodProperties food && player.canEat(food.canAlwaysEat());
            case "minecraft:air" -> stack.isEmpty();
            default -> name.startsWith("#") ? stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(name.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(name);
        });
    }

    private static boolean fits(ItemHint h, ItemStack stack, Player player, LivingEntity target, BlockState block) {
        var aimed = h.at.equals("entity") ? target : player;
        boolean at = switch (h.at) {
            case "" -> true;
            case "entity" -> target != null;
            case "no_entity" -> target == null;
            default -> false;
        };
        if (!at) return false;
        if (!h.block.isEmpty() && (block == null || !(h.block.startsWith("#") ? block.is(TagKey.create(Registries.BLOCK, ResourceLocation.parse(h.block.substring(1))))
                : BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString().equals(h.block)))) return false;
        // A treatment needs something to treat, and only the dead are past it.
        if (stack.getItem() instanceof Things.Treatment t && (!aimed.isAlive() && t.kind != Actions.Kind.SAW || Works.busy(player) || !Actions.treats(t.kind, aimed))) return false;
        return switch (h.when) {
            case "" -> true;
            case "block" -> block != null;
            case "fluid" -> !player.level().getFluidState(((BlockHitResult) player.pick(player.blockInteractionRange(), 0, true)).getBlockPos()).isEmpty();
            case "ammo" -> stack.getItem() instanceof ProjectileWeaponItem && !CrossbowItem.isCharged(stack) && (player.getAbilities().instabuild || !player.getProjectile(stack).isEmpty());
            case "charged" -> CrossbowItem.isCharged(stack);
            case "fishing" -> player.fishing != null;
            case "not_fishing" -> player.fishing == null;
            case "stuck" -> !Stuck.of(aimed).isEmpty();
            case "stuck_whole" -> Actions.next(aimed, ItemStack.EMPTY) != null;
            case "stuck_tip" -> Actions.next(aimed, stack) != null;
            case "transplant" -> Grafts.pair(Minecraft.getInstance().player, player.getMainHandItem() == stack ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND) != null;
            case "sterilize" -> player.getMainHandItem().is(Things.SEVERED) || player.getOffhandItem().is(Things.SEVERED);
            case "torn" -> Clothes.torn(player) != null;
            case "bloody" -> Clothes.bloody(player);
            case "body" -> aimed != player && Anatomy.of(aimed) != null && player.getOffhandItem().isEmpty();
            case "sneak_air" -> player.isShiftKeyDown() && player.getOffhandItem().isEmpty() && Minecraft.getInstance().hitResult.getType() == HitResult.Type.MISS;
            case "dead_player" -> aimed instanceof Player && !aimed.isAlive();
            case "piece" -> aimed != player && Pieces.is(aimed) && !aimed.isAlive();
            default -> false;
        };
    }

    // --- The files -----------------------------------------------------------

    static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), "key_hints");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            items = read(files);
        }
    }

    /** A file that is wrong is left out whole, the others still count. */
    static List<ItemHint> read(Map<ResourceLocation, JsonElement> files) {
        List<ItemHint> all = new ArrayList<>();
        new TreeMap<>(files).forEach((name, json) -> {
            try {
                all.addAll(parse(json));
            } catch (RuntimeException e) {
                RealHumanCraft.LOG.warn("Key hints in {} are left out: {}", name, e.getMessage());
            }
        });
        // Whole kinds such as any block come after items named one by one or by tag.
        all.sort(Comparator.comparing(h -> h.items.stream().allMatch(i -> i.startsWith("@"))));
        return all;
    }

    private static List<ItemHint> parse(JsonElement file) {
        List<ItemHint> all = new ArrayList<>();
        for (var element : GsonHelper.getAsJsonArray(GsonHelper.convertToJsonObject(file, "file"), "hints")) {
            var h = GsonHelper.convertToJsonObject(element, "hint");
            List<String> of = new ArrayList<>();
            for (var item : GsonHelper.getAsJsonArray(h, "items")) {
                String name = item.getAsString();
                // Throws on a name that could never match.
                if (!name.startsWith("@")) ResourceLocation.parse(name.startsWith("#") ? name.substring(1) : name);
                of.add(name);
            }
            String block = GsonHelper.getAsString(h, "block", "");
            if (!block.isEmpty()) ResourceLocation.parse(block.startsWith("#") ? block.substring(1) : block);
            all.add(new ItemHint(of, GsonHelper.getAsString(h, "key"), GsonHelper.getAsString(h, "label"), GsonHelper.getAsString(h, "at", ""),
                    block, GsonHelper.getAsString(h, "when", ""), GsonHelper.getAsBoolean(h, "sneak", false)));
        }
        return all;
    }

    // --- Fading once known ---------------------------------------------------

    /** Uses after which a hint fades, and ticks of play without use after which it returns. */
    private static final int KNOWN = 8, FORGOTTEN = 72000;
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("realhumancraft-keyhints.json");
    /** Times used and when last, in ticks of play. */
    static final Map<String, long[]> USED = new HashMap<>();
    private static final Map<String, Long> AT = new HashMap<>();
    static long played;
    private static boolean changed, loaded;

    static void used(String label) {
        load();
        // A held button is one use.
        long now = Util.getMillis();
        if (now - AT.getOrDefault(label, -2000L) < 2000) return;
        AT.put(label, now);
        var u = USED.computeIfAbsent(label, k -> new long[2]);
        if (played - u[1] >= FORGOTTEN) u[0] = 0;
        u[0]++;
        u[1] = played;
        changed = true;
    }

    static boolean faded(String label) {
        load();
        var u = USED.get(label);
        return u != null && u[0] >= KNOWN && played - u[1] < FORGOTTEN;
    }

    /** A click of a vanilla key that a shown hint names. */
    static void pressed(KeyMapping key) {
        var player = Minecraft.getInstance().player;
        for (var r : rows) if (r.key == key && r.sneak == player.isShiftKeyDown() && !r.urgent) used(r.label);
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (!Files.exists(FILE)) return;
            var file = new Gson().fromJson(Files.readString(FILE), JsonObject.class);
            played += file.get("played").getAsLong();
            for (var e : file.getAsJsonObject("used").entrySet()) {
                var a = e.getValue().getAsJsonArray();
                USED.put(e.getKey(), new long[] {a.get(0).getAsLong(), a.get(1).getAsLong()});
            }
        } catch (IOException | RuntimeException e) {
            RealHumanCraft.LOG.warn("Key hints start over, {} can't be read: {}", FILE, e.toString());
        }
    }

    static void save() {
        if (!changed) return;
        var file = new JsonObject();
        file.addProperty("played", played);
        var used = new JsonObject();
        var gson = new Gson();
        USED.forEach((label, u) -> used.add(label, gson.toJsonTree(u)));
        file.add("used", used);
        try {
            // Beside it first, so a crash leaves the old one.
            var next = FILE.resolveSibling(FILE.getFileName() + ".new");
            Files.writeString(next, gson.toJson(file));
            Files.move(next, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            changed = false;
        } catch (IOException e) {
            RealHumanCraft.LOG.warn("Could not save the key hints", e);
        }
    }

    static void clear() {
        gripped = false;
        rows = List.of();
        save();
    }

    // --- Drawing -------------------------------------------------------------

    private static final int HIGH = 13;
    /** How far in each row is, also of those on their way out. */
    private static final Map<Row, Float> SEEN = new HashMap<>();
    private static final List<Row> ORDER = new ArrayList<>();
    private static long drawn;
    /** Rows drawn in the last picture; the self-test reads it. */
    static int linesDrawn;

    static void draw(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        linesDrawn = 0;
        long now = Util.getMillis();
        float step = Math.min(1, (now - drawn) / 150f);
        drawn = now;
        if (mc.player == null || mc.screen != null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.player.isSpectator()
                || ClientConfig.HINTS.get() == ClientConfig.Hinting.OFF) {
            SEEN.clear();
            ORDER.clear();
            return;
        }
        // New rows go where they belong, leaving ones stay where they are until gone.
        for (int i = 0; i < rows.size(); i++) if (!ORDER.contains(rows.get(i))) ORDER.add(Math.min(i, ORDER.size()), rows.get(i));
        ORDER.removeIf(r -> {
            float a = SEEN.getOrDefault(r, 0f) + (rows.contains(r) ? step : -step);
            SEEN.put(r, Math.min(1, a));
            if (a > 0) return false;
            SEEN.remove(r);
            return true;
        });
        if (ORDER.isEmpty()) return;
        int caps = 0, texts = 0;
        float tall = 0;
        for (var r : ORDER) {
            caps = Math.max(caps, mc.font.width(r.cap()) + 6);
            texts = Math.max(texts, mc.font.width(r.text()));
            tall += HIGH * SEEN.get(r);
        }
        // 100 percent is 0.7 of the size of Minecraft's own text: larger, the hints took too much of the picture.
        float scale = ClientConfig.HINT_SIZE.get() / 100f * 0.7f;
        var corner = ClientConfig.HINT_PLACE.get();
        int width = caps + texts + 10, wide = (int) (g.guiWidth() / scale), high = (int) (g.guiHeight() / scale);
        int x = corner.left ? 4 : wide - width - 4;
        // Above the hotbar with its hearts and bubbles, a raised watch and the subtitles; under the effects.
        int above = (WatchView.shown ? 92 : 52) + (mc.options.showSubtitles().get() && !corner.left ? 40 : 0);
        float y = corner.top ? (!corner.left && !mc.player.getActiveEffects().isEmpty() ? 56 : 4) / scale : high - above / scale - tall;
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1);
        for (var r : ORDER) {
            float a = SEEN.get(r);
            if (a > 0.05f) {
                int top = Math.round(y);
                // No words until the row has nearly its full height, or they would lie over those of the next.
                float clear = (a - 0.7f) / 0.3f;
                int alpha = (int) (clear * 255) << 24;
                g.fill(x, top, x + width, top + Math.round(HIGH * a), (int) (a * 0x70) << 24);
                y += HIGH * a;
                // The font takes nearly clear for solid.
                if (clear < 0.05f) continue;
                g.fill(x + 2, top + 1, x + 2 + caps, top + 12, (int) (clear * 0x40) << 24 | 0xFFFFFF);
                var cap = r.cap();
                g.drawString(mc.font, cap, x + 2 + (caps - mc.font.width(cap)) / 2, top + 3, alpha | 0xFFFFFF);
                g.drawString(mc.font, r.text(), x + caps + 6, top + 3, alpha | (r.urgent ? 0xFFD870 : 0xE0E0E0));
                linesDrawn++;
            } else y += HIGH * a;
        }
        g.pose().popPose();
    }

    private Hints() {}
}
