package io.github.realhumancraft;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What moves a body that does not walk, the wheelchair and the stretcher: set down from an item, taken by hands, broken back into it. */
abstract class Conveyance extends VehicleEntity {
    private static final float HIGH = 0.5625f;
    /** Ticks a step up slows. */
    private static final int CLIMBS = 8;

    /** Who has hands on which, on each side. */
    private static final Map<LivingEntity, Conveyance> SERVER = new WeakHashMap<>(), CLIENT = new WeakHashMap<>();

    int climbing, lerps;
    private double lerpX, lerpY, lerpZ, lerpYaw;

    Conveyance(EntityType<?> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    /** Sets one down where it is used. */
    static final class Placer extends Things.Thing {
        private final Function<Level, ? extends Conveyance> make;

        Placer(Function<Level, ? extends Conveyance> make) {
            super(new Item.Properties().stacksTo(1));
            this.make = make;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            var level = context.getLevel();
            var at = Vec3.atBottomCenterOf(context.getClickedPos().relative(context.getClickedFace()));
            var thing = make.apply(level);
            thing.moveTo(at.x, at.y, at.z, context.getPlayer() == null ? 0 : context.getPlayer().getYRot(), 0);
            if (!level.noCollision(thing, thing.getBoundingBox())) return InteractionResult.FAIL;
            if (!level.isClientSide) {
                level.addFreshEntity(thing);
                context.getItemInHand().consume(1, context.getPlayer());
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /** What someone carries is put into or onto it. */
    abstract boolean put(ServerPlayer carrier);

    /** What someone has their hands on, or null. */
    static Conveyance of(LivingEntity holder) {
        var held = (holder.level().isClientSide ? CLIENT : SERVER).get(holder);
        return held != null && !held.isRemoved() && held.holds(holder) ? held : null;
    }

    static void held(LivingEntity holder, Conveyance by) {
        (by.level().isClientSide ? CLIENT : SERVER).put(holder, by);
    }

    abstract boolean holds(Entity who);

    /** Whoever can take hold of it: on their feet, with an arm and nothing else in their arms. */
    boolean canHold(Player player) {
        var other = of(player);
        return player.isAlive() && !player.isSpectator() && !Vitals.down(player) && !Vitals.out(player) && !player.isPassenger() && Wheelchair.arms(player) > 0 && Carry.by(player) == null
                && (other == null || other == this);
    }

    /** Also someone who has left this world, so keep the player and not their number. */
    static void slow(Player player, float by) {
        player.getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("push"), -by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    static void unslow(Player player) {
        player.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(Injuries.id("push"));
    }

    static Vec3 ahead(float yaw) {
        return Vec3.directionFromRotation(0, yaw);
    }

    /** One tick of going this way, with gravity; a step up no higher than a slab slows it. */
    void roll(Vec3 way) {
        double y = getY();
        setDeltaMovement(way.x, (onGround() ? 0 : getDeltaMovement().y * 0.98) - 0.08, way.z);
        move(MoverType.SELF, getDeltaMovement());
        if (getY() - y > 0.1) climbing = CLIMBS;
        else if (climbing > 0) climbing--;
    }

    /** On a client: on towards where the server last said it is. */
    void lerp() {
        if (lerps > 0) lerpPositionAndRotationStep(lerps--, lerpX, lerpY, lerpZ, lerpYaw, 0);
    }

    @Override
    public float maxUpStep() {
        return HIGH;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerps = 3;
    }

    @Override
    public double lerpTargetX() {
        return lerps > 0 ? lerpX : getX();
    }

    @Override
    public double lerpTargetY() {
        return lerps > 0 ? lerpY : getY();
    }

    @Override
    public double lerpTargetZ() {
        return lerps > 0 ? lerpZ : getZ();
    }

    @Override
    public float lerpTargetYRot() {
        return lerps > 0 ? (float) lerpYaw : getYRot();
    }

    /** The one a player looks at, or null. */
    static Conveyance looked(Player player) {
        var from = player.getEyePosition();
        var to = from.add(player.getLookAngle().scale(3));
        for (var one : player.level().getEntitiesOfClass(Conveyance.class, player.getBoundingBox().inflate(3))) {
            if (one.getBoundingBox().inflate(one.getPickRadius()).clip(from, to).isPresent()) return one;
        }
        return null;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(getDropItem());
    }
}
