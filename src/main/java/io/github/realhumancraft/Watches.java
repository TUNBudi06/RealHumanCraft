package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Watches on the wrists: wearing them, what breaks them, and what they warn of. {@link WatchView} shows them. */
record Watches(ItemStack left, ItemStack right) {
    /** What a watch can do; each kind also does what the ones before it do. */
    enum Kind { TIME, PULSE, SMART }

    private static final Codec<Watches> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("left").forGetter(Watches::left), ItemStack.OPTIONAL_CODEC.fieldOf("right").forGetter(Watches::right)).apply(i, Watches::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, Watches> TO_CLIENT =
            StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, Watches::left, ItemStack.OPTIONAL_STREAM_CODEC, Watches::right, Watches::new);
    static final AttachmentType<Watches> WORN = AttachmentType.builder(() -> new Watches(ItemStack.EMPTY, ItemStack.EMPTY)).serialize(Save.stored("watches", CODEC)).sync(Net.Traffic.WATCHES.counted(TO_CLIENT)).build();

    static final DataComponentType<Integer> STEPS = DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build();
    /** Which wrist a watch is meant for; only the slots of another mod need it. */
    private static final DataComponentType<Boolean> ON_RIGHT = DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build();
    static final SoundEvent BEEP = SoundEvent.createVariableRangeEvent(Injuries.id("watch_beep")), BUZZ = SoundEvent.createVariableRangeEvent(Injuries.id("watch_buzz"));

    /** Curios, if it is installed, brings slots of its own. Its interface is Minecraft's own item handler, so nothing of it is needed here. */
    private static final EntityCapability<IItemHandler, Void> CURIOS = ModList.get().isLoaded("curios")
            ? EntityCapability.createVoid(ResourceLocation.fromNamespaceAndPath("curios", "item_handler"), IItemHandler.class) : null;

    /** Metres per step, ticks between two looks at the wearer, and between two warnings. */
    private static final float STEP = 0.75f;
    private static final int EVERY = 10, WARN_AGAIN = 600;
    private static final Map<Player, Float> WALKED = new WeakHashMap<>();
    private static final Map<Player, Integer> WARNED = new WeakHashMap<>();

    static final class Watch extends Item {
        final Kind kind;

        Watch(Kind kind, int durability) {
            super(new Item.Properties().durability(durability));
            this.kind = kind;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            var side = player.isShiftKeyDown() ? player.getMainArm() : player.getMainArm().getOpposite();
            if (Vitals.armLost(player, side)) side = side.getOpposite();
            if (Vitals.armLost(player, side)) return InteractionResultHolder.pass(stack);
            if (player instanceof ServerPlayer p) {
                var before = on(p, side).copy();
                if (!put(p, side, stack.copy())) return InteractionResultHolder.fail(stack);
                changed(p, side, true);
                return InteractionResultHolder.consume(before);
            }
            return InteractionResultHolder.consume(stack);
        }

        @Override
        public boolean isValidRepairItem(ItemStack stack, ItemStack with) {
            return with.is(Items.IRON_INGOT);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".help", KeyPlan.keys()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("realhumancraft.watch.help", KeyPlan.keys()).withStyle(ChatFormatting.GRAY));
            if (broken(stack)) lines.add(Component.translatable("realhumancraft.watch.broken").withStyle(ChatFormatting.RED));
        }
    }

    /** The key to look at a watch. */
    record Look() implements CustomPacketPayload {
        static final Type<Look> TYPE = new Type<>(Injuries.id("look_at_watch"));
        static final StreamCodec<ByteBuf, Look> CODEC = StreamCodec.unit(new Look());

        @Override
        public Type<Look> type() {
            return TYPE;
        }
    }

    /** A click on a wrist in the inventory: what is under the pointer and what is worn change places. */
    record Swap(boolean right) implements CustomPacketPayload {
        static final Type<Swap> TYPE = new Type<>(Injuries.id("swap_watch"));
        static final StreamCodec<ByteBuf, Swap> CODEC = ByteBufCodecs.BOOL.map(Swap::new, Swap::right);

        @Override
        public Type<Swap> type() {
            return TYPE;
        }
    }

    static void register(RegisterEvent e) {
        e.register(Registries.DATA_COMPONENT_TYPE, Injuries.id("steps"), () -> STEPS);
        e.register(Registries.DATA_COMPONENT_TYPE, Injuries.id("right_wrist"), () -> ON_RIGHT);
        e.register(Registries.SOUND_EVENT, BEEP.getLocation(), () -> BEEP);
        e.register(Registries.SOUND_EVENT, BUZZ.getLocation(), () -> BUZZ);
    }

    /** True when the wrists have slots of their own in the inventory. */
    static boolean ownSlots() {
        return CURIOS == null;
    }

    private static int find(IItemHandler slots, HumanoidArm side) {
        for (int i = 0; i < slots.getSlots(); i++) {
            var stack = slots.getStackInSlot(i);
            if (stack.getItem() instanceof Watch && stack.getOrDefault(ON_RIGHT, false) == (side == HumanoidArm.RIGHT)) return i;
        }
        return -1;
    }

    /** The watch on one wrist, or an empty stack. Never change it: {@link #put} a copy. */
    static ItemStack on(LivingEntity body, HumanoidArm side) {
        if (CURIOS != null) {
            var slots = body.getCapability(CURIOS);
            int at = slots == null ? -1 : find(slots, side);
            return at < 0 ? ItemStack.EMPTY : slots.getStackInSlot(at);
        }
        return body.getExistingData(WORN).map(w -> side == HumanoidArm.LEFT ? w.left : w.right).orElse(ItemStack.EMPTY);
    }

    /** False if there is no room for it. */
    static boolean put(LivingEntity body, HumanoidArm side, ItemStack watch) {
        if (!watch.isEmpty()) watch.set(ON_RIGHT, side == HumanoidArm.RIGHT);
        if (CURIOS != null) {
            var slots = body.getCapability(CURIOS);
            if (slots == null) return false;
            int at = find(slots, side);
            if (at >= 0) slots.extractItem(at, 1, false);
            for (int i = 0; !watch.isEmpty() && i < slots.getSlots(); i++) if (slots.insertItem(i, watch, false).isEmpty()) return true;
            return watch.isEmpty();
        }
        var now = body.getData(WORN);
        now = side == HumanoidArm.LEFT ? new Watches(watch, now.right) : new Watches(now.left, watch);
        if (now.left.isEmpty() && now.right.isEmpty()) body.removeData(WORN);
        else body.setData(WORN, now);
        return true;
    }

    static boolean broken(ItemStack watch) {
        return watch.getDamageValue() >= watch.getMaxDamage();
    }

    static boolean works(ItemStack watch, Kind least) {
        return watch.getItem() instanceof Watch w && w.kind.compareTo(least) >= 0 && !broken(watch);
    }

    private static String name(HumanoidArm side) {
        return side.getSerializedName();
    }

    private static void changed(ServerPlayer player, HumanoidArm side, boolean on) {
        Vitals.react(player, "watch_" + name(side) + (on ? "_on" : "_off"));
        Actions.sound(player, SoundEvents.ARMOR_EQUIP_LEATHER.value());
    }

    static void swap(ServerPlayer player, HumanoidArm side) {
        var held = player.containerMenu.getCarried();
        if (CURIOS != null || player.containerMenu != player.inventoryMenu || !held.isEmpty() && !(held.getItem() instanceof Watch) || Vitals.armLost(player, side)) return;
        var before = on(player, side).copy();
        if (before.isEmpty() && held.isEmpty()) return;
        put(player, side, held.copy());
        player.containerMenu.setCarried(before);
        changed(player, side, !held.isEmpty());
    }

    static void look(ServerPlayer player) {
        if (Vitals.down(player) || Actions.busy(player)) return;
        // Usually worn on the hand that does less.
        for (var side : List.of(player.getMainArm().getOpposite(), player.getMainArm())) {
            if (on(player, side).isEmpty() || Vitals.armLost(player, side)) continue;
            Vitals.react(player, "watch_" + name(side) + "_look");
            return;
        }
        player.displayClientMessage(Component.translatable("realhumancraft.watch.none"), true);
    }

    /** Wears one watch; it stops for good at the end, but never disappears. */
    static void wear(LivingEntity body, HumanoidArm side, int by) {
        var watch = on(body, side);
        if (watch.isEmpty() || broken(watch) || by <= 0) return;
        watch = watch.copy();
        watch.setDamageValue(watch.getDamageValue() + by);
        put(body, side, watch);
        if (broken(watch)) Actions.sound(body, SoundEvents.GLASS_BREAK);
    }

    /** After a blow: a hit on the wrist, or no wrist any more. */
    static void afterHit(LivingEntity body, String region, float damage) {
        for (var side : HumanoidArm.values()) {
            if (region.equals(name(side) + "_forearm")) wear(body, side, Math.round(damage * 4));
            var watch = on(body, side);
            if (watch.isEmpty() || !Vitals.armLost(body, side)) continue;
            put(body, side, ItemStack.EMPTY);
            body.spawnAtLocation(watch.copy());
        }
    }

    static void onDrops(LivingDropsEvent e) {
        var body = e.getEntity();
        // Curios drops its own slots.
        if (CURIOS != null || !(body instanceof Player) || body.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        for (var side : HumanoidArm.values()) {
            var watch = on(body, side);
            if (!watch.isEmpty()) e.getDrops().add(new ItemEntity(body.level(), body.getX(), body.getY(), body.getZ(), watch.copy()));
        }
        if (body.hasData(WORN)) body.removeData(WORN);
    }

    static void onClone(Player from, Player to) {
        from.getExistingData(WORN).ifPresent(w -> to.setData(WORN, w));
    }

    static float oxygen(LivingEntity body) {
        return Math.max(50, 98 - 45 * Vitals.get(body, "vital.oxygen"));
    }

    static float temperature(LivingEntity body) {
        return 36.8f + 3.5f * Vitals.get(body, "vital.fever");
    }

    /** What a smartwatch warns of right now, or "". */
    static String danger(LivingEntity body) {
        float pulse = Vitals.get(body, "vital.pulse");
        return oxygen(body) < 90 ? "oxygen" : pulse > 130 ? "fast" : pulse > 0 && pulse < 45 ? "slow" : "";
    }

    static void tick(ServerPlayer player) {
        if (player.tickCount % EVERY != 0) return;
        for (var side : HumanoidArm.values()) {
            var watch = on(player, side);
            if (watch.isEmpty()) continue;
            // Only the cheap one leaks.
            if (player.isInWater() && ((Watch) watch.getItem()).kind == Kind.TIME && player.tickCount % 200 == 0) wear(player, side, 1);
            if (works(watch, Kind.PULSE)) count(player, side, watch);
            if (works(watch, Kind.SMART) && !danger(player).isEmpty() && Math.abs(player.tickCount - WARNED.getOrDefault(player, -WARN_AGAIN)) >= WARN_AGAIN) {
                WARNED.put(player, player.tickCount);
                Vitals.react(player, "watch_" + name(side) + "_buzz");
                Actions.sound(player, BUZZ);
                Actions.sound(player, BEEP);
            }
        }
    }

    private static void count(ServerPlayer player, HumanoidArm side, ItemStack watch) {
        var body = BodyBatch.SERVER.read(player);
        if (body == null || !player.onGround()) return;
        float walked = WALKED.merge(player, body.speed() * EVERY / 20 / STEP, Float::sum);
        // Sent only now and then.
        if (walked < 5) return;
        WALKED.put(player, 0f);
        watch = watch.copy();
        watch.set(STEPS, watch.getOrDefault(STEPS, 0) + (int) walked);
        put(player, side, watch);
    }
}
