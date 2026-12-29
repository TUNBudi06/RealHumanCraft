package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A folding stretcher. A limp body on it is held there by the hands of its ragdoll, as on an operating table; someone awake
 * lies on it as a rider. It hangs between two who carry it, or one drags it by one end. Its yaw points to the feet end.
 */
final class Stretcher extends Conveyance {
    /** The ends, and the number of the data of whoever holds them. */
    static final int FEET = 0, HEAD = 1;
    private static final EntityDataAccessor<Integer> AT_FEET = SynchedEntityData.defineId(Stretcher.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AT_HEAD = SynchedEntityData.defineId(Stretcher.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BODY = SynchedEntityData.defineId(Stretcher.class, EntityDataSerializers.INT);

    /** Half its length, the height of the canvas above where it stands, and how high hands hold it. */
    static final float HALF = 1, TOP = 0.15f, HIP = 0.75f;
    /** How far two who carry it may be apart, how close to its middle an end is taken, and how far a hand is from its end. */
    private static final double APART = 3.4, REACH = 1.8, ARM = 0.3;
    /** What carrying costs the speed of two, and dragging that of one. */
    private static final float TOGETHER = 0.25f, ALONE = 0.6f;
    /** A blow of this much of 20 health points makes a carrier let go. */
    static final float HARD = 4;

    static final EntityType<Stretcher> TYPE = EntityType.Builder.<Stretcher>of(Stretcher::new, MobCategory.MISC).sized(0.9f, 0.2f).clientTrackingRange(10).updateInterval(1).build("stretcher");
    static final Item ITEM = new Placer(level -> Stretcher.TYPE.create(level));

    /** Which body lies on which, on each side. */
    private static final Map<LivingEntity, Stretcher> SERVER = new WeakHashMap<>(), CLIENT = new WeakHashMap<>();

    /** On the server, whoever was slowed down at each end; also found when they have left this world. */
    private final Player[] slowed = new Player[2];
    private UUID body;

    private Stretcher(EntityType<? extends Stretcher> type, Level level) {
        super(type, level);
    }

    private static EntityDataAccessor<Integer> at(int end) {
        return end == FEET ? AT_FEET : AT_HEAD;
    }

    LivingEntity holder(int end) {
        return level().getEntity(entityData.get(at(end))) instanceof LivingEntity l ? l : null;
    }

    int end(Entity who) {
        for (int end = FEET; end <= HEAD; end++) if (entityData.get(at(end)) == who.getId()) return end;
        return -1;
    }

    @Override
    boolean holds(Entity who) {
        return end(who) >= 0;
    }

    /** The limp body that lies on it, or null. */
    LivingEntity body() {
        return level().getEntity(entityData.get(BODY)) instanceof LivingEntity l ? l : null;
    }

    boolean empty() {
        return entityData.get(BODY) < 0 && body == null && getPassengers().isEmpty();
    }

    /** How high the end with the feet is above the other, per block along it: dragged, one end is on the ground. */
    float slope() {
        boolean feet = holder(FEET) != null, head = holder(HEAD) != null;
        return feet == head ? 0 : (feet ? 1 : -1) * HIP / 2 / HALF;
    }

    // --- Each tick ----------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (getHurtTime() > 0) setHurtTime(getHurtTime() - 1);
        if (getDamage() > 0) setDamage(getDamage() - 1);
        if (!level().isClientSide) check();
        LivingEntity feet = holder(FEET), head = holder(HEAD);
        if (feet != null) held(feet, this);
        if (head != null) held(head, this);
        if (feet != null || head != null) {
            lerps = 0;
            follow(feet, head);
        } else if (level().isClientSide) lerp();
        else roll(Vec3.ZERO);
        var body = body();
        if (body != null) (level().isClientSide ? CLIENT : SERVER).put(body, this);
        // What has no ragdoll of its own to hold, an animal or without the Rust code, is simply moved along.
        if (body != null && !level().isClientSide && Fallen.of(body) == null) {
            var at = position().add(0, TOP, 0);
            if (body instanceof ServerPlayer p && p.connection != null) p.connection.teleport(at.x, at.y, at.z, p.getYRot(), p.getXRot());
            else body.setPos(at);
        }
    }

    /** Lets go of what has gone and keeps track of who lies on it. */
    private void check() {
        for (int end = FEET; end <= HEAD; end++) {
            var who = holder(end);
            if (entityData.get(at(end)) >= 0 && (who == null || !who.isAlive() || who instanceof Player p && !canHold(p))) letGo(end);
        }
        LivingEntity feet = holder(FEET), head = holder(HEAD);
        // The one who strayed from where it was lets go.
        if (feet != null && head != null && feet.distanceTo(head) > APART) letGo(feet.distanceTo(this) > head.distanceTo(this) ? FEET : HEAD);
        if (getFirstPassenger() instanceof LivingEntity rider && (!rider.isAlive() || Vitals.limp(rider) || Vitals.get(rider, Vitals.REST) == 0)) {
            boolean limp = rider.isAlive() && Vitals.limp(rider);
            rider.stopRiding();
            if (limp) body = rider.getUUID();
        }
        var lying = body == null ? null : ((ServerLevel) level()).getEntity(body) instanceof LivingEntity l && !l.isRemoved() ? l : null;
        // A body that is not loaded yet is waited for a moment.
        if (body != null && lying == null && tickCount < 40) return;
        if (lying == null || Carry.of(lying) != null) body = null;
        else if (lying.isAlive() && !Vitals.limp(lying)) {
            body = null;
            // Someone who wakes on it lies on.
            if (lying instanceof ServerPlayer p) lie(p);
        }
        entityData.set(BODY, body == null ? -1 : lying.getId());
    }

    private void follow(LivingEntity feet, LivingEntity head) {
        Vec3 way, middle;
        if (feet != null && head != null) {
            way = feet.position().subtract(head.position()).multiply(1, 0, 1);
            middle = feet.position().add(head.position()).scale(0.5).add(0, HIP, 0);
        } else {
            var one = feet != null ? feet : head;
            var to = one.position().subtract(position()).multiply(1, 0, 1);
            var drag = to.lengthSqr() < 0.01 ? ahead(getYRot()).scale(feet != null ? 1 : -1) : to.normalize();
            way = feet != null ? drag : drag.reverse();
            // shortcut: the far end is taken to be on the same ground as the one who drags; look for it once stairs matter.
            middle = one.position().subtract(drag.scale(HALF + ARM)).add(0, HIP / 2, 0);
        }
        if (way.lengthSqr() > 0.01) setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        setPos(middle);
        setDeltaMovement(Vec3.ZERO);
    }

    // --- Hands on it ---------------------------------------------------------

    /** Takes hold of one end. A creature without a will of its own may stand in for a player. */
    boolean take(LivingEntity who, int end) {
        if (holder(end) != null || end(who) >= 0 || who.position().subtract(position()).horizontalDistance() > REACH || who.getVehicle() != null) return false;
        if (who instanceof Player p && !canHold(p)) return false;
        var other = holder(1 - end);
        if (other != null && other.distanceTo(who) > APART) return false;
        entityData.set(at(end), who.getId());
        held(who, this);
        slowAll();
        playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.7f, 0.9f);
        return true;
    }

    void letGo(int end) {
        entityData.set(at(end), -1);
        if (slowed[end] != null) unslow(slowed[end]);
        slowed[end] = null;
        slowAll();
    }

    /** Two walk faster than one. */
    private void slowAll() {
        boolean both = entityData.get(AT_FEET) >= 0 && entityData.get(AT_HEAD) >= 0;
        for (int end = FEET; end <= HEAD; end++) {
            if (holder(end) instanceof Player p) slowed[end] = p;
            if (slowed[end] != null && entityData.get(at(end)) >= 0) slow(slowed[end], both ? TOGETHER : ALONE);
        }
    }

    /** A hard blow opens a carrier's hands. */
    static void hit(LivingEntity who, float damage) {
        if (!who.level().isClientSide && damage >= HARD && of(who) instanceof Stretcher s) s.letGo(s.end(who));
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        boolean carries = Carry.by(player) != null;
        if (!carries && (!player.getMainHandItem().isEmpty() || player.isShiftKeyDown() && end(player) < 0)) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (end(player) >= 0) letGo(end(player));
        else if (player instanceof ServerPlayer p) {
            if (carries) put(p);
            else {
                var to = p.position().subtract(position()).multiply(1, 0, 1);
                double along = to.dot(ahead(getYRot())), aside = to.dot(ahead(getYRot() + 90));
                // Off one of its ends a hand takes that end; from the side of an empty one you lie down.
                if (empty() && holder(FEET) == null && holder(HEAD) == null && Math.abs(aside) > Math.abs(along)) lie(p);
                else if (!take(p, along > 0 ? FEET : HEAD) && holder(1 - (along > 0 ? FEET : HEAD)) != null) p.displayClientMessage(Component.translatable("realhumancraft.stretcherCloser"), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    /** Someone awake gets on and lies there until they get up. */
    boolean lie(ServerPlayer player) {
        if (!empty() || !player.isAlive() || player.isSpectator() || Vitals.down(player) || player.isPassenger() || player.isSleeping() || Carry.by(player) != null || end(player) >= 0) return false;
        if (!player.startRiding(this)) return false;
        Fallen.mark(player, Vitals.REST, 1);
        Journal.note(player, "note.stretcher");
        return true;
    }

    @Override
    boolean put(ServerPlayer carrier) {
        var held = Carry.by(carrier);
        if (held == null || !empty()) return false;
        var lying = held.body();
        if (!lying.isAlive() && Fallen.of(lying) == null || Pieces.is(lying)) return false;
        Carry.set(carrier, lying, Carry.Mode.NONE);
        var at = position().add(0, TOP, 0);
        lying.moveTo(at.x, at.y, at.z, getYRot(), 0);
        if (lying instanceof ServerPlayer p && p.connection != null && p.isAlive()) p.connection.teleport(at.x, at.y, at.z, getYRot(), 0);
        lying.yBodyRot = lying.yBodyRotO = lying.yHeadRot = lying.yHeadRotO = getYRot();
        if (Fallen.of(lying) instanceof Fallen f) f.lieAt(at);
        body = lying.getUUID();
        entityData.set(BODY, lying.getId());
        SERVER.put(lying, this);
        Journal.note(lying, "note.stretcher");
        return true;
    }

    // --- The body on it -------------------------------------------------------

    /** The stretcher a body lies on, or null. */
    static Stretcher carrying(LivingEntity body) {
        var s = (body.level().isClientSide ? CLIENT : SERVER).get(body);
        return s != null && !s.isRemoved() && s.body() == body ? s : null;
    }

    /** Hands a limp body on its stretcher towards its place on the canvas, head to the head end. */
    static void hold(Orders orders, LivingEntity body, Vec3 origin, ToIntFunction<String> bodyOf) {
        var s = carrying(body);
        if (s == null || Carry.of(body) != null || body.isAlive() && !Vitals.limp(body)) return;
        Vec3 middle = s.position().add(0, TOP + 0.16, 0).subtract(origin), toFeet = ahead(s.getYRot()), aside = ahead(s.getYRot() + 90);
        double tall = body.getType().getDimensions().height() * body.getScale();
        float slope = s.slope();
        for (var grip : List.of(new Grip("head", 0.36, 0), new Grip("chest", 0.16, 0), new Grip("belly", 0.02, 0), new Grip("left_thigh", -0.13, 0.07), new Grip("right_thigh", -0.13, -0.07),
                new Grip("left_shin", -0.34, 0.07), new Grip("right_shin", -0.34, -0.07))) {
            int part = bodyOf.applyAsInt(grip.region);
            double down = -grip.along * tall;
            if (part >= 0) orders.grip(part, middle.add(toFeet.scale(down)).add(aside.scale(grip.aside * tall)).add(0, down * slope, 0), 0.9f);
        }
    }

    private record Grip(String region, double along, double aside) {}

    /** {@code others} and whoever carries the stretcher under {@code body}: their legs do not kick what they carry. */
    static List<Entity> carriers(LivingEntity body, List<? extends Entity> others) {
        var all = new ArrayList<Entity>(others);
        var s = carrying(body);
        for (int end = FEET; s != null && end <= HEAD; end++) if (s.holder(end) != null) all.add(s.holder(end));
        return all;
    }

    // --- Riding, breaking, saving --------------------------------------------

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        callback.accept(passenger, getX(), getY() + TOP, getZ());
        passenger.setYBodyRot(getYRot());
    }

    /** Not drawn sitting: the pose of lying on the floor lays them down. */
    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide && passenger instanceof ServerPlayer p && p.isAlive()) Vitals.lieDown(p, false);
    }

    /** So that its ends can be clicked past the box of its middle. */
    @Override
    public float getPickRadius() {
        return 0.25f;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Nothing breaks it while it is in use.
        if (!empty() || holder(FEET) != null || holder(HEAD) != null) return false;
        if (!level().isClientSide && !isRemoved() && source.getDirectEntity() instanceof Player p && p.isShiftKeyDown() && !p.getAbilities().instabuild) {
            destroy(source);
            return true;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) for (int end = FEET; end <= HEAD; end++) letGo(end);
        super.remove(reason);
    }

    @Override
    protected Item getDropItem() {
        return ITEM;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AT_FEET, -1);
        builder.define(AT_HEAD, -1);
        builder.define(BODY, -1);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        body = tag.hasUUID("Body") ? tag.getUUID("Body") : null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (body != null) tag.putUUID("Body", body);
    }
}
