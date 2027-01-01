package io.github.realhumancraft;

import io.github.realhumancraft.RustAi.Brain;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Wolves, cats, ocelots and parrots: what they do and whom they go for is decided in Rust (land.rs), from what is
 * gathered here, and their ways are Rust's through their own navigation (mixin/NavigationMixin). The goals taken over
 * are removed; floating, looking and other mods' goals stay and go first.
 */
final class RustAiLand {
    /** Must match native/mind/src/land.rs. */
    private static final int IN = 41, OUT = 8;
    private static final int WET = 1, HURT = 2, TAME = 4, ORDERED = 8, IDLE = 16, GOING = 32, GROUND = 64, COMES = 128, ATTACKED = 256,
            SLEEPS = 512, DAWN = 1024, STARTLED = 2048, CALM = 4096, TOUCHING = 8192, PERCHABLE = 16384, LYING = 32768, GIVEN = 16, FIRE = 1 << 25;
    private static final int OWNERS_FOE = 1, OWNERS_PREY = 2, STRIKER = 4, HATED = 8, PREY = 16, TURTLE = 32, SKELETON = 64;
    private static final int GO = 1, HALT = 2;
    private static final int LEAP = 1, BITE = 2, TELEPORT = 4, SIT_DOWN = 8, BREED_NOW = 16, CURL = 32, LIE = 64, GIFT = 128, PERCH = 256, BEG = 512;
    private static final int SIT = 2, TEMPT = 9, RELAX = 10, BED = 11, SEAT = 12;

    static final class Land {
        private int doing;
        long asked() {
            return asked;
        }
        private long began, asked, attacks, calm, beds, seats;
        private int ownerHurt, ownerStruck;
        private LivingEntity[] candidates;
        private Animal mate;
        private BlockPos bed, seat;
        private Vec3 tempterAt;
        private float tempterTurn;
        private TemptGoal tempt;
    }

    private static ByteBuffer in = Engine.buffer(2 * 64 * IN), out = Engine.buffer(2 * 64 * OUT);

    static boolean is(EntityType<?> kind) {
        return kind == EntityType.WOLF || kind == EntityType.CAT || kind == EntityType.OCELOT || kind == EntityType.PARROT;
    }

    /** The goals whose work Rust and this have taken over; those of other mods stay. */
    private static final Set<String> TAKEN = Set.of("TamableAnimalPanicGoal", "SitWhenOrderedToGoal", "WolfAvoidEntityGoal", "LeapAtTargetGoal", "MeleeAttackGoal",
            "FollowOwnerGoal", "BreedGoal", "WaterAvoidingRandomStrollGoal", "BegGoal", "CatRelaxOnOwnerGoal", "CatTemptGoal", "CatAvoidEntityGoal", "CatLieOnBedGoal",
            "CatSitOnBlockGoal", "OcelotAttackGoal", "OcelotTemptGoal", "OcelotAvoidEntityGoal", "ParrotWanderGoal", "LandOnOwnersShoulderGoal", "FollowMobGoal",
            "OwnerHurtByTargetGoal", "OwnerHurtTargetGoal", "HurtByTargetGoal", "NearestAttackableTargetGoal", "NonTameRandomTargetGoal", "ResetUniversalAngerTargetGoal");

    private static boolean ours(Goal g) {
        return g.getClass().getName().startsWith("net.minecraft.") && TAKEN.contains(g.getClass().getSimpleName());
    }

    static void strip(Mob z, Brain brain) {
        for (var selector : List.of(z.goalSelector, z.targetSelector)) {
            var taken = selector.getAvailableGoals().stream().filter(g -> ours(g.getGoal())).toList();
            if (taken.isEmpty()) continue;
            var kept = selector == z.goalSelector ? brain.goals : brain.targets;
            for (var g : taken) {
                // A cat that is untamed again gets its shyness anew.
                kept.removeIf(k -> k.getGoal().getClass() == g.getGoal().getClass() && k.getPriority() == g.getPriority() && g.getGoal().getClass().getSimpleName().endsWith("AvoidEntityGoal"));
                kept.add(g);
                // The game asks its tempt goal whether the animal may be fed, so that goal is still started and stopped.
                if (g.getGoal() instanceof TemptGoal t) brain.land.tempt = t;
            }
            selector.removeAllGoals(RustAiLand::ours);
        }
    }

    static void stop(Mob z, Brain brain) {
        leave(z, brain.land, brain.land.doing);
        if (z instanceof Wolf wolf) wolf.setIsInterested(false);
        z.setAggressive(false);
    }

    /** As a goal's stop(): what the pose of it was is undone. */
    private static void leave(Mob z, Land land, int was) {
        if ((was == SIT || was == SEAT) && z instanceof TamableAnimal t) t.setInSittingPose(false);
        if ((was == RELAX || was == BED) && z instanceof Cat cat) {
            cat.setLying(false);
            cat.setRelaxStateOne(false);
        }
        if (was == TEMPT && land.tempt != null && land.tempt.isRunning()) land.tempt.stop();
        if (was == TEMPT) land.calm = z.level().getGameTime() + 100;
    }

    /** Gathers, asks and carries out for those whose turn it is; false if Rust failed. */
    static boolean think(List<Mob> due, long now) {
        int room = 2 + due.size() * IN;
        if (in.capacity() < room * 8) {
            in = Engine.buffer(room * 4);
            out = Engine.buffer(due.size() * OUT * 4);
        }
        var f = in.asDoubleBuffer();
        f.put(now).put(due.size());
        double[] row = new double[IN];
        for (var z : due) {
            java.util.Arrays.fill(row, 0);
            try {
                tell(z, RustAi.BRAINS.get(z), now, row);
            } catch (RuntimeException e) {
                RustAi.fail(z, e.toString());
            }
            f.put(row);
        }
        int written = NativeEngine.aiLand(in, room, out, due.size() * OUT);
        if (written != due.size() * OUT) {
            RustAi.broken(written);
            return false;
        }
        var o = out.asDoubleBuffer();
        for (int i = 0; i < due.size(); i++) {
            var z = due.get(i);
            var brain = RustAi.BRAINS.get(z);
            if (brain == null) continue;
            int at = i * OUT;
            try {
                act(z, brain, (int) o.get(at), (int) o.get(at + 1), new Vec3(o.get(at + 2), o.get(at + 3), o.get(at + 4)), o.get(at + 5), (int) o.get(at + 6), (int) o.get(at + 7), now);
            } catch (RuntimeException e) {
                RustAi.fail(z, e.toString());
            }
        }
        return true;
    }

    private static int flag(boolean set, int flag) {
        return set ? flag : 0;
    }

    private static int point(double[] row, int which, Vec3 at) {
        row[9 + which * 3] = at.x;
        row[10 + which * 3] = at.y;
        row[11 + which * 3] = at.z;
        return 1 << GIVEN + which;
    }

    private static <T extends LivingEntity> T nearest(Mob z, Class<T> kind, double range, boolean sees, Predicate<LivingEntity> which) {
        var conditions = TargetingConditions.forCombat().range(range).selector(which);
        if (!sees) conditions.ignoreLineOfSight();
        var box = z.getBoundingBox().inflate(range, 4, range);
        return z.level().getNearestEntity(z.level().getEntitiesOfClass(kind, box), conditions, z, z.getX(), z.getEyeY(), z.getZ());
    }

    private static Player holding(Mob z, double range, Predicate<ItemStack> what) {
        return z.level().getNearestPlayer(TargetingConditions.forNonCombat().range(range).ignoreLineOfSight()
                .selector(p -> what.test(p.getMainHandItem()) || what.test(p.getOffhandItem())), z);
    }

    private static void tell(Mob z, Brain brain, long now, double[] row) {
        var level = (ServerLevel) z.level();
        var land = brain.land;
        var pet = z instanceof TamableAnimal t ? t : null;
        boolean tame = pet != null ? pet.isTame() : z instanceof Ocelot o && o.isTrusting();
        int kind = z instanceof Wolf ? 0 : z instanceof Cat ? 1 : z instanceof Ocelot ? 2 : 3;
        var hurt = z.getLastDamageSource();
        int flags = flag(z.isInWater(), WET) | flag(z.isOnFire(), FIRE) | flag(tame, TAME) | flag(pet != null && pet.isOrderedToSit(), ORDERED)
                | flag(z.getNoActionTime() >= 100, IDLE) | flag(!z.getNavigation().isDone(), GOING) | flag(z.onGround(), GROUND)
                | flag(hurt != null && hurt.is(kind == 0 ? DamageTypeTags.PANIC_ENVIRONMENTAL_CAUSES : DamageTypeTags.PANIC_CAUSES), HURT)
                | flag(now < land.calm, CALM) | flag(z instanceof Cat c && c.isLying(), LYING);

        var owner = pet != null && pet.getOwner() != null && pet.getOwner().level() == level ? pet.getOwner() : null;
        if (owner != null) {
            flags |= point(row, 0, owner.position()) | flag(!pet.unableToMoveToOwner(), COMES) | flag(owner.getLastHurtByMob() != null, ATTACKED)
                    | flag(z.getBoundingBox().intersects(owner.getBoundingBox()), TOUCHING);
            if (owner instanceof Player p) {
                float time = level.getTimeOfDay(1);
                flags |= flag(p.isSleeping(), SLEEPS) | flag(p.getSleepTimer() >= 100 && time > 0.77f && time < 0.8f, DAWN);
            }
            if (z instanceof Parrot parrot && owner instanceof ServerPlayer p) {
                flags |= flag(parrot.canSitOnShoulder() && !parrot.isInSittingPose() && !parrot.isLeashed() && !p.isSpectator() && !p.getAbilities().flying && !p.isInWater() && !p.isInPowderSnow, PERCHABLE);
            }
        }

        var target = z.getTarget();
        double range = z.getAttributeValue(Attributes.FOLLOW_RANGE);
        if (target != null && (!target.isAlive() || !z.canAttack(target) || target.level() != level || z.distanceToSqr(target) > range * range)) z.setTarget(target = null);
        if (target != null) flags |= point(row, 1, target.position());

        // Whom it shies from.
        LivingEntity shy = null;
        if (!tame && kind == 0) {
            var llama = nearest(z, Llama.class, 24, true, e -> true);
            if (llama != null) row[36] = llama.getStrength();
            shy = llama;
        } else if (!tame && (kind == 1 || kind == 2)) shy = nearest(z, Player.class, 16, true, EntitySelector.NO_CREATIVE_OR_SPECTATOR::test);
        if (shy != null) flags |= point(row, 2, shy.position());

        Player tempter = switch (kind) {
            case 0 -> holding(z, 8, s -> s.is(Items.BONE) || ((Wolf) z).isFood(s));
            case 1 -> tame ? null : holding(z, 10, s -> s.is(ItemTags.CAT_FOOD));
            case 2 -> holding(z, 10, s -> s.is(ItemTags.OCELOT_FOOD));
            default -> null;
        };
        if (tempter != null) {
            flags |= point(row, 3, tempter.position());
            // As TemptGoal's: a sudden move close by scares one that does not trust yet.
            flags |= flag(land.doing == TEMPT && !tame && land.tempterAt != null && z.distanceToSqr(tempter) < 36
                    && (tempter.distanceToSqr(land.tempterAt) > 0.01 || Math.abs(tempter.getXRot() - land.tempterTurn) > 5), STARTLED);
            land.tempterAt = tempter.position();
            land.tempterTurn = tempter.getXRot();
        }

        if (z instanceof Animal a && a.isInLove()) {
            if (land.mate == null || !land.mate.isAlive() || !land.mate.isInLove()) {
                land.mate = null;
                for (var other : level.getNearbyEntities(a.getClass(), TargetingConditions.forNonCombat().range(8).ignoreLineOfSight(), a, a.getBoundingBox().inflate(8))) {
                    if (a.canMate(other) && !other.isPanicking() && (land.mate == null || a.distanceToSqr(other) < a.distanceToSqr(land.mate))) land.mate = other;
                }
            }
            if (land.mate != null) flags |= point(row, 4, land.mate.position());
        } else land.mate = null;

        if (kind == 3) {
            var friend = level.getEntitiesOfClass(Mob.class, z.getBoundingBox().inflate(7), m -> m.getClass() != z.getClass() && !m.isInvisible()).stream().findFirst().orElse(null);
            if (friend != null) flags |= point(row, 5, friend.position());
        }

        if (z instanceof Cat cat && tame) {
            if (owner instanceof Player p && p.isSleeping() && level.getBlockState(p.blockPosition()).is(BlockTags.BEDS)) {
                var head = p.blockPosition();
                var foot = level.getBlockState(head).getOptionalValue(BedBlock.FACING).map(way -> head.relative(way.getOpposite())).orElse(head);
                if (level.getEntitiesOfClass(Cat.class, new net.minecraft.world.phys.AABB(foot).inflate(2), c -> c != cat && c.isLying()).isEmpty()) flags |= point(row, 6, Vec3.atLowerCornerOf(foot));
            }
            if (land.bed != null && !bed(level, land.bed)) land.bed = null;
            if (land.bed == null && now >= land.beds) {
                land.beds = now + 40;
                // The game's search starts two down and skips from there: a bed on the cat's own floor it never finds.
                int y = z.getBlockY();
                land.bed = BlockPos.findClosestMatch(z.blockPosition(), 8, 7, at -> (at.getY() - y >= 2 && at.getY() - y <= 5 || at.getY() - y <= -3) && bed(level, at)).orElse(null);
            }
            if (land.bed != null) flags |= point(row, 7, Vec3.atBottomCenterOf(land.bed.above()));
            if (land.seat != null && !seat(level, land.seat)) land.seat = null;
            if (land.seat == null && now >= land.seats) {
                land.seats = now + 200 + z.getRandom().nextInt(200);
                land.seat = BlockPos.findClosestMatch(z.blockPosition(), 8, 1, at -> seat(level, at)).orElse(null);
            }
            if (land.seat != null) flags |= point(row, 8, Vec3.atBottomCenterOf(land.seat.above()));
        }

        int steps = land.asked == 0 ? 2 : (int) Math.clamp(now - land.asked, 1, 400);
        row[0] = kind;
        row[1] = z.getId();
        row[2] = RustAi.level(level);
        row[3] = z.getX();
        row[4] = z.getY();
        row[5] = z.getZ();
        row[6] = z.getBbWidth();
        row[7] = z.getBbHeight();
        row[8] = flags;
        row[37] = steps;
        row[38] = land.doing;
        row[39] = now - land.began;
        row[40] = candidates(z, brain, owner, target, range, steps);
        land.asked = now;
    }

    private static boolean bed(ServerLevel level, BlockPos at) {
        return level.isEmptyBlock(at.above()) && level.getBlockState(at).is(BlockTags.BEDS);
    }

    /** Where CatSitOnBlockGoal sits: a shut chest, a lit furnace, the foot of a bed. */
    private static boolean seat(ServerLevel level, BlockPos at) {
        if (!level.isEmptyBlock(at.above())) return false;
        var state = level.getBlockState(at);
        if (state.is(Blocks.CHEST)) return ChestBlockEntity.getOpenCount(level, at) < 1;
        return state.is(Blocks.FURNACE) && state.getValue(FurnaceBlock.LIT)
                || state.is(BlockTags.BEDS) && state.getOptionalValue(BedBlock.PART).map(part -> part != BedPart.HEAD).orElse(true);
    }

    /** Whom it might go for, by the bits Rust chooses among. */
    private static int candidates(Mob z, Brain brain, LivingEntity owner, LivingEntity target, double range, int steps) {
        // shortcut: by the kind, not by which of the game's hunting goals it still has; look there if a mod takes one away.
        var land = brain.land;
        var found = land.candidates = new LivingEntity[7];
        var wolf = z instanceof Wolf w ? w : null;
        if (z instanceof TamableAnimal pet && pet.isTame() && wolf != null && owner != null) {
            var by = owner.getLastHurtByMob();
            if (owner.getLastHurtByMobTimestamp() != land.ownerHurt && by != null && z.canAttack(by) && pet.wantsToAttack(by, owner)) found[0] = by;
            var at = owner.getLastHurtMob();
            if (owner.getLastHurtMobTimestamp() != land.ownerStruck && at != null && z.canAttack(at) && pet.wantsToAttack(at, owner)) found[1] = at;
        }
        if (wolf != null) {
            var by = z.getLastHurtByMob();
            if (z.getLastHurtByMobTimestamp() != brain.hurtStamp && by != null && z.canAttack(by)) found[2] = by;
        }
        // The far looks are taken now and then, as often as the game's goals take them.
        if (target == null && (z instanceof Wolf || z instanceof Cat || z instanceof Ocelot) && z.getRandom().nextInt(10) < steps) {
            if (wolf != null) {
                found[3] = nearest(z, Player.class, range, true, e -> wolf.isAngryAt(e));
                found[4] = nearest(z, Animal.class, range, false, e -> e instanceof Sheep || e instanceof Rabbit || e instanceof Fox);
                found[6] = nearest(z, AbstractSkeleton.class, range, false, e -> true);
            } else if (z instanceof Cat) found[4] = nearest(z, Rabbit.class, range, false, e -> true);
            else found[4] = nearest(z, Chicken.class, range, false, e -> true);
            found[5] = nearest(z, Turtle.class, range, false, Turtle.BABY_ON_LAND_SELECTOR);
        }
        int bits = 0;
        for (int i = 0; i < found.length; i++) if (found[i] != null) bits |= 1 << i;
        return bits;
    }

    private static void take(Mob z, Brain brain, int bit) {
        var who = brain.land.candidates[Integer.numberOfTrailingZeros(bit)];
        var owner = z instanceof TamableAnimal pet ? pet.getOwner() : null;
        if (bit == OWNERS_FOE && owner != null) brain.land.ownerHurt = owner.getLastHurtByMobTimestamp();
        if (bit == OWNERS_PREY && owner != null) brain.land.ownerStruck = owner.getLastHurtMobTimestamp();
        z.setTarget(who);
        if (bit != STRIKER) return;
        brain.hurtStamp = z.getLastHurtByMobTimestamp();
        // The pack joins in, as HurtByTargetGoal's alertOthers has it.
        double range = z.getAttributeValue(Attributes.FOLLOW_RANGE);
        for (var other : z.level().getEntitiesOfClass(Wolf.class, z.getBoundingBox().inflate(range, 10, range))) {
            if (other != z && other.getTarget() == null && !other.isAlliedTo(who) && (!(z instanceof TamableAnimal t) || !t.isTame() || other.getOwner() == owner)) other.setTarget(who);
        }
    }

    /** A goal of the game's or of another mod that moves it is at work: nothing is to be decided over its head. */
    private static boolean busy(Mob z) {
        return z.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.isRunning() && g.getFlags().contains(Goal.Flag.MOVE) && !(g.getGoal() instanceof RandomLookAroundGoal));
    }

    private static void act(Mob z, Brain brain, int doing, int mode, Vec3 to, double speed, int deed, int take, long now) {
        var land = brain.land;
        if (take != 0) take(z, brain, take);
        // Under universal anger, one blow of a player angers it and its kind at all of them: the game's own goal.
        for (var g : brain.targets) if (g.getGoal() instanceof ResetUniversalAngerTargetGoal<?> reset && reset.canUse()) reset.start();
        int was = land.doing;
        if (doing != was) {
            leave(z, land, was);
            if (was != 0) z.getNavigation().stop();
            land.doing = doing;
            land.began = now;
        }
        if (busy(z)) return;
        var target = z.getTarget();
        var owner = z instanceof TamableAnimal pet ? pet.getOwner() : null;
        if (doing == TEMPT && land.tempt != null && !land.tempt.isRunning() && land.tempt.canUse()) land.tempt.start();
        var navigation = z.getNavigation();
        if (mode == GO) navigation.moveTo(to.x, to.y, to.z, speed);
        else if (mode == HALT) navigation.stop();
        else if (speed > 0) navigation.setSpeedModifier(speed);
        z.setAggressive((deed & BITE) != 0);

        if (z instanceof Wolf wolf) {
            wolf.setIsInterested((deed & BEG) != 0);
            var holder = (deed & BEG) != 0 ? holding(z, 8, s -> s.is(Items.BONE) || wolf.isFood(s)) : null;
            if (holder != null) z.getLookControl().setLookAt(holder.getX(), holder.getEyeY(), holder.getZ(), 10, z.getMaxHeadXRot());
        }
        if (target != null && (deed & BITE) != 0) {
            z.getLookControl().setLookAt(target, 30, 30);
            // The pounce of a cat already knows it is near enough; a wolf's bite is the melee goal's.
            if (now >= land.attacks && (!(z instanceof Wolf) || z.isWithinMeleeAttackRange(target) && z.getSensing().hasLineOfSight(target))) {
                land.attacks = now + 20;
                z.swing(InteractionHand.MAIN_HAND);
                z.doHurtTarget(target);
            }
        }
        if (target != null && (deed & LEAP) != 0 && z.onGround()) leap(z, target);
        if (z instanceof TamableAnimal pet) {
            if ((deed & TELEPORT) != 0 && pet.shouldTryTeleportToOwner()) pet.tryToTeleportToOwner();
            if ((deed & SIT_DOWN) != 0) pet.setInSittingPose(true);
        }
        if ((deed & BREED_NOW) != 0 && z instanceof Animal a && land.mate != null) {
            a.spawnChildFromBreeding((ServerLevel) z.level(), land.mate);
            land.mate = null;
        }
        if (z instanceof Cat cat) {
            if ((deed & CURL) != 0) {
                cat.setLying(false);
                cat.setRelaxStateOne(true);
                if (owner != null) cat.lookAt(owner, 45, 45);
            }
            if ((deed & LIE) != 0) {
                cat.setLying(true);
                cat.setRelaxStateOne(false);
            }
            if ((deed & GIFT) != 0) gift(cat);
        }
        if ((deed & PERCH) != 0 && z instanceof Parrot parrot && owner instanceof ServerPlayer p) parrot.setEntityOnShoulder(p);
    }

    private static void leap(Mob z, LivingEntity target) {
        var going = z.getDeltaMovement();
        var way = new Vec3(target.getX() - z.getX(), 0, target.getZ() - z.getZ());
        if (way.lengthSqr() > 1e-7) way = way.normalize().scale(0.4).add(going.scale(0.2));
        z.setDeltaMovement(way.x, z instanceof Wolf ? 0.4 : 0.3, way.z);
    }

    /** As CatRelaxOnOwnerGoal gives it. */
    private static void gift(Cat cat) {
        var level = (ServerLevel) cat.level();
        var random = cat.getRandom();
        var at = cat.isLeashed() ? cat.getLeashHolder().blockPosition() : cat.blockPosition();
        cat.randomTeleport(at.getX() + random.nextInt(11) - 5, at.getY() + random.nextInt(5) - 2, at.getZ() + random.nextInt(11) - 5, false);
        var table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.CAT_MORNING_GIFT);
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, cat.position()).withParameter(LootContextParams.THIS_ENTITY, cat).create(LootContextParamSets.GIFT);
        for (var stack : table.getRandomItems(params)) {
            level.addFreshEntity(new ItemEntity(level, cat.blockPosition().getX() - Mth.sin(cat.yBodyRot * Mth.DEG_TO_RAD), cat.blockPosition().getY(),
                    cat.blockPosition().getZ() + Mth.cos(cat.yBodyRot * Mth.DEG_TO_RAD), stack));
        }
    }

    private RustAiLand() {}
}
