package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The lights that dazzle zombies: a UV lamp on batteries, and blue fire (soul torches, lanterns, campfires), held or
 * set down. Here only what shines where, as zombie.rs takes it: whether a zombie is lit, and what it does then, is
 * Rust's.
 */
final class UvLight {
    /** Seconds of light in one battery, the lamp's half cone in degrees, its reach, and how strong it is. */
    static final int BATTERY_SECONDS = 2400;
    static final float CONE = 25, REACH = 16, STRENGTH = 1.2f;
    /** A fall from this high may break the lamp in the hands, at this chance. */
    static final float BREAKS_FROM = 5, BREAKS = 0.25f;
    /** Ticks a zombie's look round for blue fire is kept, and how far it looks. */
    private static final int LOOKS_EVERY = 20, LOOKS = 6;
    /** Floats of one light in zombie.rs (LIGHT), and lights per zombie (LIGHTS). */
    static final int LIGHT = 10, LIGHTS = 4;

    /** Right click turns it on and off; with a battery in the other hand, the battery goes in. */
    static final class Lamp extends Things.Thing {
        Lamp() {
            super(new Item.Properties().durability(BATTERY_SECONDS));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            var other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!level.isClientSide) {
                if (other.is(BATTERY) && stack.getDamageValue() > 0) {
                    if (!player.getAbilities().instabuild) other.shrink(1);
                    stack.setDamageValue(0);
                    level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
                } else {
                    set(stack, !on(stack) && stack.getDamageValue() < stack.getMaxDamage());
                    level.playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.4f, on(stack) ? 1.6f : 1.2f);
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        /** The battery runs down while it shines in a hand; put away, it goes off. */
        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            if (level.isClientSide || !on(stack) || !(entity instanceof LivingEntity holder)) return;
            boolean held = holder.getMainHandItem() == stack || holder.getOffhandItem() == stack;
            if (!held) {
                set(stack, false);
                return;
            }
            if (holder.tickCount % 20 == 0 && !(holder instanceof Player p && p.getAbilities().instabuild)) {
                stack.setDamageValue(Math.min(stack.getMaxDamage(), stack.getDamageValue() + 1));
                if (stack.getDamageValue() >= stack.getMaxDamage()) {
                    set(stack, false);
                    level.playSound(null, holder.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.3f, 0.8f);
                }
            }
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return on(stack);
        }

        @Override
        public boolean isValidRepairItem(ItemStack stack, ItemStack with) {
            return false;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            int left = 100 * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
            lines.add(Component.translatable("realhumancraft.uv.battery", left).withStyle(left > 15 ? ChatFormatting.GRAY : ChatFormatting.RED));
            if (on(stack)) lines.add(Component.translatable("realhumancraft.uv.on").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    static final Item LAMP = new Lamp();
    static final Item BATTERY = new Things.Thing(new Item.Properties().stacksTo(16));

    static boolean on(ItemStack stack) {
        return stack.is(LAMP) && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean("on");
    }

    static void set(ItemStack stack, boolean on) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean("on", on));
    }

    /** Whether someone holds a lamp that shines. */
    static boolean shines(LivingEntity body) {
        return on(body.getMainHandItem()) || on(body.getOffhandItem());
    }

    /** A hard fall may break the lamp in the hands. */
    static void fell(LivingEntity body, float distance) {
        if (distance < BREAKS_FROM || body.level().isClientSide) return;
        for (var hand : InteractionHand.values()) {
            var stack = body.getItemInHand(hand);
            if (stack.is(LAMP) && body.getRandom().nextFloat() < BREAKS) {
                stack.shrink(1);
                body.level().playSound(null, body.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.8f, 1.3f);
            }
        }
    }

    // --- What shines where ----------------------------------------------------

    /** One light as zombie.rs reads it, without the clear view that each zombie adds. */
    record Shine(Vec3 at, Vec3 way, float cos, float reach, float strength) {}

    /** The lamps and blue fire in hands among these people. */
    static List<Shine> held(List<? extends LivingEntity> people) {
        List<Shine> all = new ArrayList<>();
        for (var p : people) {
            if (shines(p)) all.add(new Shine(p.getEyePosition(), p.getLookAngle(), (float) Math.cos(Math.toRadians(CONE)), REACH, STRENGTH));
            for (var stack : List.of(p.getMainHandItem(), p.getOffhandItem())) {
                var fire = fire(stack);
                if (fire != null) all.add(new Shine(p.getEyePosition().add(0, -0.5, 0), Vec3.ZERO, 0, fire[0] - 1, fire[1] * 0.9f));
            }
        }
        return all;
    }

    /** Reach and strength of blue fire in a hand, or null. */
    private static float[] fire(ItemStack stack) {
        if (stack.is(Items.SOUL_TORCH)) return new float[] {5, 0.8f};
        if (stack.is(Items.SOUL_LANTERN)) return new float[] {6, 0.85f};
        return null;
    }

    /** Reach and strength of blue fire set down, or null. */
    private static float[] fire(BlockState state) {
        if (state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)) return new float[] {5, 0.8f};
        if (state.is(Blocks.SOUL_LANTERN)) return new float[] {6, 0.85f};
        if (state.is(Blocks.SOUL_CAMPFIRE) && state.getValue(CampfireBlock.LIT)) return new float[] {6, 0.85f};
        if (state.is(Blocks.SOUL_FIRE)) return new float[] {4, 0.7f};
        return null;
    }

    private record Looked(List<Shine> found, long until) {}

    private static final Map<LivingEntity, Looked> SET_DOWN = new WeakHashMap<>();

    static void clear() {
        SET_DOWN.clear();
    }

    /** Blue fire set down around a zombie, looked for now and then. */
    private static List<Shine> setDown(ServerLevel level, LivingEntity z, long now) {
        var known = SET_DOWN.get(z);
        if (known != null && now < known.until) return known.found;
        List<Shine> found = new ArrayList<>();
        var middle = z.blockPosition();
        for (var pos : BlockPos.betweenClosed(middle.offset(-LOOKS, -2, -LOOKS), middle.offset(LOOKS, 3, LOOKS))) {
            var fire = fire(level.getBlockState(pos));
            if (fire != null) found.add(new Shine(Vec3.atCenterOf(pos), Vec3.ZERO, 0, fire[0], fire[1]));
        }
        SET_DOWN.put(z, new Looked(found, now + LOOKS_EVERY));
        return found;
    }

    /**
     * The lights nearest a zombie that reach it, LIGHTS of them, as floats for zombie.rs: each with 1 if nothing stands
     * between it and the eyes.
     */
    static void near(ServerLevel level, LivingEntity z, List<Shine> held, long now, java.nio.FloatBuffer f) {
        var eye = z.position().add(0, 1.6, 0);
        List<Shine> all = new ArrayList<>(setDown(level, z, now));
        all.addAll(held);
        all.removeIf(s -> s.at.distanceToSqr(eye) > s.reach * s.reach);
        all.sort(Comparator.comparingDouble(s -> s.at.distanceToSqr(eye)));
        for (int i = 0; i < LIGHTS; i++) {
            if (i >= all.size()) {
                for (int k = 0; k < LIGHT; k++) f.put(0);
                continue;
            }
            var s = all.get(i);
            f.put((float) s.at.x).put((float) s.at.y).put((float) s.at.z).put((float) s.way.x).put((float) s.way.y).put((float) s.way.z)
                    .put(s.cos).put(s.reach).put(s.strength).put(clear(level, s.at, eye) ? 1 : 0);
        }
    }

    /** Whether nothing solid stands between a light and the eyes. A flame set down is looked from a step towards them. */
    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        var start = from.add(to.subtract(from).normalize().scale(0.6));
        var hit = level.clip(new ClipContext(start, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS;
    }

    private UvLight() {}
}
