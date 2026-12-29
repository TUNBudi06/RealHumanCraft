package io.github.realhumancraft;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A weapon that stays in wood or in someone's shield, and the only holder of its item. Whatever removes it for good,
 * from a broken block to a command, the item falls out where it was.
 */
public final class Lodged extends Entity {
    static final EntityType<Lodged> TYPE = EntityType.Builder.<Lodged>of(Lodged::new, MobCategory.MISC).sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(5).build("lodged");
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(Lodged.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> DEPTH = SynchedEntityData.defineId(Lodged.class, EntityDataSerializers.FLOAT);
    /** The entity id of whose shield it is in, or -1 for a block. */
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(Lodged.class, EntityDataSerializers.INT);
    /** How far the middle of this is from where the blade went in, back along the way. */
    static final double OUT = 0.45;
    /** Ticks the one whose shield it is may take to be back after a load. */
    private static final int FINDS = 40;

    private BlockPos block;
    private BlockState state;
    private UUID holder;
    private int lost;

    public Lodged(EntityType<? extends Lodged> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    /** In a block, the blade having gone in at {@code at} towards {@code way}. */
    static Lodged in(Level level, BlockPos block, Vec3 at, Vec3 way, float depth, ItemStack item) {
        var one = of(level, at.subtract(way.scale(OUT)), way, depth, item);
        one.block = block.immutable();
        one.state = level.getBlockState(block);
        level.addFreshEntity(one);
        return one;
    }

    /** In the shield someone holds. */
    static Lodged in(LivingEntity body, float depth, ItemStack item) {
        var one = of(body.level(), body.position(), Vec3.ZERO, depth, item);
        one.holder = body.getUUID();
        one.entityData.set(HOLDER, body.getId());
        one.follow(body);
        body.level().addFreshEntity(one);
        return one;
    }

    private static Lodged of(Level level, Vec3 middle, Vec3 way, float depth, ItemStack item) {
        var one = new Lodged(TYPE, level);
        one.setPos(middle.x, middle.y - 0.2, middle.z);
        one.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        one.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        one.entityData.set(DEPTH, depth);
        one.entityData.set(ITEM, item);
        return one;
    }

    ItemStack item() {
        return entityData.get(ITEM);
    }

    float depth() {
        return entityData.get(DEPTH);
    }

    boolean onShield() {
        return entityData.get(HOLDER) >= 0;
    }

    /** Pulled out: the item is the caller's now, and this is gone. */
    /** It gives a little with a heave, and stays that loose. */
    void give() {
        entityData.set(DEPTH, depth() * 0.85f);
    }

    ItemStack take() {
        var item = item();
        entityData.set(ITEM, ItemStack.EMPTY);
        discard();
        return item;
    }

    private static boolean shields(LivingEntity body) {
        return body.getMainHandItem().getItem() instanceof ShieldItem || body.getOffhandItem().getItem() instanceof ShieldItem;
    }

    private void follow(LivingEntity body) {
        boolean left = body.getOffhandItem().getItem() instanceof ShieldItem == (body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
        var ahead = Vec3.directionFromRotation(0, body.yBodyRot);
        var side = new Vec3(ahead.z, 0, -ahead.x).scale(left ? 0.3 : -0.3);
        var at = body.position().add(side).add(ahead.scale((body.isBlocking() ? 0.5 : 0.15) + OUT)).add(0, body.getBbHeight() * 0.6, 0);
        setPos(at.x, at.y - 0.2, at.z);
        setYRot(body.yBodyRot + 180);
        setXRot(0);
    }

    @Override
    public void tick() {
        if (entityData.get(HOLDER) >= 0 && level().getEntity(entityData.get(HOLDER)) instanceof LivingEntity body && body.isAlive()) {
            if (!level().isClientSide && !shields(body)) discard();
            else follow(body);
            lost = 0;
            return;
        }
        if (!(level() instanceof ServerLevel level)) return;
        if (holder != null) {
            // Found again by who it is, after a load.
            if (level.getEntity(holder) instanceof LivingEntity body && body.isAlive()) entityData.set(HOLDER, body.getId());
            else if (++lost > FINDS || level.getEntity(holder) != null) discard();
        } else if (block == null || level.isLoaded(block) && level.getBlockState(block) != state) {
            // Broken, replaced, or opened: nothing holds it any more.
            discard();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy() && !item().isEmpty()) {
            Wedged.fall(this, item(), 0.1);
            entityData.set(ITEM, ItemStack.EMPTY);
        }
        super.remove(reason);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY).define(DEPTH, 0f).define(HOLDER, -1);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (!item().isEmpty()) tag.put("item", item().save(registryAccess()));
        tag.putFloat("depth", depth());
        if (holder != null) tag.putUUID("holder", holder);
        if (block != null) {
            tag.put("block", NbtUtils.writeBlockPos(block));
            tag.put("state", NbtUtils.writeBlockState(state));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(ITEM, ItemStack.parseOptional(registryAccess(), tag.getCompound("item")));
        entityData.set(DEPTH, tag.getFloat("depth"));
        holder = tag.hasUUID("holder") ? tag.getUUID("holder") : null;
        block = NbtUtils.readBlockPos(tag, "block").orElse(null);
        if (block != null) state = NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag.getCompound("state"));
    }
}
