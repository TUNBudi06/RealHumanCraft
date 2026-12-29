package io.github.realhumancraft;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A wheelchair, wooden or iron. The server drives it as it does a minecart: from the keys of whoever sits in it, after
 * whoever pushes it, or down a slope by itself. A client only guesses ahead for its own pushing.
 */
final class Wheelchair extends Conveyance {
    private static final EntityDataAccessor<Boolean> IRON = SynchedEntityData.defineId(Wheelchair.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> PUSHER = SynchedEntityData.defineId(Wheelchair.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> TIPPED = SynchedEntityData.defineId(Wheelchair.class, EntityDataSerializers.BOOLEAN);

    /** Blocks a tick of a player on foot, and the share of it on flat ground with two sound arms. */
    static final double WALK = 0.2159;
    private static final float WOOD = 0.6f, IRONS = 0.9f;
    /** What an arm adds to the push: of flesh, a hook and an iron hand. */
    private static final float ARM = 0.5f, HOOK = 0.25f, HAND = 0.35f;
    /** Degrees a tick it turns, and share of the speed backwards and uphill. */
    private static final float TURN = 6, BACK = 0.6f, UPHILL = 0.5f;
    /** A fall further than this tips it over, and a blow of this much of 20 health points. */
    static final float DROP = 1.25f, HARD = 6;
    /** How far ahead of whoever pushes it is, how far they may get, and what pushing costs their speed. */
    private static final double AHEAD = 0.95, LOSES = 2.2;
    private static final float PUSHING = 0.25f;

    static final EntityType<Wheelchair> TYPE = EntityType.Builder.<Wheelchair>of(Wheelchair::new, MobCategory.MISC).sized(0.75f, 0.9f).passengerAttachments(0.45f)
            .clientTrackingRange(10).updateInterval(1).build("wheelchair");
    static final Item WOODEN_ITEM = chair(false), IRON_ITEM = chair(true);

    /** How far the wheels have turned, in radians, now and a tick ago. */
    float roll, rollBefore;
    private double speed;
    /** On the server, whoever was slowed down by pushing; also found when they have left this world. */
    private Player slowed;

    private Wheelchair(EntityType<? extends Wheelchair> type, Level level) {
        super(type, level);
    }

    private static Item chair(boolean iron) {
        return new Placer(level -> {
            var chair = TYPE.create(level);
            chair.entityData.set(IRON, iron);
            return chair;
        });
    }

    boolean iron() {
        return entityData.get(IRON);
    }

    boolean tipped() {
        return entityData.get(TIPPED);
    }

    Player pusher() {
        return level().getEntity(entityData.get(PUSHER)) instanceof Player p ? p : null;
    }

    @Override
    boolean holds(Entity who) {
        return pushedBy(who);
    }

    boolean pushedBy(Entity entity) {
        return entityData.get(PUSHER) == entity.getId();
    }

    boolean behind(Entity entity) {
        return entity.position().subtract(position()).dot(ahead(getYRot())) < -0.2;
    }

    /** How well someone's arms turn the wheels, 0 without any. */
    static float arms(LivingEntity body) {
        float all = 0;
        for (var arm : HumanoidArm.values()) {
            if (Vitals.armLost(body, arm)) continue;
            String side = arm == HumanoidArm.LEFT ? "left" : "right";
            int grade = Prosthetics.grade(Injuries.of(body), side, false);
            boolean broken = Vitals.get(body, side + "_upper_arm.bone") >= 0.5f || Vitals.get(body, side + "_forearm.bone") >= 0.5f;
            all += grade == 2 ? HAND : grade == 1 ? HOOK : broken ? 0 : ARM;
        }
        return all == 0 ? 0 : 0.1f + 0.9f * all;
    }

    // --- Each tick ----------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (getHurtTime() > 0) setHurtTime(getHurtTime() - 1);
        if (getDamage() > 0) setDamage(getDamage() - 1);
        var pusher = pusher();
        if (level().isClientSide) {
            if (pusher != null) held(pusher, this);
            // One's own pushing is not waited for, or the chair would hang back into one's legs.
            if (pusher != null && pusher.isLocalPlayer()) {
                lerps = 0;
                follow(pusher);
            } else lerp();
            double went = new Vec3(getX() - xo, 0, getZ() - zo).dot(ahead(getYRot()));
            rollBefore = roll;
            // A wheel of 5.5 pixels.
            roll += (float) (went / 0.34);
            return;
        }
        if (entityData.get(PUSHER) >= 0 && (pusher == null || !canHold(pusher) || pusher.distanceTo(this) > LOSES)) letGo();
        pusher = pusher();
        if (pusher != null) follow(pusher);
        else drive();
        checkInsideBlocks();
        if (getPassengers().isEmpty() && !tipped() && pusher == null && tickCount % 10 == 0) {
            for (var v : level().getEntitiesOfClass(Villager.class, getBoundingBox(), v -> v.isAlive() && !v.isBaby() && !v.isPassenger() && !Vitals.limp(v))) {
                v.startRiding(this);
                break;
            }
        }
    }

    private void drive() {
        var rider = getFirstPassenger() instanceof Player p && !Vitals.out(p) ? p : null;
        float arms = rider == null ? 0 : arms(rider);
        float forth = arms > 0 && Math.abs(rider.zza) > 0.1f ? Math.signum(rider.zza) : 0, aside = arms > 0 && Math.abs(rider.xxa) > 0.1f ? Math.signum(rider.xxa) : 0;
        // Left is positive for a player, and turning left lowers the yaw.
        setYRot(Mth.wrapDegrees(getYRot() - TURN * aside));
        double front = ground(0.45), back = ground(-0.45), slope = back - front;
        if (forth != 0) {
            boolean up = climbing > 0 || (forth > 0 ? front : back) - getY() > 0.1;
            double wants = forth * WALK * (iron() ? IRONS : WOOD) * arms * (forth < 0 ? BACK : 1) * (up ? UPHILL : 1);
            speed += (wants - speed) * 0.3;
        }
        // Down a slab or a stair it goes by itself; a whole block down is no slope.
        else if (onGround() && Math.abs(slope) > 0.2 && Math.abs(slope) <= 0.6) speed = Mth.clamp(speed + Math.signum(slope) * 0.012, -0.08, 0.08);
        else speed *= onGround() ? 0.7 : 0.98;
        roll(ahead(getYRot()).scale(speed));
        if (horizontalCollision) speed = 0;
    }

    private void follow(Player pusher) {
        setYRot(pusher.getYRot());
        var to = pusher.position().add(ahead(pusher.getYRot()).scale(AHEAD)).subtract(position()).multiply(1, 0, 1);
        roll(to.length() > 0.5 ? to.normalize().scale(0.5) : to);
    }

    /** The height of the ground this far ahead, or far below. */
    private double ground(double far) {
        var from = position().add(ahead(getYRot()).scale(far)).add(0, 0.7, 0);
        var hit = level().clip(new ClipContext(from, from.subtract(0, 2.7, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? getY() + (hit.isInside() ? 1 : -2) : hit.getLocation().y;
    }

    // --- Who is in it and behind it -----------------------------------------

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (pushedBy(player)) letGo();
        else if (player instanceof ServerPlayer p && Carry.by(p) != null) put(p);
        else if (tipped()) entityData.set(TIPPED, false);
        else if (!player.isShiftKeyDown() && player.getMainHandItem().isEmpty() && behind(player) && entityData.get(PUSHER) < 0) grab(player);
        // Whoever can't get off is helped out.
        else if (player.isShiftKeyDown() && getFirstPassenger() instanceof LivingEntity rider && Vitals.out(rider)) rider.stopRiding();
        else if (!player.isShiftKeyDown() && getPassengers().isEmpty() && !Vitals.down(player) && !Vitals.out(player)) {
            letGo();
            player.startRiding(this);
        }
        return InteractionResult.CONSUME;
    }

    boolean grab(Player player) {
        if (!canHold(player) || player.getFirstPassenger() != null || getFirstPassenger() == player) return false;
        entityData.set(PUSHER, player.getId());
        slow(player, PUSHING);
        slowed = player;
        held(player, this);
        playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.7f, 0.9f);
        return true;
    }

    void letGo() {
        if (slowed != null) unslow(slowed);
        slowed = null;
        entityData.set(PUSHER, -1);
        speed = 0;
    }

    /** What someone carries is put into the chair. */
    @Override
    boolean put(ServerPlayer carrier) {
        var held = Carry.by(carrier);
        if (held == null || !getPassengers().isEmpty() || tipped()) return false;
        var body = held.body();
        if (!body.isAlive() || !Gait.likePerson(body)) return false;
        Carry.set(carrier, body, Carry.Mode.NONE);
        body.setPos(position());
        body.startRiding(this, true);
        Journal.note(body, "note.chair");
        return true;
    }

    /** Over it goes, and whoever sits in it falls out. */
    void tip(Vec3 speed) {
        letGo();
        if (getPassengers().isEmpty()) return;
        entityData.set(TIPPED, true);
        playSound(SoundEvents.WOOD_FALL, 1, 0.7f);
        Tumbles.thrown(this, speed);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        boolean hurt = super.causeFallDamage(fallDistance, multiplier, source);
        if (!level().isClientSide && fallDistance > DROP) tip(ahead(getYRot()).scale(Math.max(speed, 0.1)));
        return hurt;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !isRemoved() && source.getDirectEntity() instanceof Player p && p.isShiftKeyDown() && !p.getAbilities().instabuild) {
            destroy(source);
            return true;
        }
        if (!level().isClientSide && amount >= HARD) tip(ahead(getYRot()).scale(0.2));
        return super.hurt(source, amount);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) letGo();
        super.remove(reason);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        super.positionRider(passenger, callback);
        // The body faces the way of the chair; one's own view turns with it.
        passenger.setYBodyRot(getYRot());
        if (level().isClientSide) passenger.setYRot(passenger.getYRot() + Mth.wrapDegrees(getYRot() - yRotO));
    }

    @Override
    protected Item getDropItem() {
        return iron() ? IRON_ITEM : WOODEN_ITEM;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(IRON, false);
        builder.define(PUSHER, -1);
        builder.define(TIPPED, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(IRON, tag.getBoolean("Iron"));
        entityData.set(TIPPED, tag.getBoolean("Tipped"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Iron", iron());
        tag.putBoolean("Tipped", tipped());
    }
}
