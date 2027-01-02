package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

/**
 * Mobs whose whole behaviour is Rust's (native/mind): their vanilla goals are taken out, this tells Rust where they are
 * and want to go, and carries out what it says. Zombies that walk on land,  skeletons, creepers, spiders,
 * pillagers, vindicators, witches, endermen, iron golems, farm animals, and the rest named in Family.
 */
public final class RustAi {
    /** Must match native/mind/src/drive.rs and nav.rs. */
    private static final int HEAD = 2, IN = 12, OUT = 6;
    private static final int WET = 1, BLOCKED = 2, BREAKS = 4, SWIMS = 8, CLIMBS = 16, DRY = 32, FLIES = 64, DIVES = 128, LAVAWALKS = 256, WATERONLY = 512, BASHES = 1024;
    /** Must match native/mind/src/pursue.rs and guard.rs. */
    private static final int PURSUER = 10, PURSUE_OUT = 5, GUARD_HEAD = 5, GUARD_FOE = 6, GUARD_CRY = 4, GUARD_OUT = 6, MOST_FOES = 32, MOST_CRIES = 16;
    /** Must match native/mind/src/tactics.rs. */
    private static final int TAC_IN = 23, TAC_OUT = 11;
    private static final int FOE = 1, SEES = 2, BOW = 4, FRIEND = 8, BURNS = 16, THREAT = 32, SWELLING = 64, GROUND = 128, HURT_ARM = 256, LOADED = 512, CROWDED = 1024, ENGAGED = 2048;
    static final int PASSIVE = 0, WALK = 1, STEP_TO = 2, STAND = 3, FLY = 4;
    static final int DRAW = 1, SHOOT = 2, LOWER = 3, SWELL = 4, SHRINK = 5, LEAP = 6, CHARGE = 7, REAR = 8;
    static final int IDLE = 0, FOLLOW = 1, AT_DOOR = 2, ARRIVED = 3, FAILED = 4, NO_WAY = 5;
    private static final int PASS = 0, SOLID = 1, TALL = 2, DOOR = 3, LOCKED = 4, OPEN = 5, CLIMB = 6, WATER = 7, LAVA = 8, HURT = 9, STAIR = 10;

    /** Sections Rust keeps, 4 KB each, and how many new ones may go over in one tick. */
    private static final int MOST_SECTIONS = 4096, SENT_PER_TICK = 48;
    /** Blocks to a player within which a mob is walked every tick, and every few; beyond, rarely. */
    private static final double NEAR = 32, MIDDLE = 64;
    private static final int LOOKS = 10, HITS = 20, BREAKING = 240, FORGETS = 100;

    enum Family { ZOMBIE, SKELETON, CREEPER, SPIDER, PILLAGER, VINDICATOR, WITCH, ENDERMAN, GOLEM, DROWNED, PHANTOM, BLAZE, GHAST, VEX, SLIME, SILVERFISH, ENDERMITE, EVOKER, RAVAGER, SHULKER, ZOGLIN, HOGLIN, BRUTE, WARDEN, BREEZE, PIGLIN, ZOMBIFIED, SNOWMAN, BEAR, GRAZER, PATHS, SEA, FARM, WITHER, LAND }

    static final class Brain {
        final List<WrappedGoal> goals = new ArrayList<>(), targets = new ArrayList<>();
        /** Where the mind, a horde or a whim sends it while it has nobody to chase. */
        Vec3 order, lastGoal;
        long orderUntil, seen, attacks;
        int state = IDLE, hurtStamp, stomping;
        /** How much of the door in its way it has beaten down (1 is through), and how much each tick of blows does. */
        double doorWork, doorRate;
        /** A zombie after someone it can't see (see pursue.rs): when it last saw, heard or smelled them, where it saw them
         * last, where they were at the last think, which doors it breaks, and how near other prey must be to take their place. */
        long sensed;
        Vec3 last, heardAt;
        boolean pursuing;
        int bashes;
        float switchWithin = Float.MAX_VALUE;
        /** A golem running to a fight or a cry, not strolling. */
        boolean rushing;
        /** A warden's or breeze's walk, when it ends, and until when it stands about. */
        net.minecraft.world.entity.ai.memory.WalkTarget walk;
        long walkEnds, rests;
        Vec3 aim = Vec3.ZERO;
        boolean jump, climb;
        BlockPos door, egg;
        /** For the tests and the debug view. */
        int asked, looked;
        /** From tactics.rs: how to move, where to or which way, how fast, what to do, and what to remember. */
        int mode, deed;
        /** An enderman's: who stared, for how long, and how long it has been far. A golem's: the poppy. */
        Player starer;
        int stare, away;
        /** A phantom's last prey; a slime's heading and when it next turns by itself; when a silverfish calls. */
        LivingEntity prey;
        float yaw;
        long turns, wake;
        long offers;
        AbstractVillager offered;
        Vec3 to = Vec3.ZERO;
        double speed = 1;
        final double[] memory = new double[5];
        Entity threat;
        long flees;
        /** Goals of the game's own that are at work as its hands: spells, the shulker's lid. */
        final Set<net.minecraft.world.entity.ai.goal.Goal> doing = new HashSet<>();
        /** Only its paths are Rust's; and whether Rust was last told of one. */
        boolean paths, told;
        /** A water mob's; see RustAiSea. Its walks are led as those of the paths-only. */
        RustAiSea.Sea sea;
        /** The wither's; see RustAiWither. Led like a water mob. */
        RustAiWither.Wither wither;

        /** Its goals or behaviours set its walks, and Rust only leads them. */
        boolean led() {
            return paths || sea != null || wither != null || land != null;
        }

        /** A pet's or hunter's; see RustAiLand. Led like a water mob. */
        RustAiLand.Land land;

        /** Its target at the last decision. */
        LivingEntity watched;
        /** When a hoglin's young comes. */
        long breeds;
    }

    /** Every mob of a kind that could run on Rust, and those that do. */
    private static final Set<Mob> KNOWN_MOBS = new LinkedHashSet<>();
    static final Map<Mob, Brain> BRAINS = new LinkedHashMap<>();
    /** Failed once already, so that the log says so once. */
    private static final Set<UUID> LOGGED = new HashSet<>();
    static final Set<UUID> WATCHERS = new HashSet<>();

    private record Section(int level, long at) {}

    private static final LinkedHashMap<Section, Boolean> SENT = new LinkedHashMap<>(64, 0.75f, true);
    private static final Map<net.minecraft.resources.ResourceKey<Level>, Integer> LEVELS = new HashMap<>();
    private static final Map<BlockState, Byte> CLASSES = new IdentityHashMap<>();
    private static final ByteBuffer BLOCKS = Engine.buffer(1024), POINTS = Engine.buffer(2 * 384);
    private static final ByteBuffer PURSUE_IN = Engine.buffer(PURSUER), PURSUE_ANSWER = Engine.buffer(PURSUE_OUT);
    private static final ByteBuffer GUARD_IN = Engine.buffer(GUARD_HEAD + MOST_FOES * GUARD_FOE + MOST_CRIES * GUARD_CRY), GUARD_ANSWER = Engine.buffer(GUARD_OUT);
    /** How many are at each shut door this tick: together they beat it down faster. */
    private static final Map<BlockPos, Integer> KNOCKING = new HashMap<>();
    private static ByteBuffer in = Engine.buffer(2 * 64 * IN), out = Engine.buffer(2 * 64 * OUT);
    private static ByteBuffer tacIn = Engine.buffer(2 * 64 * TAC_IN), tacOut = Engine.buffer(2 * 64 * TAC_OUT);
    /** What the last tick took, and every mob at full detail wherever the players are, for the tests. */
    static long nanos;
    static boolean fullDetail;

    static void clear() {
        BRAINS.clear();
        KNOWN_MOBS.clear();
        LOGGED.clear();
        WATCHERS.clear();
        LEVELS.clear();
        forget();
    }

    static void forget() {
        SENT.clear();
        NativeEngine.aiForget(-1, 0, 0, 0);
    }

    /** Whether a kind has its behaviour written in Rust at all. */
    static boolean written(EntityType<?> kind) {
        // The dragon has no goals and no brain here; its ways are asked of Rust straight (mixin/DragonPathMixin).
        return family(kind) != null || kind == EntityType.ENDER_DRAGON;
    }

    static Family family(EntityType<?> kind) {
        if (kind == EntityType.ZOMBIE || kind == EntityType.HUSK || kind == EntityType.ZOMBIE_VILLAGER) return Family.ZOMBIE;
        if (kind == EntityType.SKELETON || kind == EntityType.STRAY || kind == EntityType.BOGGED || kind == EntityType.WITHER_SKELETON) return Family.SKELETON;
        if (kind == EntityType.CREEPER) return Family.CREEPER;
        if (kind == EntityType.SPIDER || kind == EntityType.CAVE_SPIDER) return Family.SPIDER;
        if (kind == EntityType.PILLAGER) return Family.PILLAGER;
        if (kind == EntityType.VINDICATOR) return Family.VINDICATOR;
        if (kind == EntityType.WITCH) return Family.WITCH;
        if (kind == EntityType.ENDERMAN) return Family.ENDERMAN;
        if (kind == EntityType.DROWNED) return Family.DROWNED;
        if (kind == EntityType.PHANTOM) return Family.PHANTOM;
        if (kind == EntityType.BLAZE) return Family.BLAZE;
        if (kind == EntityType.GHAST) return Family.GHAST;
        if (kind == EntityType.VEX) return Family.VEX;
        if (kind == EntityType.SLIME || kind == EntityType.MAGMA_CUBE) return Family.SLIME;
        if (kind == EntityType.SILVERFISH) return Family.SILVERFISH;
        if (kind == EntityType.ENDERMITE) return Family.ENDERMITE;
        if (kind == EntityType.EVOKER) return Family.EVOKER;
        if (kind == EntityType.RAVAGER) return Family.RAVAGER;
        if (kind == EntityType.SHULKER) return Family.SHULKER;
        if (kind == EntityType.ZOGLIN) return Family.ZOGLIN;
        if (kind == EntityType.HOGLIN) return Family.HOGLIN;
        if (kind == EntityType.PIGLIN_BRUTE) return Family.BRUTE;
        if (kind == EntityType.WARDEN) return Family.WARDEN;
        if (kind == EntityType.BREEZE) return Family.BREEZE;
        if (kind == EntityType.PIGLIN) return Family.PIGLIN;
        if (kind == EntityType.ZOMBIFIED_PIGLIN) return Family.ZOMBIFIED;
        if (kind == EntityType.SNOW_GOLEM) return Family.SNOWMAN;
        if (kind == EntityType.POLAR_BEAR) return Family.BEAR;
        // Brain animals that walk; see RustAiHands.
        if (kind == EntityType.GOAT || kind == EntityType.CAMEL || kind == EntityType.ARMADILLO || kind == EntityType.SNIFFER || kind == EntityType.ALLAY) return Family.GRAZER;
        if (RustAiSea.is(kind)) return Family.SEA;
        if (kind == EntityType.WITHER) return Family.WITHER;
        if (RustAiLand.is(kind)) return Family.LAND;
        // Their goals and behaviours stay the game's; only their paths and steps are Rust's (mixin/NavigationMixin).
        if (WALKERS.contains(kind)) return Family.PATHS;
        if (kind == EntityType.COW || kind == EntityType.MOOSHROOM || kind == EntityType.PIG || kind == EntityType.SHEEP || kind == EntityType.CHICKEN) return Family.FARM;
        return kind == EntityType.IRON_GOLEM ? Family.GOLEM : null;
    }

    private static final Set<EntityType<?>> WALKERS = Set.of(EntityType.TURTLE, EntityType.BEE, EntityType.PANDA, EntityType.STRIDER, EntityType.FROG, EntityType.BAT, EntityType.AXOLOTL);

    /** A chicken jockey's chicken too: its rider steers it by its own goals, and Rust finds the way. */
    private static boolean walksOnly(Mob z) {
        var family = family(z.getType());
        return family == Family.PATHS || family == Family.FARM && z.getControllingPassenger() instanceof Mob;
    }

    /** Whether Rust finds this one's way while the game's own mind goes on; asked by the mixins. */
    public static boolean leads(Mob z) {
        if (z.level().isClientSide) return false;
        var brain = BRAINS.get(z);
        return brain != null && (brain.led()) && !restrained(z);
    }

    /** Heads a led mob for Rust's next step towards where its path ends; false when the walk is over. */
    public static boolean follow(Mob z, net.minecraft.world.level.pathfinder.Path path, double speed) {
        var brain = BRAINS.get(z);
        var to = Vec3.atBottomCenterOf(path.getTarget());
        double dx = to.x - z.getX(), dz = to.z - z.getZ(), near = Math.max(0.5, z.getBbWidth() / 2);
        if (dx * dx + dz * dz < near * near && Math.abs(to.y - z.getY()) < 1.5) {
            // A wide one stands on the rim of water a block down: on to the middle of it, until it drops in.
            if (brain.land == null || !brain.land.farm || to.y > z.getY() - 0.5 || z.isInWater() || !z.level().getFluidState(path.getTarget()).is(net.minecraft.tags.FluidTags.WATER)) return false;
            z.getMoveControl().setWantedPosition(to.x, to.y, to.z, speed);
            return true;
        }
        // While Rust rests the walk waits.
        if (!Engine.Part.MIND.ready()) return true;
        // What Rust says is only about this walk once it has been asked about it.
        if (brain.lastGoal == null || brain.lastGoal.distanceToSqr(to) > 9) return true;
        long now = z.level().getGameTime();
        if (now - brain.walkEnds > 10 && (brain.state == NO_WAY || brain.state == ARRIVED)) return false;
        if (brain.state != FOLLOW) return true;
        // Whatever reads the path's next place (a rabbit's hop faces it) reads Rust's.
        int half = (int) (z.getBbWidth() + 1) / 2;
        path.replaceNode(0, new net.minecraft.world.level.pathfinder.Node(Mth.floor(brain.aim.x) - half, Mth.floor(brain.aim.y), Mth.floor(brain.aim.z) - half));
        z.getMoveControl().setWantedPosition(brain.aim.x, brain.aim.y, brain.aim.z, speed);
        if (brain.jump && !(z instanceof net.minecraft.world.entity.animal.Rabbit)) z.getJumpControl().jump();
        return true;
    }

    static String id(EntityType<?> kind) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString();
    }

    static void join(Entity e) {
        if (e instanceof Mob mob && written(mob.getType())) KNOWN_MOBS.add(mob);
    }

    /** Asked for every brain every tick, from mixin/BrainMixin. */
    public static boolean runsBrain(Entity mob) {
        return mob instanceof Mob z && !mob.level().isClientSide && BRAINS.containsKey(z) && !BRAINS.get(z).paths;
    }

    static boolean runs(Entity mob) {
        return BRAINS.containsKey(mob);
    }

    private static boolean wants(Mob z) {
        return ServerConfig.RUST_AI.get() && ServerConfig.ZOMBIE_AI.get() && z.isAlive() && !z.isNoAi() && !z.isPassenger()
                // A ridden camel is steered by its rider.
                && !(z instanceof net.minecraft.world.entity.animal.camel.Camel && z.isVehicle())
                && z.getBbWidth() <= 8 && z.getBbHeight() <= 8 && !ServerConfig.RUST_AI_VANILLA.get().contains(id(z.getType())) && !scripted(z)
                // Whoever rides a ravager steers it through its move control, with the game's own goals.
                // A chicken jockey's chicken is steered the same way.
                // And whoever rides a hoglin.
                && !((z instanceof net.minecraft.world.entity.monster.Ravager || z instanceof net.minecraft.world.entity.monster.hoglin.Hoglin) && z.getControllingPassenger() instanceof Mob)
                && !(family(z.getType()) == Family.FARM && !walksOnly(z) && foreign(z));
    }

    /** Goals of another mod on a farm animal, from the start or added since it was taken over. */
    private static boolean foreign(Mob z) {
        var brain = BRAINS.get(z);
        // Taken over, it has none left.
        if (brain != null && !brain.paths) return z.goalSelector.getAvailableGoals().stream().anyMatch(g -> !Clever.ours(g.getGoal())) || !z.targetSelector.getAvailableGoals().isEmpty();
        if (!z.targetSelector.getAvailableGoals().isEmpty()) return true;
        var left = new ArrayList<Class<?>>(List.of(FloatGoal.class, PanicGoal.class, BreedGoal.class, TemptGoal.class, FollowParentGoal.class,
                WaterAvoidingRandomStrollGoal.class, LookAtPlayerGoal.class, RandomLookAroundGoal.class));
        if (z instanceof net.minecraft.world.entity.animal.Pig) left.add(TemptGoal.class);
        if (z instanceof net.minecraft.world.entity.animal.Sheep) left.add(EatBlockGoal.class);
        return z.goalSelector.getAvailableGoals().stream().anyMatch(g -> !left.remove(g.getGoal().getClass()));
    }

    /** Raids, patrols and Johnny live in the game's own goals: such a one keeps them until it is over. */
    private static boolean scripted(Mob z) {
        return z instanceof Raider r && (r.hasActiveRaid() || r.isPatrolling() || r.isCelebrating())
                || z instanceof Vindicator v && v.isJohnny;
    }

    /** Hands every mob to the brain the settings name. Who has no goals at all was made to stand still, and stays so. */
    static void sync() {
        KNOWN_MOBS.removeIf(z -> {
            // The second: a join that another mod called off.
            if (z.isRemoved() || !z.isAlive() || !z.isAddedToLevel()) {
                BRAINS.remove(z);
                return true;
            }
            var brain = BRAINS.get(z);
            // A chicken mounted or left by a rider changes over.
            if (brain != null && brain.paths != walksOnly(z)) {
                release(z);
                brain = null;
            }
            if (!wants(z)) {
                if (brain != null) release(z);
            } else if (brain == null) {
                if (walksOnly(z) || family(z.getType()) == Family.SEA || RustAiBrutes.is(z) || RustAiHands.is(z) || z.goalSelector.getAvailableGoals().stream().anyMatch(g -> !Clever.ours(g.getGoal()))) adopt(z);
            } else if (brain.sea != null) RustAiSea.strip(z, brain);
            else if (brain.wither != null) RustAiWither.strip(z, brain);
            else if (brain.land != null) RustAiLand.strip(z, brain);
            else if (!brain.paths) strip(z, brain);
            return false;
        });
    }

    private static void adopt(Mob z) {
        var brain = new Brain();
        brain.hurtStamp = z.getLastHurtByMobTimestamp();
        if (walksOnly(z)) {
            // Nothing is taken from it: whatever walk is under way goes on, planned again.
            brain.paths = true;
            BRAINS.put(z, brain);
            ((Led) z.getNavigation()).rhc$again();
            return;
        }
        if (family(z.getType()) == Family.SEA) {
            brain.sea = new RustAiSea.Sea();
            BRAINS.put(z, brain);
            RustAiSea.strip(z, brain);
            ((Led) z.getNavigation()).rhc$again();
            return;
        }
        if (family(z.getType()) == Family.LAND || family(z.getType()) == Family.FARM) {
            brain.land = new RustAiLand.Land();
            BRAINS.put(z, brain);
            RustAiLand.strip(z, brain);
            ((Led) z.getNavigation()).rhc$again();
            return;
        }
        if (family(z.getType()) == Family.WITHER) {
            BRAINS.put(z, brain);
            RustAiWither.adopt(z, brain);
            ((Led) z.getNavigation()).rhc$again();
            return;
        }
        var path = z.getNavigation().getPath();
        if (path != null && !path.isDone()) order(brain, Vec3.atBottomCenterOf(path.getTarget()), z.level().getGameTime() + 200);
        BRAINS.put(z, brain);
        strip(z, brain);
        if (RustAiBrutes.is(z)) RustAiBrutes.hush(z);
        z.getNavigation().stop();
    }

    /** Also what another mod adds later. */
    static void strip(Mob z, Brain brain) {
        take(z.goalSelector, brain.goals);
        take(z.targetSelector, brain.targets);
    }

    private static void take(GoalSelector from, List<WrappedGoal> kept) {
        if (from.getAvailableGoals().isEmpty() || from.getAvailableGoals().stream().allMatch(g -> Clever.ours(g.getGoal()))) return;
        for (var g : from.getAvailableGoals()) {
            // A skeleton puts its attack goal back whenever what it holds changes.
            if (!Clever.ours(g.getGoal()) && kept.stream().noneMatch(k -> k.getGoal() == g.getGoal())) kept.add(g);
        }
        from.removeAllGoals(g -> !Clever.ours(g));
    }

    /** Back to the game's own goals, with the same target, place and wounds. */
    private static void release(Mob z) {
        var brain = BRAINS.remove(z);
        if (brain == null) return;
        if (brain.paths) {
            ((Led) z.getNavigation()).rhc$again();
            return;
        }
        if (brain.sea != null) {
            RustAiSea.stop(z, brain);
            brain.goals.forEach(g -> z.goalSelector.addGoal(g.getPriority(), g.getGoal()));
            brain.targets.forEach(g -> z.targetSelector.addGoal(g.getPriority(), g.getGoal()));
            ((Led) z.getNavigation()).rhc$again();
            return;
        }
        if (brain.land != null) {
            RustAiLand.stop(z, brain);
            brain.goals.forEach(g -> z.goalSelector.addGoal(g.getPriority(), g.getGoal()));
            brain.targets.forEach(g -> z.targetSelector.addGoal(g.getPriority(), g.getGoal()));
            ((Led) z.getNavigation()).rhc$again();
            return;
        }
        if (brain.wither != null) {
            RustAiWither.stop(z);
            brain.goals.forEach(g -> z.goalSelector.addGoal(g.getPriority(), g.getGoal()));
            brain.targets.forEach(g -> z.targetSelector.addGoal(g.getPriority(), g.getGoal()));
            ((Led) z.getNavigation()).rhc$again();
            return;
        }
        idle(brain);
        brain.goals.forEach(g -> z.goalSelector.addGoal(g.getPriority(), g.getGoal()));
        brain.targets.forEach(g -> z.targetSelector.addGoal(g.getPriority(), g.getGoal()));
        if (brain.door != null) z.level().destroyBlockProgress(z.getId(), brain.door, -1);
        z.setSpeed(0);
        z.setZza(0);
        z.setXxa(0);
        z.setAggressive(false);
        if (z instanceof net.minecraft.world.entity.monster.breeze.Breeze) RustAiHands.slid(z);
        if (z instanceof PolarBear bear) bear.setStanding(false);
        if (z instanceof AbstractSkeleton skeleton) {
            skeleton.stopUsingItem();
            skeleton.reassessWeaponGoal();
        } else if (z instanceof net.minecraft.world.entity.monster.Drowned d) {
            d.stopUsingItem();
            d.setSearchingForLand(false);
        } else if (z instanceof net.minecraft.world.entity.monster.Blaze blaze) ((io.github.realhumancraft.mixin.BlazeInvoker) blaze).rhc$charged(false);
        else if (z instanceof net.minecraft.world.entity.monster.Ghast ghast) ghast.setCharging(false);
        else if (z instanceof net.minecraft.world.entity.monster.Vex vex) vex.setIsCharging(false);
        else if (z instanceof Creeper creeper) creeper.setSwellDir(-1);
        else if (z instanceof Pillager pillager) lower(pillager);
        else if (z instanceof IronGolem golem && brain.offered != null) golem.offerFlower(false);
    }

    private static void idle(Brain brain) {
        brain.doing.forEach(net.minecraft.world.entity.ai.goal.Goal::stop);
        brain.doing.clear();
    }

    /** Whom it is after: for those with a brain that is a memory of it, and Mob.setTarget does nothing. */
    static void aim(Mob z, LivingEntity who) {
        if (!RustAiBrutes.is(z) && !RustAiHands.is(z)) z.setTarget(who);
        else z.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET, java.util.Optional.ofNullable(who));
    }

    static void fail(Mob z, String why) {
        var brain = BRAINS.get(z);
        if (brain != null) {
            // It stays Rust's: it stops, forgets what it was about and is asked again.
            halt(z, brain);
            idle(brain);
            brain.order = null;
            brain.state = IDLE;
            brain.asked = 0;
        }
        if (LOGGED.add(z.getUUID())) RealHumanCraft.LOG.warn("Rust AI failed for {} at {}, it is asked again: {}", id(z.getType()), z.blockPosition(), why);
    }

    /** Stands still; one that is only led stops by itself, see {@link #follow}. */
    private static void halt(Mob z, Brain brain) {
        if (brain.led()) return;
        z.getNavigation().stop();
        z.setSpeed(0);
        z.setZza(0);
        z.setXxa(0);
    }

    /** Sent there unless it has someone to chase; false if it is not Rust's to send. */
    static boolean go(Entity mob, Vec3 to) {
        var brain = BRAINS.get(mob);
        if (brain == null || !takesOrders(brain)) return false;
        order(brain, to, mob.level().getGameTime() + 200);
        return true;
    }

    /** A led mob walks by its navigation, but a farm animal's orders are told to Rust; see RustAiLand. */
    private static boolean takesOrders(Brain brain) {
        return !brain.led() || brain.land != null && brain.land.farm;
    }

    /** Walks a led mob somewhere by its own navigation. */
    static void send(Mob z, Brain brain, Vec3 to, double speed) {
        var navigation = z.getNavigation();
        // A finished way to the same place would be kept, and never walked again.
        if (navigation.isDone()) {
            navigation.stop();
            brain.lastGoal = null;
        }
        navigation.moveTo(to.x, to.y, to.z, speed);
    }

    private static void order(Brain brain, Vec3 to, long until) {
        brain.order = to;
        brain.orderUntil = until;
        brain.egg = null;
    }

    /** Runs off and looks for nobody for a while; false if it is not Rust's. */
    static boolean flee(Mob mob, Vec3 to) {
        var brain = BRAINS.get(mob);
        if (brain == null || !takesOrders(brain)) return false;
        brain.flees = mob.level().getGameTime() + 100;
        order(brain, to, brain.flees);
        return true;
    }

    /** Forgets where they were sent. */
    static void calm() {
        BRAINS.values().forEach(b -> b.order = null);
    }

    static void tick(MinecraftServer server) {
        long start = System.nanoTime();
        sync();
        if (Engine.Part.MIND.ready()) {
            if (!BRAINS.isEmpty()) walk(server);
            if (!WATCHERS.isEmpty()) show(server);
        } else BRAINS.forEach(RustAi::halt);
        nanos = System.nanoTime() - start;
    }

    private record Due(Mob z, Brain brain, double far) {}

    private static void walk(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        int tired = Cost.MIND.level;
        KNOCKING.clear();
        BRAINS.forEach((z, brain) -> {
            if (brain.state == AT_DOOR && brain.door != null) KNOCKING.merge(brain.door, 1, Integer::sum);
        });
        List<Due> due = new ArrayList<>();
        List<Mob> swimmers = new ArrayList<>(), pets = new ArrayList<>();
        int[] budget = {SENT_PER_TICK};
        BRAINS.forEach((z, brain) -> {
            double far = fullDetail ? 0 : Double.MAX_VALUE;
            for (var p : ((ServerLevel) z.level()).players()) far = Math.min(far, p.distanceToSqr(z));
            // Short of time, the far wait longer first.
            int every = far <= NEAR * NEAR ? (tired >= 3 ? 2 : 1) : far <= MIDDLE * MIDDLE ? 3 + tired : 20 << tired;
            boolean turn = (now + z.getId()) % every == 0;
            if (brain.led()) {
                if (brain.sea != null && (turn || brain.asked == 0) && !restrained(z)) {
                    swimmers.add(z);
                    see((ServerLevel) z.level(), z.position().add(-10, 0, -10), z.position().add(10, 0, 10), budget);
                }
                // Every other tick, as the game's goals.
                if (brain.land != null && (brain.land.asked() == 0 || turn && now - brain.land.asked() >= 2) && !restrained(z)) {
                    pets.add(z);
                    // Herds are large and slow: their surroundings are looked at every two seconds only.
                    if (!brain.land.farm || now - brain.seen >= 40) {
                        brain.seen = now;
                        see((ServerLevel) z.level(), z.position().add(-10, 0, -10), z.position().add(10, 0, 10), budget);
                    }
                }
                // A held farm animal stops once; whatever leads it after that is left to.
                if (brain.land != null && brain.land.farm && restrained(z)) RustAiLand.drop(z, brain);
                // Rust only hears of one that walks, so that an idle one costs next to nothing.
                if (!z.getNavigation().isDone() ? turn || !brain.told : brain.told) due.add(new Due(z, brain, far));
            } else if (turn || brain.asked == 0) due.add(new Due(z, brain, far));
        });
        if (!swimmers.isEmpty() && !RustAiSea.think(swimmers, now)) return;
        if (!pets.isEmpty() && !RustAiLand.think(pets, now)) return;
        due.sort(Comparator.comparingDouble((Due d) -> d.far).thenComparingInt(d -> d.z.getId()));
        if (due.size() > 2048) due.subList(2048, due.size()).clear();

        int room = HEAD + due.size() * IN;
        if (in.capacity() < room * 8) {
            in = Engine.buffer(room * 4);
            out = Engine.buffer(due.size() * OUT * 4);
        }
        var f = in.asDoubleBuffer();
        f.put(now).put(due.size());
        Vec3[] goals = new Vec3[due.size()];
        List<Integer> fighters = new ArrayList<>();
        for (int i = 0; i < due.size(); i++) {
            var z = due.get(i).z;
            var brain = due.get(i).brain;
            try {
                goals[i] = decide(z, brain, now);
                var foe = z.getTarget();
                if (goals[i] != null) see((ServerLevel) z.level(), z.position(), goals[i], budget);
                brain.mode = PASSIVE;
                if (fights(family(z.getType())) && !restrained(z)) {
                    // Cover and footing are looked for around it, whether it walks or not.
                    see((ServerLevel) z.level(), z.position(), foe == null ? z.position() : foe.position(), budget);
                    fighters.add(i);
                }
            } catch (RuntimeException e) {
                fail(z, e.toString());
            }
        }
        if (!fighters.isEmpty() && !tactics(due, fighters, goals, now)) return;
        for (int i = 0; i < due.size(); i++) {
            var d = due.get(i);
            var z = d.z;
            Vec3 goal = goals[i];
            d.brain.lastGoal = goal;
            d.brain.asked++;
            d.brain.told = goal != null;
            var level = (ServerLevel) z.level();
            boolean breaks = z instanceof Zombie zombie && zombie.canBreakDoors() && level.getDifficulty() == Difficulty.HARD && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                    // Piglins open them; see act().
                    || z instanceof net.minecraft.world.entity.monster.piglin.AbstractPiglin
                    // After someone behind a door, as pursue.rs says.
                    || z instanceof Zombie && d.brain.bashes > 0;
            f.put(z.getId()).put(level(level)).put(z.getX()).put(z.getY()).put(z.getZ()).put(z.getBbWidth()).put(z.getBbHeight())
                    .put((z.isInWater() ? WET : 0) | (z.horizontalCollision ? BLOCKED : 0) | (breaks ? BREAKS : 0) | (family(z.getType()) == Family.SPIDER ? CLIMBS : 0) | (z instanceof EnderMan || z instanceof SnowGolem || z.getType() == EntityType.BLAZE ? DRY : 0) | (z instanceof net.minecraft.world.entity.monster.Ghast || z instanceof net.minecraft.world.entity.animal.allay.Allay || z instanceof net.minecraft.world.entity.animal.Parrot || z instanceof net.minecraft.world.entity.animal.Bee || z instanceof net.minecraft.world.entity.boss.wither.WitherBoss ? FLIES : 0) | (z instanceof net.minecraft.world.entity.monster.Drowned || z instanceof net.minecraft.world.entity.animal.Turtle || z instanceof net.minecraft.world.entity.animal.frog.Frog ? DIVES : 0) | (z instanceof net.minecraft.world.entity.monster.Strider ? LAVAWALKS : 0) | (d.brain.sea != null ? DIVES | WATERONLY | SWIMS : 0) | (z instanceof net.minecraft.world.entity.animal.axolotl.Axolotl ? DIVES : 0) | (d.brain.paths || d.brain.land != null || z instanceof PolarBear || z instanceof net.minecraft.world.entity.monster.warden.Warden ? SWIMS : 0) | (z instanceof Zombie && d.brain.bashes >= 2 ? BASHES : 0))
                    .put(goal == null ? 0 : 1).put(goal == null ? 0 : goal.x).put(goal == null ? 0 : goal.y).put(goal == null ? 0 : goal.z);
        }
        int written = NativeEngine.aiTick(in, room, out, due.size() * OUT);
        if (written != due.size() * OUT) {
            broken(written);
            return;
        }
        var o = out.asDoubleBuffer();
        for (int i = 0; i < due.size(); i++) {
            var brain = due.get(i).brain;
            int at = i * OUT;
            brain.state = (int) o.get(at);
            brain.aim = new Vec3(o.get(at + 1), o.get(at + 2), o.get(at + 3));
            brain.jump = o.get(at + 4) > 0;
            brain.climb = o.get(at + 4) < 0;
            brain.looked = (int) o.get(at + 5);
        }
        for (var z : List.copyOf(BRAINS.keySet())) {
            var brain = BRAINS.get(z);
            try {
                if (brain.state == FAILED) fail(z, "its path search");
                else act(z, brain, now);
            } catch (RuntimeException e) {
                fail(z, e.toString());
            }
        }
    }

    /** Everyone stays Rust's and stands until it answers again. */
    static void broken(int code) {
        Engine.Part.MIND.failed(code);
        BRAINS.forEach(RustAi::halt);
    }

    /** What tactics.rs is told of each of these, and what it says; false if Rust failed. */
    private static boolean tactics(List<Due> due, List<Integer> fighters, Vec3[] goals, long now) {
        int room = 2 + fighters.size() * TAC_IN;
        if (tacIn.capacity() < room * 8) {
            tacIn = Engine.buffer(room * 4);
            tacOut = Engine.buffer(fighters.size() * TAC_OUT * 4);
        }
        var f = tacIn.asDoubleBuffer();
        f.put(now).put(fighters.size());
        for (int i : fighters) {
            var z = due.get(i).z;
            var brain = due.get(i).brain;
            var level = (ServerLevel) z.level();
            var family = family(z.getType());
            var foe = z.getTarget();
            var threat = threat(level, z, brain, family, now);
            boolean bow = z instanceof AbstractSkeleton && z.isHolding(s -> s.getItem() instanceof BowItem);
            boolean crossbow = z instanceof Pillager && z.isHolding(s -> s.getItem() instanceof CrossbowItem);
            int flags = z.onGround() ? GROUND : 0;
            if (foe != null) flags |= FOE | (z.getSensing().hasLineOfSight(foe) ? SEES : 0);
            if (bow) flags |= BOW | (Vitals.armHurt(z) || Vitals.armLost(z, z.getMainArm()) ? HURT_ARM : 0);
            if (bow && foe != null && (flags & SEES) != 0 && friendInWay(level, z, foe)) flags |= FRIEND;
            if (family == Family.SKELETON && z.getType() != EntityType.WITHER_SKELETON && level.isDay() && z.isOnFire()
                    && z.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) flags |= BURNS;
            if (crossbow) flags |= BOW | (loaded(z) ? LOADED : 0) | (Vitals.armHurt(z) || Vitals.armLost(z, z.getMainArm()) ? HURT_ARM : 0);
            if ((crossbow || family == Family.WITCH) && foe != null && (flags & SEES) != 0 && friendInWay(level, z, foe)) flags |= FRIEND;
            if (threat != null) flags |= THREAT;
            if (z instanceof Creeper c && c.getSwellDir() > 0 || z instanceof net.minecraft.world.entity.monster.Evoker e && e.isCastingSpell()) flags |= SWELLING;
            boolean hard = level.getDifficulty() == Difficulty.HARD;
            int interval = z.getType() == EntityType.BOGGED ? (hard ? 50 : 70) : hard ? 20 : 40;
            var at = foe != null ? foe.position() : Vec3.ZERO;
            var from = threat != null ? threat.position() : Vec3.ZERO;
            if (foe != null && z instanceof Raider) {
                Entity beside = null;
                for (var other : level.getEntitiesOfClass(Raider.class, z.getBoundingBox().inflate(1.5, 1, 1.5), o -> o != z && o.isAlive())) {
                    if (beside == null || other.distanceToSqr(z) < beside.distanceToSqr(z)) beside = other;
                }
                if (beside != null) {
                    flags |= CROWDED;
                    from = beside.position();
                }
                if (family == Family.VINDICATOR && !level.getEntitiesOfClass(Mob.class, foe.getBoundingBox().inflate(1.5), o -> o != z && o.isAlive() && o.getTarget() == foe).isEmpty()
                        && z.distanceToSqr(foe) > 4) flags |= ENGAGED;
            }
            if (family == Family.WITCH) interval = 60;
            // Of a bear: how long until its paw may come down.
            if (family == Family.BEAR) interval = (int) Math.max(0, brain.attacks - now);
            if (z instanceof net.minecraft.world.entity.monster.Drowned && z.isHolding(Items.TRIDENT)) flags |= BOW;
            if (family == Family.BLAZE || family == Family.GHAST) interval = (int) z.getAttributeValue(Attributes.FOLLOW_RANGE);
            if (family == Family.PHANTOM || family == Family.VEX) from = RustAiMore.anchor(z, brain);
            if (crossbow) interval = 20 + z.getRandom().nextInt(20);
            f.put(switch (family) { case SKELETON -> 0; case CREEPER -> 1; case PILLAGER -> 3; case VINDICATOR -> 4; case WITCH -> 5; case DROWNED -> 6; case PHANTOM -> 7; case BLAZE -> 8; case GHAST -> 9; case VEX -> 10; case EVOKER -> 11; case SNOWMAN -> 12; case BEAR -> 13; default -> 2; }).put(z.getId()).put(level(level)).put(z.getX()).put(z.getY()).put(z.getZ())
                    .put(z.getBbWidth()).put(z.getBbHeight()).put(at.x).put(at.y).put(at.z).put(foe == null ? 0 : foe.getYHeadRot()).put(flags)
                    .put(from.x).put(from.y).put(from.z).put(z.isUsingItem() || z instanceof Witch w && w.isDrinkingPotion() ? z.getTicksUsingItem() : -1).put(interval).put(brain.memory);
        }
        int written = NativeEngine.aiTactics(tacIn, room, tacOut, fighters.size() * TAC_OUT);
        if (written != fighters.size() * TAC_OUT) {
            broken(written);
            return false;
        }
        var o = tacOut.asDoubleBuffer();
        for (int n = 0; n < fighters.size(); n++) {
            int i = fighters.get(n), at = n * TAC_OUT;
            var brain = due.get(i).brain;
            brain.mode = (int) o.get(at);
            brain.to = new Vec3(o.get(at + 1), o.get(at + 2), o.get(at + 3));
            brain.speed = o.get(at + 4);
            brain.deed = (int) o.get(at + 5);
            o.get(at + 6, brain.memory);
            if (brain.mode == WALK) goals[i] = brain.to;
            else if (brain.mode != PASSIVE) goals[i] = null;
        }
        return true;
    }

    /** What it keeps away from: wolves for skeletons, cats for creepers. */
    private static Entity threat(ServerLevel level, Mob z, Brain brain, Family family, long now) {
        if (family == Family.EVOKER) return level.getNearestPlayer(TargetingConditions.forCombat().range(8), z, z.getX(), z.getEyeY(), z.getZ());
        if (family != Family.SKELETON && family != Family.CREEPER && family != Family.PHANTOM) return null;
        // A phantom breaks off its swoop for a cat much farther off.
        int near = family == Family.PHANTOM ? 16 : 6;
        if (brain.threat != null && (!brain.threat.isAlive() || brain.threat.distanceToSqr(z) > near * near)) brain.threat = null;
        if (brain.threat == null && (brain.asked < 2 || (now + z.getId()) % 5 == 0)) {
            var found = level.getEntitiesOfClass(net.minecraft.world.entity.PathfinderMob.class, z.getBoundingBox().inflate(near, near / 2, near),
                    e -> e.isAlive() && (family == Family.SKELETON ? e instanceof Wolf : e instanceof Cat || e instanceof Ocelot));
            if (!found.isEmpty()) brain.threat = found.getFirst();
        }
        return brain.threat;
    }

    private static boolean friendInWay(ServerLevel level, Mob z, LivingEntity foe) {
        var from = z.getEyePosition();
        var to = foe.getBoundingBox().getCenter();
        return !level.getEntities(z, new AABB(from, to).inflate(0.5),
                e -> e != foe && e instanceof Enemy && e.isAlive() && e.getBoundingBox().inflate(0.3).clip(from, to).isPresent()).isEmpty();
    }

    private static boolean fights(Family family) {
        return switch (family) { case ZOMBIE, ENDERMAN, GOLEM, SLIME, SILVERFISH, ENDERMITE, RAVAGER, SHULKER, ZOGLIN, HOGLIN, BRUTE, WARDEN, BREEZE, PIGLIN, ZOMBIFIED, GRAZER, PATHS, SEA, FARM, LAND -> false; default -> true; };
    }

    private static boolean loaded(Mob z) {
        return CrossbowItem.isCharged(z.getItemInHand(ProjectileUtil.getWeaponHoldingHand(z, i -> i instanceof CrossbowItem)));
    }

    private static void lower(Pillager p) {
        p.stopUsingItem();
        p.setChargingCrossbow(false);
    }

    static boolean restrained(Mob z) {
        return Vitals.down(z) || Vitals.out(z) || z.hasData(Grapple.GIVEN) || z.hasData(Grapple.BOUND) || Grapple.occupied(z) || Undead.bent(z) || Feast.feeding(z);
    }

    /** Where it wants to go, after looking around: someone to chase, where it was sent, or a whim. */
    private static Vec3 decide(Mob z, Brain brain, long now) {
        if (restrained(z)) return null;
        if (brain.led()) return destination(z, brain, now);
        var level = (ServerLevel) z.level();
        if (RustAiBrutes.is(z)) return RustAiBrutes.decide(level, z, brain, now);
        if (RustAiHands.is(z)) return RustAiHands.goal(z, brain, now);
        var target = z.getTarget();
        var family = family(z.getType());
        // A phantom seeks its prey far below, whatever its attribute says.
        double range = family == Family.PHANTOM ? Math.max(64, z.getAttributeValue(Attributes.FOLLOW_RANGE)) : z.getAttributeValue(Attributes.FOLLOW_RANGE);
        // A golem goes farther for whoever hurts its villagers; see guard.rs.
        if (family == Family.GOLEM) range = Math.max(32, range);
        if (target != null && (!target.isAlive() || !z.canAttack(target) || target.level() != level || z.distanceToSqr(target) > range * range)) {
            z.setTarget(target = null);
        }
        // Set from outside (an owner, a command) while out of sight: as long to find it as if just lost.
        if (target != brain.watched) {
            brain.watched = target;
            brain.seen = brain.sensed = now;
            brain.last = brain.heardAt = target == null ? null : target.position();
            brain.pursuing = false;
            brain.bashes = 0;
            brain.switchWithin = Float.MAX_VALUE;
        }
        if (z instanceof net.minecraft.world.entity.NeutralMob) {
            // Under universal anger, one blow of a player angers it and its kind at all of them: the game's own goal.
            for (var g : brain.targets) if (g.getGoal() instanceof ResetUniversalAngerTargetGoal<?> reset && reset.canUse()) reset.start();
        }
        // Whoever strikes it is turned on, and those around who have nothing to do join in.
        var by = z.getLastHurtByMob();
        if (z.getLastHurtByMobTimestamp() != brain.hurtStamp) {
            brain.hurtStamp = z.getLastHurtByMobTimestamp();
            // A zombie does not call zombified piglins, nor they it.
            boolean zombie = z instanceof Zombie && !(z instanceof ZombifiedPiglin);
            boolean raider = z instanceof Raider;
            // A snow golem turns on nobody for a blow, and a cub runs instead.
            if (by != null && !(z instanceof SnowGolem) && !(zombie && by instanceof Zombie) && !(raider && by instanceof Raider) && z.canAttack(by) && z.canAttackType(by.getType())) {
                z.setTarget(target = by);
                brain.seen = now;
                brain.flees = 0;
                if (z instanceof net.minecraft.world.entity.monster.Silverfish && brain.wake == 0) brain.wake = now + 20;
                // Only zombies, illagers and shulkers call their own to arms.
                for (var other : BRAINS.keySet()) {
                    if ((zombie && other instanceof Zombie && !(other instanceof ZombifiedPiglin) || family == Family.ZOMBIFIED && other instanceof ZombifiedPiglin
                            || family == Family.BEAR && ((PolarBear) z).isBaby() && other instanceof PolarBear p && !p.isBaby() || raider && !(z instanceof Witch) && other instanceof AbstractIllager
                            || family == Family.SHULKER && family(other.getType()) == Family.SHULKER) && other != z && other.level() == level && other.getTarget() == null && other.distanceToSqr(z) < range * range) other.setTarget(by);
                }
            }
        }
        // A golem looks about for who threatens its village, and hears its villagers cry out.
        if (z instanceof IronGolem golem && (now + z.getId()) % 5 == 0) {
            guard(level, golem, brain, now);
            target = z.getTarget();
        }
        // As the game's own, a spider in daylight loses interest.
        boolean bright = family == Family.SPIDER && z.getLightLevelDependentMagicValue() >= 0.5f;
        if (bright && target != null && z.getRandom().nextInt(100) == 0) z.setTarget(target = null);
        if (!bright && now >= brain.flees && (target == null || !(target instanceof net.minecraft.world.entity.player.Player)) && (now + z.getId()) % LOOKS == 0) {
            var found = look(level, z, range, target == null);
            if (found != null) {
                z.setTarget(target = found);
                brain.seen = now;
            }
        }
        if (family == Family.SHULKER) {
            // It never walks.
            if (target != null && z.getSensing().hasLineOfSight(target)) brain.seen = now;
            else if (target != null && now - brain.seen > FORGETS) z.setTarget(null);
            return null;
        }
        if (z instanceof PolarBear bear && (bear.isBaby() || bear.isOnFire())) {
            if (target != null) z.setTarget(null);
            return cub(bear, brain, now);
        }
        if (z instanceof net.minecraft.world.entity.monster.Ghast ghast) {
            if (target != null && z.getSensing().hasLineOfSight(target)) brain.seen = now;
            else if (target != null && now - brain.seen > FORGETS) z.setTarget(null);
            return RustAiMore.drift(ghast, brain, now);
        }
        // These fly and hop on their own; a way is only looked for towards prey.
        if (target != null) {
            boolean sees = z.getSensing().hasLineOfSight(target);
            if (sees) {
                brain.seen = now;
                brain.last = target.position();
            }
            if (family == Family.ZOMBIE) {
                // Behind a shut door they are not forgotten: see pursue.rs.
                if (!pursue(level, z, brain, target, now)) {
                    order(brain, brain.last != null ? brain.last : target.position(), now + 200);
                    z.setTarget(null);
                    brain.pursuing = false;
                    brain.bashes = 0;
                    return brain.order;
                }
                brain.order = null;
                // Unseen and unheard, it goes to where it saw them last; a sound or a scent leads it on to them.
                return sees || brain.sensed == now || brain.last == null ? target.position() : brain.last;
            }
            if (sees) brain.seen = now;
            else if (now - brain.seen > (family == Family.EVOKER ? 3 * FORGETS : FORGETS)) {
                order(brain, target.position(), now + 200);
                z.setTarget(null);
                return brain.order;
            }
            brain.order = null;
            // A snow golem's coming on and standing to throw are tactics.rs's.
            if (family == Family.BEAR) brain.speed = 1.25;
            return target.position();
        }
        if (family == Family.SNOWMAN || family == Family.BEAR) brain.speed = 1;
        if (brain.order != null && now < brain.orderUntil) return brain.order;
        brain.order = null;
        brain.egg = null;
        if (z instanceof Zombie && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && (now + z.getId()) % 100 == 0) {
            var egg = BlockPos.findClosestMatch(z.blockPosition(), 6, 3, at -> level.getBlockState(at).is(Blocks.TURTLE_EGG));
            if (egg.isPresent()) {
                order(brain, Vec3.atBottomCenterOf(egg.get()), now + 200);
                brain.egg = egg.get();
            }
        }
        if (brain.order == null && z instanceof net.minecraft.world.entity.monster.Drowned d && (now + z.getId()) % 20 == 0) {
            var to = RustAiMore.tide(level, d);
            if (to != null) order(brain, to, now + 200);
        }
        if (brain.order == null && z.getRandom().nextInt(120) == 0 && !z.isInWater() && z instanceof net.minecraft.world.entity.PathfinderMob walker && family != Family.VEX) {
            var to = z instanceof IronGolem golem ? patrol(level, golem) : LandRandomPos.getPos(walker, 10, 7);
            if (to != null) order(brain, to, now + 200);
            brain.rushing = false;
        }
        return brain.order;
    }

    /** Where a led mob's navigation is going. */
    private static Vec3 destination(Mob z, Brain brain, long now) {
        var path = z.getNavigation().getPath();
        if (path == null || path.isDone()) return null;
        var to = Vec3.atBottomCenterOf(path.getTarget());
        if (brain.lastGoal == null || brain.lastGoal.distanceToSqr(to) > 9) {
            brain.walkEnds = now;
            // Another place altogether: told of none for once, Rust looks anew at once and forgets the last one's end.
            if (brain.lastGoal != null) return null;
        }
        return to;
    }

    /** A cub runs when hurt, else keeps by a grown one; a grown one comes here only on fire. */
    private static Vec3 cub(PolarBear z, Brain brain, long now) {
        brain.speed = 1.25;
        var hurt = z.getLastDamageSource();
        if (hurt != null && hurt.is(net.minecraft.tags.DamageTypeTags.PANIC_CAUSES)) {
            brain.speed = 2;
            if (brain.order == null || now >= brain.orderUntil) {
                var to = DefaultRandomPos.getPos(z, 5, 4);
                if (to != null) order(brain, to, now + 40);
            }
            return brain.order;
        }
        PolarBear parent = null;
        for (var other : z.level().getEntitiesOfClass(PolarBear.class, z.getBoundingBox().inflate(8, 4, 8), b -> !b.isBaby())) {
            if (parent == null || z.distanceToSqr(other) < z.distanceToSqr(parent)) parent = other;
        }
        return z.isBaby() && parent != null && z.distanceToSqr(parent) >= 9 ? parent.position() : null;
    }

    /** Back into its village if it has left it, else about it, often to someone who lives there. */
    private static Vec3 patrol(ServerLevel level, IronGolem golem) {
        if (!level.isVillage(golem.blockPosition())) {
            var here = SectionPos.of(golem.blockPosition());
            var near = BehaviorUtils.findSectionClosestToVillage(level, here, 2);
            if (near != here) return DefaultRandomPos.getPosTowards(golem, 10, 7, Vec3.atBottomCenterOf(near.center()), Math.PI / 2);
        } else if (golem.getRandom().nextInt(3) == 0) {
            var people = level.getEntitiesOfClass(AbstractVillager.class, golem.getBoundingBox().inflate(32));
            if (!people.isEmpty()) return people.get(golem.getRandom().nextInt(people.size())).position();
        }
        return LandRandomPos.getPos(golem, 10, 7);
    }

    /** As the game's own: a player in sight first, then villagers, golems and hatchlings. */
    private static LivingEntity look(ServerLevel level, Mob z, double range, boolean any) {
        var sight = TargetingConditions.forCombat().range(range);
        var family = family(z.getType());
        // Its targets are guard()'s.
        if (z instanceof IronGolem) return null;
        if (z instanceof ZombifiedPiglin angry) return any ? level.getNearestPlayer(sight.selector(angry::isAngryAt), z, z.getX(), z.getEyeY(), z.getZ()) : null;
        if (z instanceof SnowGolem) {
            return any ? level.getNearestEntity(level.getEntitiesOfClass(Mob.class, z.getBoundingBox().inflate(range, 4, range), e -> e instanceof Enemy), sight, z, z.getX(), z.getEyeY(), z.getZ()) : null;
        }
        if (z instanceof PolarBear bear) {
            if (!any || bear.isBaby()) return null;
            // Anyone near while it has young, else who it is angry at, else foxes. The young are looked for only when somebody is near.
            var close = z.getBoundingBox().inflate(range / 2, 4, range / 2);
            LivingEntity player = level.getNearestPlayer(sight.selector(p -> bear.isAngryAt(p) || close.intersects(p.getBoundingBox())), z, z.getX(), z.getEyeY(), z.getZ());
            if (player != null && !bear.isAngryAt(player) && level.getEntitiesOfClass(PolarBear.class, z.getBoundingBox().inflate(8, 4, 8), PolarBear::isBaby).isEmpty()) player = null;
            return player != null ? player : level.getNearestEntity(level.getEntitiesOfClass(net.minecraft.world.entity.animal.Fox.class, z.getBoundingBox().inflate(range, 4, range)),
                    TargetingConditions.forCombat().range(range), z, z.getX(), z.getEyeY(), z.getZ());
        }
        if (z instanceof EnderMan) {
            // Players it leaves alone until stared at or struck; see enderman().
            return any ? level.getNearestEntity(level.getEntitiesOfClass(Endermite.class, z.getBoundingBox().inflate(range, 4, range)), sight, z, z.getX(), z.getEyeY(), z.getZ()) : null;
        }
        switch (family) {
            case PHANTOM, BLAZE, GHAST, VEX, SLIME, SILVERFISH, ENDERMITE -> {
                return any ? RustAiMore.look(level, z, family, family == Family.PHANTOM ? Math.max(64, range) : range) : null;
            }
            default -> {}
        }
        if (family == Family.SHULKER) {
            if (level.getDifficulty() == Difficulty.PEACEFUL) return null;
            // As the game's own: flattened along the face it sits on.
            var axis = ((net.minecraft.world.entity.monster.Shulker) z).getAttachFace().getAxis();
            var area = z.getBoundingBox().inflate(axis == net.minecraft.core.Direction.Axis.X ? 4 : range,
                    axis == net.minecraft.core.Direction.Axis.Y ? 4 : range, axis == net.minecraft.core.Direction.Axis.Z ? 4 : range);
            var near = level.getNearestPlayer(sight.selector(e -> area.intersects(e.getBoundingBox())), z, z.getX(), z.getEyeY(), z.getZ());
            if (near != null || !any || z.getTeam() == null) return near;
            return level.getNearestEntity(level.getEntitiesOfClass(Mob.class, area, e -> e instanceof Enemy), sight, z, z.getX(), z.getEyeY(), z.getZ());
        }
        var drowned = z instanceof net.minecraft.world.entity.monster.Drowned d ? d : null;
        if (drowned != null) sight.selector(e -> RustAiMore.prey(drowned, e));
        var player = level.getNearestPlayer(sight, z, z.getX(), z.getEyeY(), z.getZ());
        if (player != null || !any) return player;
        var box = z.getBoundingBox().inflate(range, 4, range);
        if (z instanceof Raider) {
            if (family == Family.WITCH) return null;
            var people = TargetingConditions.forCombat().range(range);
            if (family == Family.PILLAGER || family == Family.EVOKER) people.ignoreLineOfSight();
            LivingEntity one = level.getNearestEntity(level.getEntitiesOfClass(AbstractVillager.class, box, v -> !v.isBaby()), people, z, z.getX(), z.getEyeY(), z.getZ());
            return one != null ? one : level.getNearestEntity(level.getEntitiesOfClass(IronGolem.class, box), sight, z, z.getX(), z.getEyeY(), z.getZ());
        }
        if (family != Family.ZOMBIE && family != Family.DROWNED) {
            if (family == Family.CREEPER) return null;
            LivingEntity golem = level.getNearestEntity(level.getEntitiesOfClass(IronGolem.class, box), sight, z, z.getX(), z.getEyeY(), z.getZ());
            if (golem == null && family == Family.SKELETON) golem = level.getNearestEntity(level.getEntitiesOfClass(Turtle.class, box, t -> t.isBaby() && !t.isInWater()), sight, z, z.getX(), z.getEyeY(), z.getZ());
            if (golem == null && z.getType() == EntityType.WITHER_SKELETON) golem = level.getNearestEntity(level.getEntitiesOfClass(AbstractPiglin.class, box), sight, z, z.getX(), z.getEyeY(), z.getZ());
            return golem;
        }
        var through = TargetingConditions.forCombat().range(range).ignoreLineOfSight();
        LivingEntity found = level.getNearestEntity(level.getEntitiesOfClass(AbstractVillager.class, box), through, z, z.getX(), z.getEyeY(), z.getZ());
        if (found == null) found = level.getNearestEntity(level.getEntitiesOfClass(IronGolem.class, box), sight, z, z.getX(), z.getEyeY(), z.getZ());
        if (found == null) found = level.getNearestEntity(level.getEntitiesOfClass(Turtle.class, box, t -> t.isBaby() && !t.isInWater()), sight, z, z.getX(), z.getEyeY(), z.getZ());
        return found != null && drowned != null && !RustAiMore.prey(drowned, found) ? null : found;
    }

    private static void act(Mob z, Brain brain, long now) {
        // A led mob's own navigation moves it.
        if (brain.led()) {
            if (brain.land != null && brain.land.farm && !restrained(z)) RustAiLand.hands(z, brain);
            return;
        }
        var level = (ServerLevel) z.level();
        if (brain.state != AT_DOOR && brain.door != null) {
            level.destroyBlockProgress(z.getId(), brain.door, -1);
            brain.door = null;
            brain.doorWork = 0;
        }
        // A rope or a hand may be leading it by the game's own navigation.
        if (restrained(z)) {
            z.setXxa(0);
            if (z instanceof AbstractSkeleton) z.stopUsingItem();
            else if (z instanceof Creeper c) c.setSwellDir(-1);
            else if (z instanceof Pillager p) lower(p);
            else if (z instanceof Piglin p) {
                p.stopUsingItem();
                p.setChargingCrossbow(false);
            } else if (z instanceof PolarBear p) p.setStanding(false);
            else if (z instanceof net.minecraft.world.entity.monster.Drowned d) d.stopUsingItem();
            else if (z instanceof net.minecraft.world.entity.monster.Phantom p) ((io.github.realhumancraft.mixin.PhantomAccessor) p).rhc$flyTo(p.position());
            brain.starer = null;
            idle(brain);
            return;
        }
        if (z instanceof PolarBear) for (var g : brain.goals) if (g.getGoal() instanceof FloatGoal f && f.canUse()) f.tick();
        if (z instanceof net.minecraft.world.entity.monster.Evoker || z instanceof net.minecraft.world.entity.monster.Shulker) RustAiBrutes.hands(z, brain);
        if (z instanceof EnderMan enderman && enderman(level, enderman, brain)) return;
        if (z instanceof IronGolem golem && offers(level, golem, brain, now)) return;
        var target = z.getTarget();
        z.setAggressive(target != null);
        deed(z, brain, target);
        if (RustAiMore.fly(z, brain, target)) return;
        // Led on a leash: the game walks it then.
        if (z.isLeashed() && !z.getNavigation().isDone()) return;
        // A wits fighter holding back is moved by Clever's goal.
        if (Clever.waits(z)) return;
        if (!z.getNavigation().isDone()) z.getNavigation().stop();
        if (z instanceof net.minecraft.world.entity.monster.Shulker) return;
        if (z instanceof net.minecraft.world.entity.monster.Slime slime) {
            RustAiMore.hop(slime, brain, target, now);
            return;
        }
        if (z instanceof net.minecraft.world.entity.monster.Silverfish fish) {
            RustAiMore.silverfish(fish, brain, target, now);
            if (fish.isRemoved()) return;
        }
        if (brain.mode != STEP_TO) z.setXxa(0);
        // The game only lets a drowned swim up while it is after land.
        if (z instanceof net.minecraft.world.entity.monster.Drowned d && RustAiMore.swim(d, brain)) return;
        if (target != null && (brain.mode == STEP_TO || brain.mode == STAND)) {
            float want = (float) Math.toDegrees(Math.atan2(-(target.getX() - z.getX()), target.getZ() - z.getZ()));
            float yaw = Mth.approachDegrees(z.getYRot(), want, 15);
            z.setYRot(yaw);
            z.yBodyRot = yaw;
            if (brain.mode == STEP_TO) {
                double sin = Math.sin(Math.toRadians(yaw)), cos = Math.cos(Math.toRadians(yaw)), x = brain.to.x, dz = brain.to.z;
                z.getMoveControl().strafe((float) (0.7 * (-sin * x + cos * dz)), (float) (0.7 * (cos * x + sin * dz)));
            }
        } else if (z instanceof net.minecraft.world.entity.monster.Ravager && target != null && leaves(level, z, target)) {
            // Its way goes round leaves; it goes through them, and breaks them as it bumps into them.
            z.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1);
        } else if (brain.state == FOLLOW) {
            // The game climbs whatever is bumped into; only a way that goes up is meant to be climbed.
            if (z instanceof Spider spider && !brain.climb) spider.setClimbing(false);
            double dx = brain.aim.x - z.getX(), dz = brain.aim.z - z.getZ();
            if (dx * dx + dz * dz > 1e-5) z.getMoveControl().setWantedPosition(brain.aim.x, brain.aim.y, brain.aim.z, brain.speed * (target == null && !brain.rushing && (z instanceof AbstractIllager || z instanceof IronGolem) ? 0.6 : 1));
            if (brain.jump) z.getJumpControl().jump();
        } else if (brain.state == AT_DOOR) {
            var door = BlockPos.containing(brain.aim);
            var state = level.getBlockState(door);
            if (z instanceof net.minecraft.world.entity.monster.piglin.AbstractPiglin && state.getBlock() instanceof DoorBlock block) block.setOpen(z, level, state, door, true);
            else knock(level, z, brain, door);
        }
        else if (brain.state == ARRIVED && target == null && brain.egg == null) brain.order = null;
        if (brain.egg != null && z.position().distanceToSqr(Vec3.atBottomCenterOf(brain.egg)) < 2) stomp(level, z, brain);
        if (z instanceof net.minecraft.world.entity.monster.Ghast) {
            // It faces what it is after, else the way it drifts.
            var to = target != null ? target.position().subtract(z.position()) : z.getDeltaMovement();
            z.setYRot(Mth.approachDegrees(z.getYRot(), (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 10));
            z.yBodyRot = z.getYRot();
            return;
        }
        // Their looking and striking are their own behaviours'.
        if (z instanceof PolarBear bear && target == null) bear.setStanding(false);
        if (target == null || RustAiHands.is(z)) return;
        z.getLookControl().setLookAt(target, 30, 30);
        // When it throws is tactics.rs's; see deed().
        if (z instanceof SnowGolem) return;
        if (z instanceof PolarBear bear) {
            // Up on its hind legs just before the paw comes down, as the game's own goal.
            // When is tactics.rs's.
            boolean rears = brain.deed == REAR;
            if (rears && !bear.isStanding()) z.playSound(net.minecraft.sounds.SoundEvents.POLAR_BEAR_WARNING);
            bear.setStanding(rears && !(now >= brain.attacks && z.isWithinMeleeAttackRange(target)));
        }
        if (z instanceof net.minecraft.world.entity.monster.Drowned && z.isHolding(Items.TRIDENT)) return;
        if (z instanceof Creeper || z instanceof Witch || z instanceof net.minecraft.world.entity.monster.Evoker || z instanceof AbstractSkeleton && z.isHolding(s -> s.getItem() instanceof BowItem)
                || z instanceof Pillager && z.isHolding(s -> s.getItem() instanceof CrossbowItem)) return;
        if (now >= brain.attacks && z.isWithinMeleeAttackRange(target) && z.getSensing().hasLineOfSight(target)) {
            brain.attacks = now + (z instanceof net.minecraft.world.entity.monster.Zoglin || z instanceof net.minecraft.world.entity.monster.hoglin.Hoglin ? z.isBaby() ? 15 : 40 : HITS);
            z.swing(InteractionHand.MAIN_HAND);
            z.doHurtTarget(target);
        }
    }

    private static boolean leaves(ServerLevel level, Mob z, LivingEntity target) {
        if (!net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, z)) return false;
        var from = z.position().add(0, 0.5, 0);
        var hit = level.clip(new ClipContext(from, target.position().add(0, 0.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, z));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && level.getBlockState(hit.getBlockPos()).is(BlockTags.LEAVES);
    }

    /** Drawing, loosing, swelling and leaping, as tactics.rs last said. */
    private static void deed(Mob z, Brain brain, LivingEntity target) {
        if (z instanceof net.minecraft.world.entity.monster.Drowned || z instanceof net.minecraft.world.entity.monster.Blaze || z instanceof net.minecraft.world.entity.monster.Ghast) {
            RustAiMore.shoot(z, brain, target);
        } else if (z instanceof AbstractSkeleton s) {
            if (brain.deed == DRAW && !s.isUsingItem()) s.startUsingItem(ProjectileUtil.getWeaponHoldingHand(s, item -> item instanceof BowItem));
            else if (brain.deed == LOWER) s.stopUsingItem();
            else if (brain.deed == SHOOT && target != null && s.isUsingItem() && s.getTicksUsingItem() >= 20 && s.getSensing().hasLineOfSight(target)) {
                float power = BowItem.getPowerForTime(s.getTicksUsingItem());
                s.stopUsingItem();
                // The game shoots only from a hand with its own bow in it; a bow of another mod, or one let go of
                // with the arm that held it, would throw.
                if (!s.getItemInHand(ProjectileUtil.getWeaponHoldingHand(s, Items.BOW)).isEmpty()) s.performRangedAttack(target, power);
            }
        } else if (z instanceof Pillager p) {
            if (!p.isHolding(s -> s.getItem() instanceof CrossbowItem)) return;
            var hand = ProjectileUtil.getWeaponHoldingHand(p, i -> i instanceof CrossbowItem);
            if (brain.deed == DRAW && !p.isUsingItem()) {
                p.startUsingItem(hand);
                p.setChargingCrossbow(true);
            } else if (brain.deed == LOWER) lower(p);
            else if (p.isUsingItem() && p.getTicksUsingItem() >= CrossbowItem.getChargeDuration(p.getUseItem(), p)) {
                p.releaseUsingItem();
                p.setChargingCrossbow(false);
                brain.memory[0] = p.level().getGameTime() + 20;
            } else if (brain.deed == SHOOT && target != null && loaded(p) && p.hasLineOfSight(target)) p.performRangedAttack(target, 1);
        } else if (z instanceof SnowGolem golem) {
            if (brain.deed == SHOOT && target != null && z.getSensing().hasLineOfSight(target)) {
                golem.performRangedAttack(target, Mth.clamp(z.distanceTo(target) / 10, 0.1f, 1));
                // One throw for each word from Rust, however long until the next.
                brain.deed = 0;
            }
        } else if (z instanceof Witch w) {
            if (brain.deed == SHOOT && target != null && !w.isDrinkingPotion()) w.performRangedAttack(target, 1);
        } else if (z instanceof Creeper c) {
            c.setSwellDir(brain.deed == SWELL && target != null ? 1 : -1);
        } else if (brain.deed == LEAP && target != null && z.onGround()) {
            var v = z.getDeltaMovement();
            var to = new Vec3(target.getX() - z.getX(), 0, target.getZ() - z.getZ()).normalize().scale(0.4).add(v.x * 0.2, 0, v.z * 0.2);
            z.setDeltaMovement(to.x, z.getY() - target.getY() >= 2 ? 0.2 : 0.4, to.z);
            z.hasImpulse = true;
            brain.deed = 0;
        }
    }

    /** The stare, the chase and the carried block of the game's own goals; true while it stands rooted under a gaze. */
    private static boolean enderman(ServerLevel level, EnderMan z, Brain brain) {
        var target = z.getTarget();
        var random = z.getRandom();
        if (target == null) {
            if (brain.starer != null && (!brain.starer.isAlive() || !z.isLookingAtMe(brain.starer))) brain.starer = null;
            if (brain.starer == null) {
                var found = level.getNearestPlayer(TargetingConditions.forCombat().range(z.getAttributeValue(Attributes.FOLLOW_RANGE))
                        .selector(p -> z.isLookingAtMe((Player) p) || z.isAngryAt(p)), z);
                if (found != null) {
                    brain.starer = found;
                    brain.stare = 5;
                    z.setBeingStaredAt();
                }
            } else {
                z.getLookControl().setLookAt(brain.starer, 10, 10);
                if (--brain.stare <= 0) {
                    z.setTarget(brain.starer);
                    brain.seen = level.getServer().overworld().getGameTime();
                    brain.starer = null;
                }
            }
        }
        boolean griefs = net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, z);
        if (griefs && z.getCarriedBlock() == null && random.nextInt(20) == 0) takeBlock(level, z);
        else if (griefs && z.getCarriedBlock() != null && random.nextInt(2000) == 0) leaveBlock(level, z);
        if (!(target instanceof Player player)) {
            brain.away = 0;
            return false;
        }
        double far = player.distanceToSqr(z);
        if (z.isLookingAtMe(player)) {
            brain.away = 0;
            if (far < 16) z.teleport();
            else if (far <= 256) {
                z.setXxa(0);
                z.getNavigation().stop();
                z.getLookControl().setLookAt(player.getX(), player.getEyeY(), player.getZ());
                return true;
            }
        } else if (far > 256 && brain.away++ >= 30 && z.teleportTowards(player)) brain.away = 0;
        return false;
    }

    private static void takeBlock(ServerLevel level, EnderMan z) {
        var random = z.getRandom();
        var at = new BlockPos(Mth.floor(z.getX() - 2 + random.nextDouble() * 4), Mth.floor(z.getY() + random.nextDouble() * 3), Mth.floor(z.getZ() - 2 + random.nextDouble() * 4));
        var state = level.getBlockState(at);
        var from = new Vec3(z.getBlockX() + 0.5, at.getY() + 0.5, z.getBlockZ() + 0.5);
        var seen = level.clip(new ClipContext(from, Vec3.atCenterOf(at), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, z)).getBlockPos().equals(at);
        if (!seen || !state.is(BlockTags.ENDERMAN_HOLDABLE)) return;
        level.removeBlock(at, false);
        level.gameEvent(GameEvent.BLOCK_DESTROY, at, GameEvent.Context.of(z, state));
        z.setCarriedBlock(state.getBlock().defaultBlockState());
    }

    private static void leaveBlock(ServerLevel level, EnderMan z) {
        var random = z.getRandom();
        var at = new BlockPos(Mth.floor(z.getX() - 1 + random.nextDouble() * 2), Mth.floor(z.getY() + random.nextDouble() * 2), Mth.floor(z.getZ() - 1 + random.nextDouble() * 2));
        var below = at.below();
        var under = level.getBlockState(below);
        var carried = Block.updateFromNeighbourShapes(z.getCarriedBlock(), level, at);
        if (!level.getBlockState(at).isAir() || under.isAir() || under.is(Blocks.BEDROCK) || under.is(net.neoforged.neoforge.common.Tags.Blocks.ENDERMAN_PLACE_ON_BLACKLIST)
                || !under.isCollisionShapeFullBlock(level, below) || !carried.canSurvive(level, at) || !level.getEntities(z, new AABB(at)).isEmpty()
                || net.neoforged.neoforge.event.EventHooks.onBlockPlace(z, net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, below), net.minecraft.core.Direction.UP)) return;
        level.setBlock(at, carried, 3);
        level.gameEvent(GameEvent.BLOCK_PLACE, at, GameEvent.Context.of(z, carried));
        z.setCarriedBlock(null);
    }

    /** By day and now and then, a golem holds a poppy out to a villager, as the game's own. */
    private static boolean offers(ServerLevel level, IronGolem golem, Brain brain, long now) {
        if (brain.offered == null) {
            if (golem.getTarget() != null || !level.isDay() || golem.getRandom().nextInt(8000) != 0) return false;
            brain.offered = level.getNearestEntity(level.getEntitiesOfClass(AbstractVillager.class, golem.getBoundingBox().inflate(6, 2, 6)),
                    TargetingConditions.forNonCombat().range(6), golem, golem.getX(), golem.getY(), golem.getZ());
            if (brain.offered == null) return false;
            brain.offers = now + 400;
            golem.offerFlower(true);
        }
        if (now >= brain.offers || golem.getTarget() != null || !brain.offered.isAlive()) {
            golem.offerFlower(false);
            brain.offered = null;
            return false;
        }
        golem.setXxa(0);
        golem.getNavigation().stop();
        golem.getLookControl().setLookAt(brain.offered, 30, 30);
        return true;
    }

    /**
     * Banging at a shut door until it gives way. How fast is pursue.rs's: twelve seconds for one zombie at a wooden door
     * on hard, longer on easier ones and far longer for iron, faster with others at it. One not after anybody keeps the
     * game's rule: wooden doors, twelve seconds.
     */
    private static void knock(ServerLevel level, Mob z, Brain brain, BlockPos at) {
        var door = level.getBlockState(at);
        if (!(door.getBlock() instanceof DoorBlock) || door.getValue(DoorBlock.OPEN)) return;
        boolean iron = !door.is(BlockTags.WOODEN_DOORS);
        if (!at.equals(brain.door)) brain.doorWork = 0;
        brain.door = at;
        z.getLookControl().setLookAt(Vec3.atCenterOf(at));
        if (z.getRandom().nextInt(20) == 0) {
            level.levelEvent(iron ? 1020 : 1019, at, 0);
            z.swing(InteractionHand.MAIN_HAND);
        }
        double rate = brain.doorRate > 0 ? brain.doorRate : iron ? 0 : 1.0 / BREAKING;
        brain.doorWork += rate;
        level.destroyBlockProgress(z.getId(), at, Math.min(9, (int) (brain.doorWork * 10)));
        if (brain.doorWork >= 1 && net.neoforged.neoforge.common.CommonHooks.canEntityDestroy(level, at, z)) {
            level.removeBlock(at, false);
            level.levelEvent(1021, at, 0);
            level.levelEvent(2001, at, Block.getId(door));
            brain.doorWork = 0;
        }
    }

    /** Whether a zombie keeps after someone it may not see; false when it gives up. See pursue.rs. */
    private static boolean pursue(ServerLevel level, Mob z, Brain brain, LivingEntity target, long now) {
        float bleeds = 0;
        for (var e : Injuries.of(target).entrySet()) if (e.getKey().endsWith(".bleed")) bleeds += e.getValue();
        double moved = brain.heardAt == null ? 0 : target.position().distanceTo(brain.heardAt);
        brain.heardAt = target.position();
        float loud = target.isSprinting() || target.swinging ? 1 : moved > 0.05 ? Undead.loudness(target) : 0;
        int lying = target.isSleeping() ? 3 : Prone.flat(target) ? 2 : target.isShiftKeyDown() ? 1 : 0;
        int door = 0;
        if (brain.door != null) {
            var state = level.getBlockState(brain.door);
            door = !(state.getBlock() instanceof DoorBlock) ? 0 : state.is(BlockTags.WOODEN_DOORS) ? 1 : 2;
        }
        int others = brain.door == null ? 0 : Math.max(0, KNOCKING.getOrDefault(brain.door, 1) - 1);
        boolean griefs = net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, z);
        var f = PURSUE_IN.asFloatBuffer();
        f.put(now - brain.seen).put(now - brain.sensed).put(z.distanceTo(target)).put(loud).put(Math.min(1, bleeds)).put(lying)
                .put(door).put(others).put(level.getDifficulty().getId()).put(griefs ? 1 : 0);
        int written = NativeEngine.mindPursue(PURSUE_IN, PURSUER, PURSUE_ANSWER, PURSUE_OUT);
        if (written != PURSUE_OUT) {
            Engine.Part.MIND.failed(written);
            // Resting: it keeps to what it was at for as long as before.
            return now - brain.seen <= FORGETS;
        }
        var o = PURSUE_ANSWER.asFloatBuffer();
        boolean keep = o.get(0) > 0;
        if (o.get(1) > 0) brain.sensed = now;
        brain.bashes = keep ? (int) o.get(2) : 0;
        brain.doorRate = o.get(3);
        brain.switchWithin = o.get(4);
        brain.pursuing = keep;
        return keep;
    }

    /** Whether a zombie after someone else may turn to this one: only someone close while it can't see its prey. */
    static boolean mayTurnTo(Mob z, LivingEntity other) {
        var brain = BRAINS.get(z);
        var now = z.getTarget();
        return brain == null || now == null || now == other || !brain.pursuing || z.distanceTo(other) <= brain.switchWithin;
    }

    /** Whom a golem goes for, and where it runs when a villager is hurt: see guard.rs. */
    private static void guard(ServerLevel level, IronGolem golem, Brain brain, long now) {
        var box = golem.getBoundingBox().inflate(32, 8, 32);
        List<LivingEntity> foes = new ArrayList<>();
        List<Boolean> afterVillagers = new ArrayList<>(), villains = new ArrayList<>();
        var current = golem.getTarget();
        // Villagers hurt lately: their cries, and who hurt them.
        List<float[]> cries = new ArrayList<>();
        Set<LivingEntity> attackers = new HashSet<>();
        for (var villager : level.getEntitiesOfClass(AbstractVillager.class, golem.getBoundingBox().inflate(48, 12, 48), v -> v.isAlive() && v.getLastHurtByMob() != null)) {
            int ago = villager.tickCount - villager.getLastHurtByMobTimestamp();
            if (ago < 0 || ago >= 200 || cries.size() >= MOST_CRIES) continue;
            cries.add(new float[] {(float) villager.getX(), (float) villager.getY(), (float) villager.getZ(), ago});
            var by = villager.getLastHurtByMob();
            if (!(by instanceof Player) && by != golem && by.isAlive() && golem.canAttack(by)) attackers.add(by);
        }
        for (var mob : level.getEntitiesOfClass(Mob.class, box, e -> e.isAlive() && (e instanceof Enemy && !(e instanceof Creeper) || attackers.contains(e)) && golem.canAttack(e))) {
            if (foes.size() >= MOST_FOES) break;
            foes.add(mob);
            afterVillagers.add(attackers.contains(mob) || mob.getTarget() instanceof AbstractVillager || mob.getTarget() instanceof IronGolem);
            villains.add(false);
        }
        // Who the village holds against, and who angered it: players it may fight.
        if (golem.canAttackType(EntityType.PLAYER)) {
            for (var player : level.getEntitiesOfClass(Player.class, box, p -> p.isAlive() && golem.canAttack(p))) {
                boolean villain = golem.isAngryAt(player);
                if (!villain && !golem.isPlayerCreated()) {
                    for (var villager : level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, golem.getBoundingBox().inflate(10, 8, 10))) {
                        if (villager.getPlayerReputation(player) <= -100) villain = true;
                    }
                }
                if (!villain && player != current || foes.size() >= MOST_FOES) continue;
                foes.add(player);
                afterVillagers.add(false);
                villains.add(villain);
            }
        }
        if (current != null && current.isAlive() && !foes.contains(current) && foes.size() < MOST_FOES) {
            foes.add(current);
            afterVillagers.add(false);
            villains.add(false);
        }
        var f = GUARD_IN.asFloatBuffer();
        f.put((float) golem.getX()).put((float) golem.getY()).put((float) golem.getZ()).put(foes.size()).put(cries.size());
        for (int i = 0; i < foes.size(); i++) {
            var foe = foes.get(i);
            f.put((float) foe.getX()).put((float) foe.getY()).put((float) foe.getZ()).put(afterVillagers.get(i) ? 1 : 0).put(villains.get(i) ? 1 : 0).put(foe == current ? 1 : 0);
        }
        for (var cry : cries) f.put(cry);
        int used = GUARD_HEAD + foes.size() * GUARD_FOE + cries.size() * GUARD_CRY;
        int written = NativeEngine.mindGuard(GUARD_IN, used, GUARD_ANSWER, GUARD_OUT);
        if (written != GUARD_OUT) {
            Engine.Part.MIND.failed(written);
            return;
        }
        var o = GUARD_ANSWER.asFloatBuffer();
        int pick = (int) o.get(0);
        if (pick >= 0 && pick < foes.size()) {
            var foe = foes.get(pick);
            if (foe != current) {
                golem.setTarget(foe);
                brain.watched = foe;
                brain.seen = brain.sensed = now;
            }
            brain.rushing = true;
        } else if (o.get(1) > 0) {
            order(brain, new Vec3(o.get(2), o.get(3), o.get(4)), now + 100);
            brain.rushing = true;
        } else if (current == null) brain.rushing = false;
    }

    private static void stomp(ServerLevel level, Mob z, Brain brain) {
        if (!level.getBlockState(brain.egg).is(Blocks.TURTLE_EGG)) {
            brain.egg = null;
            brain.order = null;
            return;
        }
        if (z.onGround() && z.getRandom().nextInt(6) == 0) z.getJumpControl().jump();
        if (++brain.stomping >= 60) {
            level.destroyBlock(brain.egg, false, z);
            brain.stomping = 0;
        }
    }

    // --- What Rust knows of the blocks ------------------------------------

    static int level(ServerLevel level) {
        return LEVELS.computeIfAbsent(level.dimension(), k -> LEVELS.size());
    }

    /** Sends what is missing of the box around the way from here to there. */
    private static void see(ServerLevel level, Vec3 from, Vec3 to, int[] budget) {
        var near = new Vec3(Math.clamp(to.x, from.x - 48, from.x + 48), Math.clamp(to.y, from.y - 24, from.y + 24), Math.clamp(to.z, from.z - 48, from.z + 48));
        var low = BlockPos.containing(Math.min(from.x, near.x) - 6, Math.min(from.y, near.y) - 5, Math.min(from.z, near.z) - 6);
        var high = BlockPos.containing(Math.max(from.x, near.x) + 6, Math.max(from.y, near.y) + 4, Math.max(from.z, near.z) + 6);
        int id = level(level);
        for (int x = low.getX() >> 4; x <= high.getX() >> 4; x++) {
            for (int z = low.getZ() >> 4; z <= high.getZ() >> 4; z++) {
                for (int y = low.getY() >> 4; y <= high.getY() >> 4; y++) {
                    var key = new Section(id, SectionPos.asLong(x, y, z));
                    // Reading it also keeps it from being the next to go.
                    if (SENT.get(key) != null || budget[0] <= 0) continue;
                    var chunk = level.getChunkSource().getChunkNow(x, z);
                    if (chunk == null) continue;
                    budget[0]--;
                    send(level, chunk, id, x, y, z);
                    SENT.put(key, true);
                    if (SENT.size() > MOST_SECTIONS) {
                        var old = SENT.keySet().iterator().next();
                        SENT.remove(old);
                        NativeEngine.aiForget(old.level, SectionPos.x(old.at), SectionPos.y(old.at), SectionPos.z(old.at));
                    }
                }
            }
        }
    }

    private static void send(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk, int id, int x, int y, int z) {
        int index = chunk.getSectionIndexFromSectionY(y);
        var section = index >= 0 && index < chunk.getSectionsCount() ? chunk.getSection(index) : null;
        boolean air = section == null || section.hasOnlyAir();
        var at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 4096; i++) {
            byte kind = 0;
            if (!air) {
                var state = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
                if (!state.isAir()) {
                    at.set((x << 4) + (i & 15), (y << 4) + (i >> 8), (z << 4) + (i >> 4 & 15));
                    kind = blockClass(level, at, state);
                }
            }
            BLOCKS.put(i, kind);
        }
        int sent = NativeEngine.aiSection(id, x, y, z, BLOCKS);
        if (sent < 0) broken(sent);
    }

    /** shortcut: one class per state, though a few shapes differ a little from place to place. */
    static byte blockClass(ServerLevel level, BlockPos at, BlockState state) {
        var known = CLASSES.get(state);
        if (known == null) CLASSES.put(state, known = classify(level, at, state));
        return known;
    }

    /** The game's own path types tell what hurts, so blocks of other mods count too. */
    private static final class Types extends WalkNodeEvaluator {
        static PathType of(ServerLevel level, BlockPos at) {
            return getPathTypeFromState(level, at);
        }
    }

    private static byte classify(ServerLevel level, BlockPos at, BlockState state) {
        var type = Types.of(level, at);
        if (type == PathType.LAVA || state.getFluidState().is(FluidTags.LAVA)) return of(LAVA, 0);
        if (type == PathType.DAMAGE_FIRE || type == PathType.DAMAGE_OTHER || type == PathType.DAMAGE_CAUTIOUS || type == PathType.POWDER_SNOW) return of(HURT, 0);
        var shape = state.getCollisionShape(level, at);
        boolean opens = state.hasProperty(BlockStateProperties.OPEN);
        if (opens && state.getValue(BlockStateProperties.OPEN) && (state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS) || state.is(BlockTags.FENCE_GATES))) return of(OPEN, 0);
        if (state.is(BlockTags.DOORS)) return of(state.is(BlockTags.WOODEN_DOORS) ? DOOR : LOCKED, 8);
        if (state.is(BlockTags.CLIMBABLE)) return of(CLIMB, 0);
        if (shape.isEmpty()) return of(state.getFluidState().is(FluidTags.WATER) ? WATER : PASS, 0);
        double top = shape.max(net.minecraft.core.Direction.Axis.Y);
        if (top > 1) return of(TALL, 12);
        // Nine eighths marks grass, see nav.rs: as high as eight.
        if (state.is(Blocks.GRASS_BLOCK)) return of(SOLID, 9);
        return of(state.getBlock() instanceof StairBlock ? STAIR : SOLID, (int) Math.ceil(top * 8));
    }

    private static byte of(int kind, int eighths) {
        return (byte) (kind << 4 | eighths);
    }

    /** Called for every block that changes on the server. */
    public static void changed(ServerLevel level, BlockPos at, BlockState state) {
        if (SENT.isEmpty()) return;
        var id = LEVELS.get(level.dimension());
        if (id == null || !SENT.containsKey(new Section(id, SectionPos.asLong(at))) || !level.getServer().isSameThread()) return;
        int told = NativeEngine.aiBlock(id, at.getX(), at.getY(), at.getZ(), blockClass(level, at, state) & 0xff);
        if (told < 0) broken(told);
    }

    static void unload(ServerLevel level, net.minecraft.world.level.ChunkPos chunk) {
        var id = LEVELS.get(level.dimension());
        if (id == null) return;
        for (int y = level.getMinSection(); y < level.getMaxSection(); y++) {
            if (SENT.remove(new Section(id, SectionPos.asLong(chunk.x, y, chunk.z))) != null) NativeEngine.aiForget(id, chunk.x, y, chunk.z);
        }
    }

    static int sections() {
        return SENT.size();
    }

    // --- The view for operators --------------------------------------------

    /** The way still ahead of a mob. */
    static List<Vec3> way(Mob z) {
        int n = NativeEngine.aiPath(z.getId(), POINTS, 192);
        List<Vec3> way = new ArrayList<>();
        var f = POINTS.asDoubleBuffer();
        for (int i = 0; i + 2 < n; i += 3) way.add(new Vec3(f.get(i), f.get(i + 1), f.get(i + 2)));
        return way;
    }

    /** Ways as sparks, and in the bar above the items what the mob being looked at is about. */
    private static void show(MinecraftServer server) {
        if (server.getTickCount() % 5 != 0) return;
        for (var id : WATCHERS) {
            var player = server.getPlayerList().getPlayer(id);
            if (player == null) continue;
            Mob looked = null;
            double best = 0.9;
            for (var z : BRAINS.keySet()) {
                if (z.level() != player.level() || z.distanceToSqr(player) > 32 * 32) continue;
                for (var at : way(z)) player.serverLevel().sendParticles(player, ParticleTypes.END_ROD, false, at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
                double facing = z.getEyePosition().subtract(player.getEyePosition()).normalize().dot(player.getViewVector(1));
                if (facing > best) {
                    best = facing;
                    looked = z;
                }
            }
            if (looked == null) continue;
            var b = BRAINS.get(looked);
            var target = looked.getTarget();
            String goal = target != null ? "chase " + target.getName().getString() + (looked.getSensing().hasLineOfSight(target) ? " (seen)" : " (not seen)")
                    : b.egg != null ? "egg" : b.order != null ? "go " + BlockPos.containing(b.order).toShortString() : "idle";
            String state = new String[] {"stand", "walk", "door", "there", "failed", "no way"}[b.state];
            player.displayClientMessage(Component.literal(goal + " | " + state + " | way " + way(looked).size() + ", searched " + b.looked
                    + " | " + BRAINS.size() + " mobs " + nanos / 1000 + " us, " + SENT.size() + " sections"), true);
        }
    }

    private RustAi() {}
}
