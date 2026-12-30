package io.github.realhumancraft;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A thing thrown by hand, in the air: the only holder of its item. It wounds what it meets by its shape and speed,
 * may stay in a body, a shield or wood (through {@link Wedged}), and otherwise ends as the item on the ground.
 */
public final class Thrown extends Entity {
    static final EntityType<Thrown> TYPE = EntityType.Builder.<Thrown>of(Thrown::new, MobCategory.MISC).sized(0.25f, 0.25f).clientTrackingRange(6).updateInterval(2).build("thrown");
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(Thrown.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Thrown.class, EntityDataSerializers.INT);
    /** Ticks after which whatever is still in the air falls as it is. */
    private static final int LONGEST = 600;

    private UUID owner;
    /** On the client, the thrower's id, so that the flight it draws does not start by meeting them. */
    private int by;
    private Vec3 origin = Vec3.ZERO;
    /** A creative throw: the thrower kept the item, so this one must never become one. */
    private boolean phantom;
    /** It has bounced off something and wounds no more. */
    private boolean spent;

    public Thrown(EntityType<? extends Thrown> type, Level level) {
        super(type, level);
    }

    static Thrown of(LivingEntity from, ItemStack item, Throws.Kind kind, Vec3 at, Vec3 velocity, boolean phantom) {
        var one = new Thrown(TYPE, from.level());
        one.owner = from.getUUID();
        one.origin = from.position();
        one.phantom = phantom;
        one.entityData.set(ITEM, item);
        one.entityData.set(KIND, kind.ordinal());
        one.setPos(at);
        one.setDeltaMovement(velocity);
        one.face(velocity);
        one.yRotO = one.getYRot();
        one.xRotO = one.getXRot();
        return one;
    }

    ItemStack item() {
        return entityData.get(ITEM);
    }

    Throws.Kind kind() {
        return Throws.Kind.values()[entityData.get(KIND)];
    }

    private void face(Vec3 v) {
        setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
        setXRot((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
    }

    private LivingEntity thrower() {
        if (level().isClientSide) return level().getEntity(by) instanceof LivingEntity l ? l : null;
        return owner != null && level() instanceof ServerLevel level && level.getEntity(owner) instanceof LivingEntity l ? l
                : owner != null ? level().getPlayerByUUID(owner) : null;
    }

    @Override
    public void tick() {
        super.tick();
        // Below the world there is no ground to lie on: it goes back to who threw it.
        if (isRemoved()) return;
        var v = getDeltaMovement();
        Vec3 from = position(), to = from.add(v);
        // The thrower is not in their own way.
        var met = Throws.meet(level(), from, to, this, thrower(), false);
        // What has bounced off meets nobody any more.
        if (met != null && met.who() != null && spent && !level().isClientSide) met = null;
        if (met == null) {
            setPos(to);
        } else if (level().isClientSide) {
            setPos(met.at());
            setDeltaMovement(Vec3.ZERO);
            return;
        } else if (met.who() instanceof LivingEntity body) {
            strike(body, met, v);
            if (isRemoved() || spent) return;
            setPos(to);
        } else {
            land(met, v);
            return;
        }
        setDeltaMovement(Throws.next(v, kind(), isInWater()));
        if (v.lengthSqr() > 0.01) face(v);
        if (!level().isClientSide && (tickCount > LONGEST || item().isEmpty())) end(position(), Vec3.ZERO);
    }

    private double fraction(Vec3 v) {
        return Math.min(1, v.length() / kind().speed);
    }

    private void strike(LivingEntity body, Throws.Met met, Vec3 v) {
        var thrower = thrower();
        var way = v.normalize();
        var kind = kind();
        double fast = fraction(v);
        boolean facing = Vec3.directionFromRotation(0, body.getYHeadRot()).dot(way.multiply(1, 0, 1).normalize()) < -0.35;
        boolean shield = facing && body.isBlocking() && body.getUseItem().getItem() instanceof ShieldItem;
        if (shield || facing && Fighting.parries(body)) {
            noise(met.at(), shield ? SoundEvents.SHIELD_BLOCK : SoundEvents.ANVIL_LAND);
            // A heavy edge stays in the shield; the rest glances off.
            if (shield && !phantom && kind == Throws.Kind.AXE && fast > 0.75) {
                Lodged.in(body, 0.12f, take());
                discard();
                return;
            }
            spent = true;
            setDeltaMovement(way.scale(-0.12).add(0, 0.15, 0));
            return;
        }
        var stack = item();
        float amount = kind.sharp() ? (float) damage(stack) : kind == Throws.Kind.BOTTLE ? 2.5f : 2;
        amount *= (float) (0.35 + 0.65 * fast);
        var wounds = switch (kind) {
            case KNIFE, SPEAR, TRIDENT -> Injuries.Kind.PIERCE;
            case AXE -> Injuries.Kind.CUT;
            default -> Injuries.Kind.BLUNT;
        };
        // Sharpness and the like count as they do for a blow.
        var source = damageSources().thrown(this, thrower);
        if (level() instanceof ServerLevel level) amount = net.minecraft.world.item.enchantment.EnchantmentHelper.modifyDamage(level, stack, body, source, amount);
        Fighting.landing = new Fighting.Landing(this, body, met.region(), wounds, met.at().subtract(way.scale(0.6)), way, 1, (float) (2 * fast - 1));
        Fighting.struck = null;
        body.invulnerableTime = 0;
        boolean hurt;
        try {
            hurt = body.hurt(source, amount);
        } finally {
            Fighting.landing = null;
        }
        var wound = Fighting.struck;
        noise(met.at(), kind.sharp() ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG);
        // A hit wears it as a blow does; one that breaks leaves nothing.
        if (hurt && !phantom && level() instanceof ServerLevel level) {
            net.minecraft.world.item.enchantment.EnchantmentHelper.doPostAttackEffectsWithItemSource(level, body, source, stack);
            stack.hurtAndBreak(1, level, thrower instanceof net.minecraft.server.level.ServerPlayer p ? p : null, item -> {});
            if (stack.isEmpty()) {
                noise(met.at(), SoundEvents.ITEM_BREAK);
                entityData.set(ITEM, ItemStack.EMPTY);
                discard();
                return;
            }
        }
        if (hurt && !phantom && wound != null && kind.sharp() && fast > 0.6 && wound.letIn() > 0.3f && !body.isRemoved()
                && Anatomy.of(body) != null && Vitals.get(body, wound.region() + ".lost") == 0) {
            Wedged.stick(body, take(), wound, (float) (0.08 + 0.14 * fast), false);
            discard();
        } else {
            end(met.at().subtract(way.scale(0.2)), way.scale(-0.05).add(0, 0.1, 0));
        }
    }

    private static double damage(ItemStack stack) {
        double[] sum = {1};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (what, modifier) -> {
            if (what.is(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) sum[0] += modifier.amount();
        });
        return sum[0];
    }

    private void land(Throws.Met met, Vec3 v) {
        BlockPos pos = met.block().getBlockPos();
        var state = level().getBlockState(pos);
        var way = v.normalize();
        noise(met.at(), kind() == Throws.Kind.BOTTLE ? SoundEvents.GLASS_HIT : state.getSoundType().getHitSound());
        if (!phantom && !spent && kind().sharp() && fraction(v) >= 0.5 && state.is(Wedged.CATCHES)) {
            Lodged.in(level(), pos, met.at(), way, (float) (0.08 + 0.12 * fraction(v)), take());
            discard();
            return;
        }
        end(met.at().subtract(way.scale(0.1)), Vec3.ZERO);
    }

    private ItemStack take() {
        var item = item();
        entityData.set(ITEM, ItemStack.EMPTY);
        return item;
    }

    private void noise(Vec3 at, SoundEvent sound) {
        level().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, 1, 0.9f);
        if (level() instanceof ServerLevel level) Undead.noise(level, at, 200);
    }

    /** Over: the item lies there, waiting for as long as it takes. */
    private void end(Vec3 at, Vec3 speed) {
        setPos(at);
        if (!phantom && !item().isEmpty()) {
            var drop = new net.minecraft.world.entity.item.ItemEntity(level(), at.x, at.y, at.z, item(), speed.x, speed.y, speed.z);
            drop.setUnlimitedLifetime();
            drop.setPickUpDelay(10);
            // Refused by someone else's mod: it stays held here, and falls another tick.
            if (!level().addFreshEntity(drop)) return;
        }
        take();
        discard();
    }

    @Override
    protected void onBelowWorld() {
        if (level().isClientSide) return;
        var thrower = thrower();
        if (!phantom && !item().isEmpty()) {
            if (thrower instanceof Player p && p.isAlive()) Wedged.give(p, take());
            else {
                end(origin.add(0, 0.5, 0), Vec3.ZERO);
                return;
            }
        }
        take();
        discard();
    }

    /** Removed for good by anything else, a command say: the item falls out. */
    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy() && !phantom && !item().isEmpty()) Wedged.fall(this, take(), 0.1);
        super.remove(reason);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket(net.minecraft.server.level.ServerEntity entity) {
        var thrower = thrower();
        return new ClientboundAddEntityPacket(this, entity, thrower == null ? 0 : thrower.getId());
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        by = packet.getData();
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY).define(KIND, 0);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (!item().isEmpty()) tag.put("item", item().save(registryAccess()));
        tag.putInt("kind", entityData.get(KIND));
        if (owner != null) tag.putUUID("owner", owner);
        tag.putBoolean("phantom", phantom);
        tag.putBoolean("spent", spent);
        tag.putDouble("ox", origin.x);
        tag.putDouble("oy", origin.y);
        tag.putDouble("oz", origin.z);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(ITEM, ItemStack.parseOptional(registryAccess(), tag.getCompound("item")));
        entityData.set(KIND, Math.floorMod(tag.getInt("kind"), Throws.Kind.values().length));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        phantom = tag.getBoolean("phantom");
        spent = tag.getBoolean("spent");
        origin = new Vec3(tag.getDouble("ox"), tag.getDouble("oy"), tag.getDouble("oz"));
    }
}
