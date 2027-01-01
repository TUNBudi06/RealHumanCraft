package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Medical bags. What is in one is kept in the item itself and written there with every change. One can be worn on the back,
 * and a tool taken out of the worn one goes back after it has been used.
 */
final class Bags {
    static final TagKey<Item> MEDICAL = TagKey.create(Registries.ITEM, Injuries.id("medical"));

    static final Item CLOTH = new Bag(1), LEATHER = new Bag(2), PARAMEDIC = new Bag(3);

    /** What is on the back; empty for nothing. */
    static final AttachmentType<ItemStack> BACK = AttachmentType.builder(() -> ItemStack.EMPTY).serialize(Save.stored("back", ItemStack.CODEC))
            .sync(Net.Traffic.WATCHES.counted(ItemStack.OPTIONAL_STREAM_CODEC)).build();

    static final class Bag extends Item {
        /** Rows of nine. */
        final int rows;

        Bag(int rows) {
            super(new Item.Properties().stacksTo(1));
            this.rows = rows;
        }

        /** A click opens it; with the sneak key it goes on the back, and what was there into the hand. */
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.isShiftKeyDown()) {
                var before = worn(player).copy();
                if (player instanceof ServerPlayer p) wear(p, stack.copy());
                return InteractionResultHolder.sidedSuccess(before, level.isClientSide);
            }
            if (player instanceof ServerPlayer p) open(p, () -> p.getItemInHand(hand), false);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public boolean canFitInsideContainerItems() {
            return false;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".help", KeyPlan.keys()).withStyle(ChatFormatting.GRAY));
            long full = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyStream().count();
            lines.add(Component.translatable("realhumancraft.bag.holds", full, rows * 9).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The items of one bag, as long as it stays where it was opened. */
    private static final class Contents extends SimpleContainer {
        final ItemStack bag;
        private final java.util.function.Supplier<ItemStack> where;

        Contents(java.util.function.Supplier<ItemStack> where) {
            super(((Bag) where.get().getItem()).rows * 9);
            this.where = where;
            bag = where.get();
            bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(getItems());
        }

        @Override
        public void setChanged() {
            super.setChanged();
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(getItems()));
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.is(MEDICAL);
        }

        @Override
        public boolean stillValid(Player player) {
            return player.isAlive() && where.get() == bag;
        }
    }

    /** Minecraft's own chest screen, with slots for medical things only. */
    static final class Menu extends ChestMenu {
        private final Contents contents;
        /** A click with the use button takes into the hand, which closes it. */
        private final boolean takes;
        private boolean done;

        private Menu(int id, Inventory inventory, Contents contents, boolean takes) {
            super(List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3).get(contents.getContainerSize() / 9 - 1), id, inventory, contents, contents.getContainerSize() / 9);
            this.contents = contents;
            this.takes = takes;
            for (int i = 0; i < contents.getContainerSize(); i++) {
                var old = slots.get(i);
                var slot = new Slot(contents, i, old.x, old.y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return stack.is(MEDICAL);
                    }
                };
                slot.index = i;
                slots.set(i, slot);
            }
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            // The open bag itself stays where it is.
            if (done || slot >= 0 && slot < slots.size() && slots.get(slot).getItem() == contents.bag
                    || type == ClickType.SWAP && (button == 40 ? player.getOffhandItem() : player.getInventory().getItem(button)) == contents.bag) return;
            if (takes && type == ClickType.PICKUP && button == 1 && slot >= 0 && slot < contents.getContainerSize() && player instanceof ServerPlayer p && take(p, slot)) {
                // Closed a tick later: Minecraft is still in the middle of this click.
                done = true;
                return;
            }
            super.clicked(slot, button, type, player);
        }

        private boolean take(ServerPlayer player, int slot) {
            if (!player.getMainHandItem().isEmpty() || contents.getItem(slot).isEmpty()) return false;
            var one = contents.removeItemNoUpdate(slot);
            contents.setChanged();
            player.setItemInHand(InteractionHand.MAIN_HAND, one);
            BORROWED.put(player, new Borrowed(contents.bag, one, player.getInventory().selected));
            return true;
        }
    }

    /** Something taken from the worn bag, to go back once it has been used. */
    private static final class Borrowed {
        final ItemStack bag, taken;
        final int slot;
        boolean used;

        Borrowed(ItemStack bag, ItemStack taken, int slot) {
            this.bag = bag;
            this.taken = taken;
            this.slot = slot;
        }
    }

    private static final Map<ServerPlayer, Borrowed> BORROWED = new java.util.WeakHashMap<>();

    /** The key that opens the worn bag. */
    record Open() implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(Injuries.id("open_bag"));
        static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.unit(new Open());

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /** A click on the back in the inventory: what is under the pointer and what is worn change places. */
    record Swap() implements CustomPacketPayload {
        static final Type<Swap> TYPE = new Type<>(Injuries.id("swap_bag"));
        static final StreamCodec<ByteBuf, Swap> CODEC = StreamCodec.unit(new Swap());

        @Override
        public Type<Swap> type() {
            return TYPE;
        }
    }

    static ItemStack worn(LivingEntity body) {
        return body.getExistingData(BACK).orElse(ItemStack.EMPTY);
    }

    static void wear(ServerPlayer player, ItemStack bag) {
        if (bag.isEmpty()) player.removeData(BACK);
        else player.setData(BACK, bag);
        Actions.sound(player, SoundEvents.ARMOR_EQUIP_LEATHER.value());
    }

    static boolean open(ServerPlayer player, java.util.function.Supplier<ItemStack> where, boolean takes) {
        if (!(where.get().getItem() instanceof Bag) || Vitals.down(player) || Vitals.out(player) || Actions.busy(player)) return false;
        var name = where.get().getHoverName();
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> menu(id, player, where, takes), name));
        Actions.sound(player, SoundEvents.ARMOR_EQUIP_LEATHER.value());
        return true;
    }

    static Menu menu(int id, Player player, java.util.function.Supplier<ItemStack> where, boolean takes) {
        return new Menu(id, player.getInventory(), new Contents(where), takes);
    }

    /** The worn bag, to take something out of it. */
    static boolean openWorn(ServerPlayer player) {
        return player.getMainHandItem().isEmpty() && open(player, () -> worn(player), true);
    }

    static void swap(ServerPlayer player) {
        var held = player.containerMenu.getCarried();
        if (player.containerMenu != player.inventoryMenu || !held.isEmpty() && !(held.getItem() instanceof Bag)) return;
        var before = worn(player).copy();
        if (before.isEmpty() && held.isEmpty()) return;
        wear(player, held.copy());
        player.containerMenu.setCarried(before);
    }

    static void tick(ServerPlayer player) {
        if (player.containerMenu instanceof Menu menu) {
            if (menu.done) player.closeContainer();
            return;
        }
        var b = BORROWED.get(player);
        if (b == null) return;
        // Moved, used up or the bag gone: it is no longer the bag's.
        if (b.taken.isEmpty() || player.getInventory().getItem(b.slot) != b.taken || worn(player) != b.bag) {
            BORROWED.remove(player);
        } else if (Actions.busy(player)) b.used = true;
        else if (b.used) {
            var contents = new Contents(() -> b.bag);
            var left = contents.addItem(b.taken.copy());
            player.getInventory().setItem(b.slot, left);
            BORROWED.remove(player);
        }
    }

    static void clear() {
        BORROWED.clear();
    }

    static void onDrops(LivingDropsEvent e) {
        var body = e.getEntity();
        if (!(body instanceof Player) || body.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY) || worn(body).isEmpty()) return;
        e.getDrops().add(new ItemEntity(body.level(), body.getX(), body.getY(), body.getZ(), worn(body).copy()));
        body.removeData(BACK);
    }

    static void onClone(Player from, Player to) {
        from.getExistingData(BACK).ifPresent(bag -> to.setData(BACK, bag));
    }

    private Bags() {}
}
