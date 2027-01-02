package io.github.realhumancraft;

import java.util.HashMap;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.BlockTags;
import io.netty.buffer.ByteBuf;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/** Zombies: Rust decides what each one does, this carries it out, and their bites infect. */
public final class Undead {
    /** Ticks between two thinks, and how the acts are numbered; must match native/mind/src/zombie.rs. */
    private static final int EVERY = 5, HEAD = 7, ZOMBIE = 15 + UvLight.LIGHTS * UvLight.LIGHT, TARGET = 7, SCENT = 7, OUT = 10;
    private static final int WANDER = 0, CHASE = 1, GRAB = 2, BITE = 3, EAT = 5, SHELTER = 6, RECOIL = 7;
    /** What a zombie's hands last did against the light (zombie.rs: 1 over the face, 2 groping), and when it was shown. */
    private record Hands(int what, long since) {}
    private static final Map<Zombie, Hands> HANDS = new WeakHashMap<>();
    /** Ticks between two showings of the same. */
    private static final int HANDS_AGAIN = 24;
    /** Dazzled more than this, a zombie sees nothing (BLIND in tuning.rs). */
    static final float BLIND = 0.5f;
    /** How dazzled each zombie was at its last think, whether the sun may burn it, and the shade it last found. */
    private static final Map<Zombie, Float> GLARE = new WeakHashMap<>();
    private static final Set<Zombie> BURNS = java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private record Shade(Vec3 at, long until) {}
    private static final Map<Zombie, Shade> SHADE = new WeakHashMap<>();
    /** Ticks a found shade is kept, and how far it is looked for. */
    private static final int SHADE_KEPT = 60, SHADE_FAR = 12;
    /** Presses of sneak that break a hold, and ticks before the same zombie can hold again. */
    private static final int STRUGGLES = 3, LET_GO = 40;
    /** Ticks in which washing a bite still helps, and the chance when it is washed at once. */
    private static final int WASHABLE = 1200;
    private static final float WASH_HELPS = 0.8f;
    /** Ticks a loud noise draws them, and blocks it carries. */
    private static final int ECHOES = 600, LOUD = 48, CARRION = 20;
    /** Ticks between two looks at hurt mobs and at whether a horde gathers. */
    private static final int MOOD = 20, GATHER = 600;
    /** Blocks that count as one area, and zombies in it from which no horde joins. */
    private static final int AREA = 48, HORDE_ROOM = 5;
    /** Ticks the serum guards. */
    private static final int GUARDS = 6000;
    private static final Map<LivingEntity, Long> GUARDED = new WeakHashMap<>();
    /** Ticks a sleeper stays lying after the blow, then takes to get up. */
    private static final int STARTLED = 16, GETS_UP = 36;
    /** Ticks a fresh corpse lies before it rises, and the ticks the new one takes to its feet. */
    static final int RISES_AFTER = 100, RISES_SPREAD = 200, RISING = 56;
    /** Blocks from the neck of a sleeper to where the zombie stands. */
    private static final double BEDSIDE = 0.9;
    private static final String MAULED = "vital.mauled";
    private static final String[] BITTEN = {"neck", "left_upper_arm", "right_upper_arm", "left_forearm", "right_forearm"};

    private static final class Hold {
        LivingEntity victim;
        int thinks, presses;
        long free;
        boolean down;
    }

    private record Noise(ServerLevel level, Vec3 at, long until) {}

    private record Fresh(long time, int bites) {}

    private static final Map<LivingEntity, Long> ABED = new WeakHashMap<>(), STILL = new java.util.HashMap<>();
    /** shortcut: forgotten when the world is closed, the corpse then stays a corpse; save it on the body if that matters. */
    private static final Map<Villager, Long> DEAD = new java.util.LinkedHashMap<>();
    private static final Map<Zombie, Hold> HOLDS = new WeakHashMap<>();
    private static final Set<ServerPlayer> GRIPPED = new HashSet<>();
    private static final Map<LivingEntity, Fresh> UNWASHED = new WeakHashMap<>();
    private static final List<Noise> NOISES = new ArrayList<>();
    /** Set for the length of one bite, so the blow knows what it is. */
    static Zombie biting;
    private static ByteBuffer in = Engine.buffer(1024), out = Engine.buffer(1024);
    static double micros;

    static void clear() {
        HOLDS.clear();
        GRIPPED.clear();
        UNWASHED.clear();
        GUARDED.clear();
        ABED.clear();
        STILL.clear();
        DEAD.clear();
        NOISES.clear();
        STOOD.clear();
        GLARE.clear();
        BURNS.clear();
        HANDS.clear();
        UvLight.clear();
        SHADE.clear();
        Smells.clear();
        Paths.HEADING.clear();
        RustAi.calm();
    }

    /** Explosions, and later gunshots, draw them from far off. */
    static void noise(ServerLevel level, Vec3 at) {
        noise(level, at, ECHOES);
    }

    /** A smaller sound, such as a thrown stone, is forgotten sooner. */
    static void noise(ServerLevel level, Vec3 at, int ticks) {
        // The newest is what they turn to.
        if (NOISES.size() >= 16) NOISES.removeFirst();
        NOISES.add(new Noise(level, at, level.getGameTime() + ticks));
    }

    private record Stood(Vec3 at, long time) {}

    private static final Map<LivingEntity, Stood> STOOD = new WeakHashMap<>();

    /** How loud someone's steps have been since the last think, 0 to 1 of how far a zombie hears at all. */
    private static float heard(LivingEntity body, long now) {
        var last = STOOD.put(body, new Stood(body.position(), now));
        if (last == null || now <= last.time || now - last.time > 40) return 0;
        double pace = Math.hypot(body.getX() - last.at.x, body.getZ() - last.at.z) / (now - last.time);
        return pace < 0.015 || !body.onGround() && !body.isInWater() ? 0 : loudness(body);
    }

    /** What one step of this body sounds like, on what is under it and with what is on it. */
    static float loudness(LivingEntity body) {
        var level = body.level();
        var at = body.blockPosition();
        var under = level.getBlockState(at);
        // A carpet lies in the space of the feet.
        if (!under.is(BlockTags.WOOL_CARPETS)) under = level.getBlockState(at = body.getOnPos());
        var sound = under.getSoundType(level, at, body);
        float ground = body.isInWater() || under.is(Blocks.GRAVEL) || under.is(BlockTags.LEAVES) || sound == SoundType.WOOD || sound == SoundType.LADDER ? 1 : 0.6f;
        boolean soft = !body.isInWater() && (under.is(BlockTags.WOOL_CARPETS) || under.is(BlockTags.WOOL) || under.is(BlockTags.DIRT));
        boolean creeps = body.isShiftKeyDown() || Prone.flat(body);
        // Soft ground swallows a careful step altogether, and only muffles an upright one.
        float loud = soft ? creeps ? 0.02f : 0.3f : ground * (creeps ? 0.4f : 0.75f);
        for (var piece : body.getArmorSlots()) {
            if (piece.getItem() instanceof ArmorItem a && (a.getMaterial() == ArmorMaterials.IRON || a.getMaterial() == ArmorMaterials.GOLD
                    || a.getMaterial() == ArmorMaterials.CHAIN || a.getMaterial() == ArmorMaterials.NETHERITE)) loud += 0.04f;
        }
        var gait = Gait.of(body);
        loud += 0.2f * Math.max(gait.right(), gait.left()) + (Vitals.get(body, "vital.oxygen") > 0.15f ? 0.15f : 0);
        return Math.min(1, loud);
    }

    /** Whether the zombies' own mind is at work, and so their bite. */
    static boolean thinks() {
        return ServerConfig.ZOMBIE_AI.get() && Engine.Part.MIND.ready();
    }

    /** Whether this one is bent over someone in bed; its own walking rests. */
    static boolean bent(net.minecraft.world.entity.Mob z) {
        return z instanceof Zombie && HOLDS.get(z) instanceof Hold hold && hold.victim != null && hold.victim.isSleeping();
    }

    /** Each tick, whoever bends over a sleeper walks to the side of the bed level with the neck, out of the bed if need be. */
    private static void bedside() {
        HOLDS.forEach((z, hold) -> {
            var victim = hold.victim;
            if (victim == null || !victim.isSleeping() || !z.isAlive() || !(victim.getBedOrientation() instanceof net.minecraft.core.Direction bed)) return;
            var neck = Hitboxes.neck(victim);
            // Their own walking and jumping would take them into the bed.
            z.getNavigation().stop();
            z.setJumping(false);
            z.getMoveControl().setWantedPosition(z.getX(), z.getY(), z.getZ(), 0);
            var side = new Vec3(-bed.getStepZ(), 0, bed.getStepX());
            if (z.position().subtract(neck).dot(side) < 0) side = side.reverse();
            var way = neck.add(side.scale(BEDSIDE)).subtract(z.position()).multiply(1, 0, 1);
            if (way.lengthSqr() > 0.01) z.move(net.minecraft.world.entity.MoverType.SELF, way.normalize().scale(Math.min(0.12, way.length())));
        });
    }

    /** Where the next bite goes, when the one biting has chosen it (see Feast). */
    static String aimedBite;

    static String bitePlace(LivingEntity victim) {
        if (aimedBite != null) return aimedBite;
        // In bed the teeth go where the zombie bends to.
        return victim.isSleeping() ? "neck" : BITTEN[victim.getRandom().nextInt(BITTEN.length)];
    }

    /** A bite went through: count it, and at the set number the infection starts where it went in. */
    static void bitten(LivingEntity victim, String region) {
        if (Bodies.of(victim) != Bodies.Kind.FLESH) return;
        // The serum, taken beforehand, stops one bite in two.
        if (GUARDED.getOrDefault(victim, 0L) > victim.level().getGameTime() && victim.getRandom().nextBoolean()) return;
        var state = Injuries.copy(Injuries.of(victim));
        int bites = (int) (state.getOrDefault("vital.bites", 0f) + 1);
        state.put("vital.bites", (float) bites);
        if (bites >= ServerConfig.ZOMBIE_BITES.get() && !state.containsKey("vital.zombie")) state.put("vital.zombie", 0.01f);
        // The dead patch shows where the infection will start from.
        if (state.containsKey("vital.zombie")) state.merge(region + ".rot", 0.02f, Math::max);
        victim.setData(Injuries.STATE, state);
        UNWASHED.put(victim, new Fresh(victim.level().getGameTime(), bites));
        Vitals.watch(victim);
    }

    /** Water on a fresh bite may undo it, the sooner the likelier. */
    private static void wash(long now) {
        UNWASHED.entrySet().removeIf(e -> {
            var victim = e.getKey();
            long age = now - e.getValue().time;
            if (!victim.isAlive() || age > WASHABLE) return true;
            if (!victim.isInWaterOrRain()) return false;
            if (victim.getRandom().nextFloat() < WASH_HELPS * (1 - age / (float) WASHABLE)) {
                var state = Injuries.copy(Injuries.of(victim));
                float bites = Math.max(0, state.getOrDefault("vital.bites", 0f) - 1);
                state.put("vital.bites", bites);
                if (bites < ServerConfig.ZOMBIE_BITES.get() && state.getOrDefault("vital.zombie", 0f) < 0.05f) {
                    state.remove("vital.zombie");
                    state.keySet().removeIf(k -> k.endsWith(".rot"));
                }
                victim.setData(Injuries.STATE, state);
            }
            return true;
        });
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        struggle(now);
        bedside();
        wakes(now);
        rising(now);
        tellGripped();
        Paths.tick();
        RustAi.tick(server);
        if (server.getTickCount() % EVERY != 0) return;
        wash(now);
        NOISES.removeIf(n -> n.until < now);
        Smells.forget(now);
        if (server.getTickCount() % MOOD == 0 && Engine.Part.MIND.ready()) for (var level : server.getAllLevels()) moods(level);
        if (server.getTickCount() % GATHER == 0 && Engine.Part.MIND.ready()) for (var level : server.getAllLevels()) gather(level);
        if (!ServerConfig.ZOMBIE_AI.get()) {
            HOLDS.clear();
            Paths.HEADING.clear();
            return;
        }
        // Resting: everyone keeps what they were at.
        if (!Engine.Part.MIND.ready()) return;
        long start = System.nanoTime();
        PerfLog.doing(Engine.Part.MIND, "zombies thinking", null);
        for (var level : server.getAllLevels()) think(level, now);
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * 0.1;
    }

    /** A hurt animal runs from whoever hurt it; a hurt hunter gets faster, until it is nearly dead. */
    private static void moods(ServerLevel level) {
        for (var mob : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(PathfinderMob.class),
                m -> m.isAlive() && !(m instanceof Zombie) && (RustAi.runs(m) || !m.goalSelector.getAvailableGoals().isEmpty()) && !Injuries.of(m).isEmpty())) {
            // A golem of iron stands its ground: guarding is all it is for.
            boolean iron = Bodies.of(mob) == Bodies.Kind.METAL;
            float bleeds = 0;
            for (var e : Injuries.of(mob).entrySet()) if (e.getKey().endsWith(".bleed")) bleeds += e.getValue();
            int mood = NativeEngine.mindMood(Health.condition(mob), Math.min(1, bleeds), mob instanceof Enemy || iron);
            pace(mob, mood == 2 ? 1.15f : 1);
            var from = mob.getLastHurtByMob();
            if (mood != 1 || from == null || iron) continue;
            var away = LandRandomPos.getPosAway(mob, 12, 5, from.position());
            if (away == null) continue;
            mob.setTarget(null);
            if (!RustAi.flee(mob, away)) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
        }
    }

    /** Blood, noise, the dead and the odd bad night draw a horde out of the dark. */
    private static void gather(ServerLevel level) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) || !ServerConfig.HORDES.get()) return;
        var random = level.random;
        boolean rare = level.isNight() && random.nextInt(200) == 0;
        for (var player : level.players()) {
            if (player.isCreative() || player.isSpectator() || level.getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(AREA)).size() >= HORDE_ROOM) continue;
            float bleeds = 0;
            for (var e : Injuries.of(player).entrySet()) if (e.getKey().endsWith(".bleed")) bleeds += e.getValue();
            long noises = NOISES.stream().filter(n -> n.level == level && n.at.distanceToSqr(player.position()) < LOUD * LOUD).count();
            long dead = Fallen.ALL.keySet().stream().filter(b -> b.level() == level && !b.isAlive() && b.distanceToSqr(player) < AREA * AREA).count();
            int count = NativeEngine.mindHorde(bleeds, noises, dead, rare, random.nextFloat());
            if (count <= 0) continue;
            double angle = random.nextDouble() * Math.PI * 2, far = 28 + random.nextDouble() * 12;
            var middle = player.position().add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
            for (int i = 0, made = 0; i < count * 3 && made < count; i++) {
                var at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(middle.add(random.nextInt(7) - 3, 0, random.nextInt(7) - 3)));
                // Out of the dark, or not at all.
                if (level.getBrightness(LightLayer.BLOCK, at) > 0 || level.isDay() && level.canSeeSky(at) || !level.getFluidState(at.below()).isEmpty()) continue;
                var z = EntityType.ZOMBIE.spawn(level, at, MobSpawnType.EVENT);
                if (z == null) continue;
                // Rust takes it over in this tick.
                RustAi.sync();
                if (!RustAi.go(z, player.position())) z.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 1);
                made++;
            }
        }
    }

    /** Only one or two wander about on their own. */
    static void spawning(FinalizeSpawnEvent e) {
        var type = e.getSpawnType();
        if (!(e.getEntity() instanceof Zombie z) || type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION || !ServerConfig.HORDES.get()) return;
        var near = new AABB(e.getX(), e.getY(), e.getZ(), e.getX(), e.getY(), e.getZ()).inflate(AREA);
        if (e.getLevel().getEntitiesOfClass(Zombie.class, near).size() >= ServerConfig.ZOMBIES_NEAR.get()) e.setSpawnCancelled(true);
    }

    /** Someone who dies of the infection gets up again: with their face, what they wore and held, and what they lacked. */
    static void rise(LivingEntity dead, DamageSource source) {
        if (dead instanceof Villager v && killedByThem(v, source)) {
            float chance = switch (v.level().getDifficulty()) {
                case HARD -> 1;
                case NORMAL -> 0.5f;
                default -> 0;
            };
            if (v.getRandom().nextFloat() < chance) DEAD.put(v, v.level().getGameTime() + RISES_AFTER + v.getRandom().nextInt(RISES_SPREAD));
        }
        if (!(dead instanceof ServerPlayer p) || !ServerConfig.ZOMBIES_RISE.get() || Vitals.get(p, "vital.zombie") < 1) return;
        var z = EntityType.ZOMBIE.spawn(p.serverLevel(), p.blockPosition(), MobSpawnType.CONVERSION);
        if (z == null) return;
        z.setData(RISEN, p.getStringUUID());
        z.setCustomName(p.getDisplayName());
        z.setPersistenceRequired();
        var face = new ItemStack(Items.PLAYER_HEAD);
        face.set(DataComponents.PROFILE, new ResolvableProfile(p.getGameProfile()));
        for (var slot : EquipmentSlot.values()) {
            var worn = p.getItemBySlot(slot);
            if (!worn.isEmpty()) {
                z.setItemSlot(slot, worn.copyAndClear());
                z.setGuaranteedDrop(slot);
            } else if (slot == EquipmentSlot.HEAD) {
                z.setItemSlot(slot, face);
                z.setDropChance(slot, 0);
            }
        }
        Vitals.keepDisabilities(p, z);
    }

    /** At their hands at once, or later of what they did. */
    private static boolean killedByThem(Villager v, DamageSource source) {
        if (v.level().isClientSide) return false;
        if (source.getEntity() instanceof Zombie) return true;
        return Vitals.get(v, MAULED) > 0 && List.of("bled_out", "blood_poisoning", "zombie_infection", "organ_failure").stream()
                .anyMatch(name -> source.typeHolder().unwrapKey().map(k -> k.location().equals(Injuries.id(name))).orElse(false));
    }

    /** A blow of theirs went through: dying of it later still counts. */
    static void mauled(LivingEntity victim, DamageSource source) {
        if (victim instanceof Villager && victim.isAlive() && source.getEntity() instanceof Zombie) Fallen.mark(victim, MAULED, 1);
    }

    /** The game turns a villager on the spot; here the body lies there first. Without kept corpses the game's own is left. */
    static void turning(net.neoforged.neoforge.event.entity.living.LivingConversionEvent.Pre e) {
        if (e.getEntity() instanceof Villager v && !v.isAlive() && e.getOutcome() == EntityType.ZOMBIE_VILLAGER && ServerConfig.CORPSE_MINUTES.get() > 0) e.setCanceled(true);
    }

    private static void rising(long now) {
        for (var it = DEAD.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            var v = e.getKey();
            // Cleared away, carried off, burnt or without its head: it stays dead.
            if (v.isRemoved() || Fallen.of(v) == null || Carry.of(v) != null || v.isOnFire() || Vitals.get(v, Rot.ROT) > 0.6f
                    || Vitals.get(v, "head.lost") > 0 || Vitals.get(v, "neck.lost") > 0) {
                it.remove();
                continue;
            }
            if (now < e.getValue()) continue;
            it.remove();
            turn(v, now);
        }
    }

    private static void turn(Villager v, long now) {
        float yaw = Fallen.of(v).lyingYaw();
        var data = v.getVillagerData();
        var offers = v.getOffers().copy();
        var gossips = v.getGossips().store(net.minecraft.nbt.NbtOps.INSTANCE);
        int xp = v.getVillagerXp();
        var z = v.convertTo(EntityType.ZOMBIE_VILLAGER, false);
        if (z == null) return;
        z.setVillagerData(data);
        z.setTradeOffers(offers);
        z.setGossips(gossips);
        z.setVillagerXp(xp);
        z.setPersistenceRequired();
        z.setYRot(yaw);
        z.yBodyRot = z.yHeadRot = yaw;
        Vitals.keepDisabilities(v, z);
        Marks.keepScars(v, z);
        net.neoforged.neoforge.event.EventHooks.onLivingConvert(v, z);
        getUp(z, "get_up", 1, yaw, RISING, now);
    }

    private static void getUp(LivingEntity body, String animation, float pace, float yaw, int ticks, long now) {
        STILL.put(body, now + ticks);
        Net.tell(body, new Injuries.Reaction(body.getId(), animation, pace, yaw, 1));
    }

    /** Asleep and struck: it lies there a moment longer, so that the blow lands on someone lying. */
    static void startle(LivingEntity victim, DamageSource source) {
        if (victim instanceof Villager && !victim.level().isClientSide && victim.isSleeping() && source.getEntity() instanceof Zombie) {
            ABED.putIfAbsent(victim, victim.level().getGameTime() + STARTLED);
        }
    }

    /** Asked by the mixin: nothing gets this one out of bed yet, except death or the bed going. */
    public static boolean abed(LivingEntity body) {
        var until = ABED.get(body);
        return until != null && body.isAlive() && body.level().getGameTime() < until && body.getSleepingPos().filter(at -> body.level().getBlockState(at).isBed(body.level(), at, body)).isPresent();
    }

    private static void wakes(long now) {
        for (var it = ABED.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            var body = e.getKey();
            if (body instanceof PathfinderMob mob) mob.getNavigation().stop();
            if (abed(body)) continue;
            it.remove();
            if (!body.isAlive()) continue;
            body.stopSleeping();
            getUp(body, "get_up", 1.6f, body.yBodyRot, GETS_UP, now);
        }
        var rooted = Injuries.id("getting_up");
        for (var it = STILL.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            var body = e.getKey();
            var walk = body.getAttribute(Attributes.MOVEMENT_SPEED);
            boolean done = now >= e.getValue() || !body.isAlive() || body.isRemoved();
            if (done) it.remove();
            if (walk != null && done) walk.removeModifier(rooted);
            else if (walk != null) walk.addOrUpdateTransientModifier(new AttributeModifier(rooted, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            if (!done && body instanceof PathfinderMob mob) mob.getNavigation().stop();
        }
    }

    /** What the players see of a hold: whose hands are on whom, and when the teeth go in. */
    record Seizes(int zombie, int victim, boolean bite) implements CustomPacketPayload {
        static final Type<Seizes> TYPE = new Type<>(Injuries.id("seizes"));
        static final StreamCodec<ByteBuf, Seizes> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Seizes::zombie, ByteBufCodecs.VAR_INT, Seizes::victim, ByteBufCodecs.BOOL, Seizes::bite, Seizes::new);

        @Override
        public Type<Seizes> type() {
            return TYPE;
        }
    }

    /** Early it nearly always works, later it only buys time, at the end it does nothing. */
    static void serum(LivingEntity body) {
        var state = Injuries.copy(Injuries.of(body));
        float come = state.getOrDefault("vital.zombie", 0f);
        state.merge("vital.fever", 0.5f, Math::max);
        state.merge("vital.nausea", 0.4f, Math::max);
        if (come == 0) GUARDED.put(body, body.level().getGameTime() + GUARDS);
        else if (come < 0.2f && body.getRandom().nextFloat() < 0.85f) {
            state.remove("vital.zombie");
            state.remove("vital.bites");
            state.keySet().removeIf(k -> k.endsWith(".rot"));
        } else if (come < 0.6f) state.put("vital.zombie", Math.max(0.01f, come - 0.2f));
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
    }

    // --- Bringing back one who rose ----------------------------------------------------

    /** On a zombie that was a player: whose body it is. */
    static final net.neoforged.neoforge.attachment.AttachmentType<String> RISEN = net.neoforged.neoforge.attachment.AttachmentType.<String>builder(() -> "")
            .serialize(com.mojang.serialization.Codec.STRING).build();
    /** Ticks the serum works in one who rose, and where it is at. */
    static final int CURES = 200;
    private static final Map<Zombie, Long> CURING = new HashMap<>();

    /** Whether a zombie is held still enough for a needle: tied, held, down or on its knees. */
    static boolean still(LivingEntity body) {
        return body.hasData(Grapple.BOUND) || Grapple.holding(body) != null || Vitals.down(body) || Vitals.out(body);
    }

    /**
     * Serum into one who rose from a player: they shake for ten seconds, and if that player is still between life and
     * death, they are back in their own body there, without the infection; otherwise the body only finds rest.
     * Returns the words for the one who gave it.
     */
    static String cure(Player giver, Zombie z) {
        if (!z.hasData(RISEN)) return "realhumancraft.cure.not_risen";
        if (!still(z)) return "realhumancraft.cure.hold_still";
        if (CURING.containsKey(z)) return "realhumancraft.cure.already";
        CURING.put(z, z.level().getGameTime() + CURES);
        z.level().playSound(null, z.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 1, 0.9f);
        return "realhumancraft.cure.started";
    }

    static void curing(net.minecraft.server.MinecraftServer server) {
        if (CURING.isEmpty()) return;
        for (var e : List.copyOf(CURING.entrySet())) {
            var z = e.getKey();
            if (!z.isAlive() || z.isRemoved()) {
                CURING.remove(z);
                continue;
            }
            long left = e.getValue() - z.level().getGameTime();
            if (left % 10 == 0 && z.level() instanceof ServerLevel level) level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, z.getX(), z.getY() + 1.4, z.getZ(), 3, 0.3, 0.4, 0.3, 0);
            // It fights the needle.
            if (left % 20 == 0) z.setDeltaMovement(z.getDeltaMovement().add((z.getRandom().nextFloat() - 0.5) * 0.1, 0, (z.getRandom().nextFloat() - 0.5) * 0.1));
            if (left > 0) continue;
            CURING.remove(z);
            cured(z);
        }
    }

    private static void cured(Zombie z) {
        var level = (ServerLevel) z.level();
        var owner = level.getServer().getPlayerList().getPlayer(java.util.UUID.fromString(z.getData(RISEN)));
        // Their gear comes off the body either way; the face it wore was never theirs to keep.
        List<ItemStack> gear = new ArrayList<>();
        for (var slot : EquipmentSlot.values()) {
            var worn = z.getItemBySlot(slot);
            if (!worn.isEmpty() && !worn.is(Items.PLAYER_HEAD)) gear.add(worn.copy());
            z.setItemSlot(slot, ItemStack.EMPTY);
        }
        if (owner != null && !owner.isAlive() && owner.level() == level) {
            var state = Injuries.copy(Injuries.of(owner));
            state.remove("vital.zombie");
            state.remove("vital.bites");
            state.keySet().removeIf(k -> k.endsWith(".rot"));
            owner.setData(Injuries.STATE, state);
            owner.teleportTo(z.getX(), z.getY(), z.getZ());
            if (Ghost.revive(owner)) {
                for (var stack : gear) if (!owner.getInventory().add(stack)) Wedged.fall(owner, stack, 0.3);
                z.discard();
                level.playSound(null, owner.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.PLAYERS, 1, 1);
                return;
            }
        }
        for (var stack : gear) Wedged.fall(z, stack, 0.3);
        z.setData(RISEN, "");
        z.removeData(RISEN);
        // No one to come back to it: the body lies down and is still.
        Health.end(z, z.damageSources().magic());
    }

    /** A sample of zombie blood for the serum, drawn with a bottle from one that is dead or held still. */
    static boolean sample(Player player, LivingEntity body, net.minecraft.world.InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!stack.is(Items.GLASS_BOTTLE) || !(body instanceof Zombie) || body.isAlive() && !still(body)) return false;
        if (player.level().isClientSide) return true;
        stack.consume(1, player);
        var vial = new ItemStack(Things.ZOMBIE_SAMPLE);
        if (!player.getInventory().add(vial)) player.drop(vial, false);
        player.level().playSound(null, body.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8f, 0.7f);
        return true;
    }

    static void clearCures() {
        CURING.clear();
    }

    /** For the infections of ordinary wounds, not the bite of the dead. */
    static void woundSerum(LivingEntity body) {
        var state = Injuries.copy(Injuries.of(body));
        state.replaceAll((k, v) -> k.endsWith(".infection") ? Math.max(0, v - 0.5f) : v);
        state.values().removeIf(v -> v == 0);
        state.merge("vital.fever", 0.2f, Math::max);
        body.setData(Injuries.STATE, state);
    }

    /** What a blood test says, before anyone feels it. */
    static void test(Player reader, LivingEntity body) {
        float come = Vitals.get(body, "vital.zombie");
        reader.displayClientMessage(net.minecraft.network.chat.Component.translatable(come <= 0 ? "realhumancraft.bloodtest.clean" : "realhumancraft.bloodtest.infected",
                body.getDisplayName(), Math.round(come * 100)), false);
        // The same test shows germs in the blood (2503).
        float sepsis = Vitals.get(body, "vital.sepsis");
        if (sepsis > 0.05f) reader.displayClientMessage(net.minecraft.network.chat.Component.translatable("realhumancraft.bloodtest.sepsis", body.getDisplayName(), Math.round(sepsis * 100)), false);
    }

    /** A player's game learns that a zombie has hold of them, or no longer. */
    record Gripped(int entity, boolean held) implements CustomPacketPayload {
        static final Type<Gripped> TYPE = new Type<>(Injuries.id("gripped"));
        static final StreamCodec<ByteBuf, Gripped> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Gripped::entity, ByteBufCodecs.BOOL, Gripped::held, Gripped::new);

        @Override
        public Type<Gripped> type() {
            return TYPE;
        }
    }

    private static void tellGripped() {
        Set<ServerPlayer> now = new HashSet<>();
        HOLDS.forEach((zombie, hold) -> {
            if (zombie.isAlive() && !zombie.isRemoved() && hold.victim instanceof ServerPlayer p) now.add(p);
        });
        for (var p : now) if (GRIPPED.add(p)) Net.tell(p, new Gripped(p.getId(), true));
        for (var p : List.copyOf(GRIPPED)) {
            if (now.contains(p)) continue;
            GRIPPED.remove(p);
            Net.tell(p, new Gripped(p.getId(), false));
        }
    }

    /** Pressing sneak again and again, or hitting the zombie, gets you loose. */
    private static void struggle(long now) {
        for (var e : HOLDS.entrySet()) {
            var hold = e.getValue();
            if (hold.victim == null) continue;
            if (hold.victim instanceof Player p) {
                if (p.isShiftKeyDown() && !hold.down) hold.presses++;
                hold.down = p.isShiftKeyDown();
            }
            // Only a blow: one that burns in the sun holds on.
            boolean struck = e.getKey().hurtTime > 0 && e.getKey().getLastDamageSource() instanceof DamageSource by && by.getEntity() != null;
            if (hold.presses < STRUGGLES && !struck) continue;
            e.getKey().knockback(0.5, hold.victim.getX() - e.getKey().getX(), hold.victim.getZ() - e.getKey().getZ());
            hold.victim = null;
            hold.thinks = 0;
            hold.free = now + LET_GO;
        }
    }

    private static void think(ServerLevel level, long now) {
        var zombies = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Zombie.class), z -> z.isAlive() && !z.isNoAi()
                // A zombified piglin keeps its own mind: it is left alone unless provoked.
                && !(z instanceof net.minecraft.world.entity.monster.ZombifiedPiglin) && !STILL.containsKey(z) && (!z.goalSelector.getAvailableGoals().isEmpty() || RustAi.runs(z)));
        if (zombies.isEmpty()) return;
        List<LivingEntity> targets = new ArrayList<>();
        for (var p : level.players()) if (p.isAlive() && !p.isCreative() && !p.isSpectator()) targets.add(p);
        targets.addAll(level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Villager.class), v -> v.isAlive()));
        List<float[]> scents = new ArrayList<>();
        List<LivingEntity> dead = new ArrayList<>();
        for (var body : Fallen.ALL.keySet()) {
            if (body.level() != level || body.isAlive() || body instanceof Zombie || Bodies.of(body) != Bodies.Kind.FLESH || Vitals.get(body, Rot.ROT) > 0.6f) continue;
            scents.add(new float[] {(float) body.getX(), (float) body.getY(), (float) body.getZ(), CARRION, 1, 0, 1});
            dead.add(body);
        }
        for (var n : NOISES) if (n.level == level) scents.add(new float[] {(float) n.at.x, (float) n.at.y, (float) n.at.z, LOUD, 0, 0, 0});
        // Whoever bleeds leaves drops behind; the trail is smelt until it dries.
        for (var t : targets) Smells.bleed(t, bleeding(t));
        for (var d : Smells.DROPS) {
            if (d.level() == level) scents.add(new float[] {(float) d.at().x, (float) d.at().y, (float) d.at().z, Smells.REACH, 0, (now - d.time()) / 20f, 1});
        }

        int used = HEAD + zombies.size() * ZOMBIE + targets.size() * TARGET + scents.size() * SCENT;
        if (in.capacity() < used * 4) in = Engine.buffer(used * 2);
        if (out.capacity() < zombies.size() * OUT * 4) out = Engine.buffer(zombies.size() * OUT * 2);
        var f = in.asFloatBuffer();
        var wind = Smells.wind(level);
        var lights = UvLight.held(targets);
        f.put(zombies.size()).put(targets.size()).put(scents.size()).put(wind[0]).put(wind[1]).put(ServerConfig.SUN_BURNS.get() ? 1 : 0)
                .put(ServerConfig.SUN_BLINDS.get() ? 1 : 0);
        for (var z : zombies) {
            var hold = HOLDS.get(z);
            int held = hold == null || hold.victim == null ? -1 : targets.indexOf(hold.victim);
            boolean legs = Injuries.of(z).keySet().stream().anyMatch(k -> (k.endsWith("_thigh.lost") || k.endsWith("_shin.lost")));
            float light = sunInEyes(level, z);
            var shade = light >= 0.5f ? shade(level, z, now) : null;
            f.put((float) z.getX()).put((float) z.getY()).put((float) z.getZ()).put(held < 0 ? 0 : hold.thinks).put(held).put(legs ? 1 : 0).put(z.isInWater() ? 1 : 0)
                    .put(level.getBrightness(LightLayer.BLOCK, z.blockPosition())).put(light).put(GLARE.getOrDefault(z, 0f)).put(z.getRandom().nextFloat())
                    .put(shade == null ? 0 : 1).put(shade == null ? 0 : (float) shade.x).put(shade == null ? 0 : (float) shade.y).put(shade == null ? 0 : (float) shade.z);
            UvLight.near(level, z, lights, now, f);
        }
        for (var t : targets) {
            float bleeds = bleeding(t);
            // Of someone in bed they go for the neck where it is drawn, not for the pillow.
            var at = t.isSleeping() ? Hitboxes.neck(t) : t.position();
            f.put((float) at.x).put((float) (t.isSleeping() ? at.y : t.getY())).put((float) at.z).put(Math.min(1, bleeds)).put(Vitals.out(t) ? 1 : 0)
                    .put(t.isSprinting() || t.swinging ? 1 : heard(t, now)).put(t.isSleeping() ? 3 : Prone.flat(t) ? 2 : t.isShiftKeyDown() ? 1 : 0);
        }
        for (var s : scents) f.put(s);
        int written = NativeEngine.mindThink(in, used, out, zombies.size() * OUT);
        if (written < 0) {
            Engine.Part.MIND.failed(written);
            return;
        }
        var o = out.asFloatBuffer();
        for (int i = 0; i < zombies.size(); i++) {
            int at = i * OUT, act = (int) o.get(at), who = (int) o.get(at + 5);
            var z = zombies.get(i);
            float glare = o.get(at + 6);
            if (glare > 0) GLARE.put(z, glare);
            else GLARE.remove(z);
            if (o.get(at + 8) > 0) BURNS.add(z);
            else BURNS.remove(z);
            // Blind, it loses whoever it had in its eyes; only a sound or a smell leads it now.
            if (glare > BLIND && act != GRAB && act != BITE && act != CHASE && z.getTarget() != null) z.setTarget(null);
            if (o.get(at + 7) > 0) stumble(z);
            hands(z, (int) o.get(at + 9), now);
            carry(zombies.get(i), act, new Vec3(o.get(at + 1), o.get(at + 2), o.get(at + 3)), o.get(at + 4), who < 0 ? null : targets.get(who), dead, now);
        }
    }

    private static void carry(Zombie z, int act, Vec3 goal, float speed, LivingEntity target, List<LivingEntity> dead, long now) {
        // Over someone down, see Feast.
        if (Feast.feeding(z)) return;
        pace(z, act == WANDER ? 1 : speed);
        Paths.HEADING.remove(z);
        var hold = HOLDS.get(z);
        if (act == GRAB || act == BITE) {
            if (hold == null) HOLDS.put(z, hold = new Hold());
            if (now < hold.free) return;
            if (hold.victim != target) grab(z, target, hold);
            hold.thinks++;
            z.getNavigation().stop();
            // At a bedside they stand still until the next think, or they climb in.
            if (target.isSleeping()) pace(z, 0);
            z.getLookControl().setLookAt(target);
            var aim = target.isSleeping() ? Hitboxes.neck(target) : target.position();
            z.setYRot((float) Math.toDegrees(Math.atan2(z.getX() - aim.x, aim.z - z.getZ())));
            z.yBodyRot = z.getYRot();
            Net.tell(z, new Seizes(z.getId(), target.getId(), act == BITE));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, EVERY * 2, 3, false, false));
            if (act == BITE) {
                bite(z, target);
                // Over someone who is down they tear until something comes off.
                if (Vitals.out(target) && HOLDS.values().stream().filter(h -> h.victim == target).count() >= 2 && z.getRandom().nextInt(4) == 0) {
                    BodySimCommand.sever(target, BITTEN[1 + z.getRandom().nextInt(4)]);
                }
                hold.thinks = 0;
                hold.free = now + LET_GO;
                hold.victim = null;
            }
            return;
        }
        if (hold != null) hold.victim = null;
        // A lamp in its face: away from it, whoever it was after.
        if (act == RECOIL) {
            z.setTarget(null);
            Paths.walk(z, goal);
            return;
        }
        // Seen, or given away by noise or blood; otherwise it only walks to where it last was.
        // One after somebody behind a door turns only to someone close; see pursue.rs.
        if (act == CHASE && (z.getSensing().hasLineOfSight(target) || target.isSprinting()) && RustAi.mayTurnTo(z, target)) z.setTarget(target);
        else if (act != WANDER && z.getTarget() == null) Paths.walk(z, goal);
        if (act == EAT) eat(z, goal, dead);
    }

    private static float bleeding(LivingEntity body) {
        float bleeds = 0;
        for (var e : Injuries.of(body).entrySet()) if (e.getKey().endsWith(".bleed")) bleeds += e.getValue();
        return Math.min(1, bleeds);
    }

    /**
     * How much sunlight falls in a zombie's eyes now: 1 in the open at midday, less at dawn and dusk and in the rain,
     * a little under a roof open to a bright sky, nothing in the shade, indoors, in a cave or at night.
     */
    static float sunInEyes(ServerLevel level, LivingEntity z) {
        if (!level.dimensionType().hasSkyLight()) return 0;
        var eye = BlockPos.containing(z.getEyePosition());
        float day = 1 - level.getSkyDarken() / 11f;
        if (day <= 0) return 0;
        if (level.canSeeSky(eye)) return day;
        // Under leaves or a roof, in the light the sky still gives there.
        return level.getBrightness(LightLayer.SKY, eye) >= 14 ? 0.3f * day : 0;
    }

    /** The nearest place close by out of the sun, looked for now and then; null if there is none. */
    private static Vec3 shade(ServerLevel level, Zombie z, long now) {
        var known = SHADE.get(z);
        if (known != null && now < known.until) return known.at;
        Vec3 best = null;
        double nearest = Double.MAX_VALUE;
        for (int far = 4; far <= SHADE_FAR && best == null; far += 4) {
            for (int a = 0; a < 12; a++) {
                double angle = a * Math.PI / 6;
                var pos = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                        BlockPos.containing(z.getX() + Math.cos(angle) * far, z.getY(), z.getZ() + Math.sin(angle) * far));
                // Under a roof or a tree: somewhere below the highest block of that column, with room to stand.
                var under = BlockPos.containing(pos.getX(), z.getY(), pos.getZ());
                if (pos.getY() <= under.getY() + 1 || !level.getBlockState(under).isAir() || !level.getBlockState(under.above()).isAir() || level.getBlockState(under.below()).isAir()) continue;
                var at = Vec3.atBottomCenterOf(under);
                double d = at.distanceToSqr(z.position());
                if (d < nearest) {
                    nearest = d;
                    best = at;
                }
            }
        }
        SHADE.put(z, new Shade(best, now + SHADE_KEPT));
        return best;
    }

    /** Hands over the face against a lamp, or groping ahead blind; shown again now and then while it lasts. */
    private static void hands(Zombie z, int what, long now) {
        var last = HANDS.get(z);
        if (what == 0) {
            HANDS.remove(z);
            return;
        }
        if (last != null && last.what == what && now - last.since < HANDS_AGAIN) return;
        HANDS.put(z, new Hands(what, now));
        Net.tellNear(z, new Injuries.Reaction(z.getId(), what == 1 ? "zombie_cover_face" : "zombie_grope", Vitals.pace(z), 0, 1));
    }

    /** What a zombie's hands do now, for the tests: 0, 1 over the face, 2 groping. */
    static int hands(Zombie z) {
        var h = HANDS.get(z);
        return h == null ? 0 : h.what;
    }

    /** A blind step over its own feet. */
    private static void stumble(Zombie z) {
        if (!z.onGround() || Feast.feeding(z)) return;
        Net.tellNear(z, new Injuries.Reaction(z.getId(), "stagger", Vitals.pace(z), 0, 1));
        float yaw = z.getYRot() + (z.getRandom().nextBoolean() ? 90 : -90);
        var side = Vec3.directionFromRotation(0, yaw).scale(0.15);
        z.push(side.x, 0, side.z);
    }

    /** Whether a zombie is dazzled blind: it sees nobody, whatever the game's own eyes say. */
    /**
     * Whether a mob's own eyes let it see the other: not with both eyes ruined or under Blindness, and with one
     * eye only within six tenths of how far it would follow. Any mob with eyes: golems, guards, the hostile, animals.
     */
    public static boolean unseen(net.minecraft.world.entity.Mob mob, net.minecraft.world.entity.Entity other) {
        int eyes = Identity.eyes(mob);
        if (eyes == 2) return false;
        if (eyes == 0) return true;
        return mob.distanceTo(other) > mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE) * 0.6;
    }

    /**
     * A blind mob hears a step or a blow and goes towards it (2941); within reach it strikes at whoever made it,
     * blindly (2943). Only the hostile after people and guards after the hostile. True if it went.
     */
    public static boolean heard(net.minecraft.world.entity.Mob mob, net.minecraft.world.phys.Vec3 at, net.minecraft.world.entity.Entity source) {
        if (!mob.isAlive() || Identity.eyes(mob) > 0 || !Identity.hears(mob) || !(source instanceof net.minecraft.world.entity.LivingEntity noisy) || noisy == mob || !noisy.isAlive()) return false;
        boolean foe = mob instanceof net.minecraft.world.entity.monster.Enemy
                ? noisy instanceof net.minecraft.world.entity.player.Player p && !p.isCreative() && !p.isSpectator() || noisy instanceof net.minecraft.world.entity.npc.AbstractVillager || noisy instanceof net.minecraft.world.entity.animal.IronGolem
                : mob instanceof net.minecraft.world.entity.animal.IronGolem && noisy instanceof net.minecraft.world.entity.monster.Enemy;
        if (!foe || mob.position().distanceTo(at) > 16) return false;
        if (mob.distanceTo(noisy) < 2.5f) mob.setTarget(noisy);
        else mob.getNavigation().moveTo(at.x, at.y, at.z, 1);
        return true;
    }

    /** Once a second: a mob that can no longer see what it fights loses it, unless close enough to feel it. */
    public static void grope(net.minecraft.world.entity.Mob mob) {
        if (mob.level().isClientSide || (mob.tickCount + mob.getId()) % 20 != 0) return;
        boolean blind = Identity.eyes(mob) == 0;
        // Only the blind listen for steps, so only they are looked through when one is heard.
        if (blind && mob.isAlive()) SIGHTLESS.add(mob);
        else SIGHTLESS.remove(mob);
        var target = mob.getTarget();
        if (target != null && blind && mob.distanceTo(target) > 2.5f) mob.setTarget(null);
    }

    /** Mobs that are blind now, as of their last second. */
    static final java.util.Set<net.minecraft.world.entity.Mob> SIGHTLESS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** A step or a blow somewhere: the blind within sixteen blocks that fight no one yet hear it. */
    public static void noise(net.minecraft.world.level.Level level, net.minecraft.world.phys.Vec3 at, net.minecraft.world.entity.Entity source) {
        if (SIGHTLESS.isEmpty()) return;
        for (var mob : java.util.List.copyOf(SIGHTLESS)) if (mob.level() == level && mob.getTarget() == null && mob.position().distanceToSqr(at) < 256) heard(mob, at, source);
    }

    public static boolean blind(net.minecraft.world.entity.Mob mob) {
        return mob instanceof Zombie z && GLARE.getOrDefault(z, 0f) > BLIND;
    }

    /** Whether the sun may set this zombie alight: only if the server asks for it (zombie.rs decides). */
    public static boolean burns(Zombie z) {
        return BURNS.contains(z);
    }

    private static void pace(LivingEntity z, float speed) {
        var id = Injuries.id("mind");
        var walk = z.getAttribute(Attributes.MOVEMENT_SPEED);
        if (walk == null) return;
        if (speed == 1) walk.removeModifier(id);
        else walk.addOrUpdateTransientModifier(new AttributeModifier(id, speed - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Fingers dig into an arm: bruises and scratches. */
    private static void grab(Zombie z, LivingEntity target, Hold hold) {
        hold.victim = target;
        hold.thinks = hold.presses = 0;
        // Someone asleep is only leaned over: the first touch is the bite.
        if (target.isSleeping()) return;
        String arm = target.getRandom().nextBoolean() ? "left_forearm" : "right_forearm";
        Injuries.hit(target, new Injuries.Blow(Injuries.Kind.BLUNT, 0.5f * target.getMaxHealth() / 20, arm, z.getEyePosition(), null, null, true));
        z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (target instanceof Player p) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("realhumancraft.grabbed"), true);
    }

    /** A bite into one part of someone; see Feast. */
    static void biteAt(Zombie z, LivingEntity target, String region) {
        aimedBite = region;
        try {
            bite(z, target);
        } finally {
            aimedBite = null;
        }
        Net.tell(z, new Seizes(z.getId(), target.getId(), true));
    }

    private static void bite(Zombie z, LivingEntity target) {
        z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        z.level().playSound(null, target.blockPosition(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE, 1, 0.6f);
        biting = z;
        target.invulnerableTime = 0;
        target.hurt(z.damageSources().mobAttack(z), 3);
        biting = null;
    }

    /** The dead lose flesh to them, and now and then a limb. */
    private static void eat(Zombie z, Vec3 at, List<LivingEntity> dead) {
        for (var body : dead) {
            if (body.position().distanceToSqr(at) > 1) continue;
            z.getNavigation().stop();
            z.getLookControl().setLookAt(body);
            if (z.getRandom().nextInt(8) != 0) return;
            z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            z.level().playSound(null, body.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 1, 0.5f);
            Fallen.mark(body, Rot.ROT, Math.min(1, Vitals.get(body, Rot.ROT) + 0.02f));
            if (z.getRandom().nextInt(4) == 0) BodySimCommand.sever(body, BITTEN[1 + z.getRandom().nextInt(4)]);
            return;
        }
    }

    private Undead() {}
}
