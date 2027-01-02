package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** What a player's game must be told about a villager: whose face it keeps, and what it is busy with. */
public final class FolkSync {
    static final int IDLE = 0, WORK = 1, CHEER = 2, PANIC = 3;
    private static final int EVERY = 20;

    /** Kept through turning and curing, which make a new entity; 0 while the entity's own id still says it. */
    static final AttachmentType<Integer> SEED = AttachmentType.builder(() -> 0).serialize(Codec.INT).build();

    record Told(int entity, int seed, int act) implements CustomPacketPayload {
        static final Type<Told> TYPE = new Type<>(Injuries.id("folk"));
        static final StreamCodec<RegistryFriendlyByteBuf, Told> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Told::entity,
                ByteBufCodecs.INT, Told::seed, ByteBufCodecs.VAR_INT, Told::act, Told::new);

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    /** A villager's name, told to a player who has got to know them. */
    record Name(int entity, String name) implements CustomPacketPayload {
        static final Type<Name> TYPE = new Type<>(Injuries.id("folk_name"));
        static final StreamCodec<RegistryFriendlyByteBuf, Name> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Name::entity, ByteBufCodecs.STRING_UTF8, Name::name, Name::new);

        @Override
        public Type<Name> type() {
            return TYPE;
        }
    }

    /** The players who know this villager, at most {@link #KNOWN_MOST}. */
    static final AttachmentType<java.util.List<java.util.UUID>> KNOWN = AttachmentType.<java.util.List<java.util.UUID>>builder(() -> java.util.List.of())
            .serialize(net.minecraft.core.UUIDUtil.CODEC.listOf()).copyOnDeath().build();
    private static final int KNOWN_MOST = 64;
    /** Who it saw kill someone, remembered, newest last (2749). */
    static final AttachmentType<java.util.List<java.util.UUID>> WITNESSED = AttachmentType.<java.util.List<java.util.UUID>>builder(() -> java.util.List.of())
            .serialize(net.minecraft.core.UUIDUtil.CODEC.listOf()).build();
    private static final int WITNESSED_MOST = 8;

    /** Until what game time it is shaken by a body it saw, and sleeps badly (2750). */
    static final AttachmentType<Long> SHAKEN = AttachmentType.builder(() -> 0L).serialize(com.mojang.serialization.Codec.LONG).build();
    /** Three days of the game, and the chance each second of a bad dream that wakes it. */
    static final long SHAKEN_FOR = 3 * 24000L;
    static final float NIGHTMARES = 1 / 120f;

    /** A bad dream, if it is shaken and the roll (0 to 1) falls so: it wakes. True if it woke. */
    static boolean nightmare(Villager v, float roll) {
        if (!v.isSleeping() || v.getData(SHAKEN) < v.level().getGameTime() || roll >= NIGHTMARES) return false;
        v.stopSleeping();
        return true;
    }

    /** Sobbing, low and broken, with tears falling from the eyes. */
    static void cry(Villager v) {
        if (!(v.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        level.playSound(null, v.getX(), v.getEyeY(), v.getZ(), net.minecraft.sounds.SoundEvents.VILLAGER_HURT, net.minecraft.sounds.SoundSource.NEUTRAL, 0.35f, 0.6f + v.getRandom().nextFloat() * 0.15f);
        var look = v.getViewVector(1).scale(0.25);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.FALLING_WATER, v.getX() + look.x, v.getEyeY() - 0.1, v.getZ() + look.z, 3, 0.12, 0.02, 0.12, 0);
    }

    /** Tells those close enough to talk to who it saw kill, and they remember it as if they had seen it; how many it told. */
    static int gossip(AbstractVillager v) {
        var seen = v.getData(WITNESSED);
        if (seen.isEmpty()) return 0;
        var level = (net.minecraft.server.level.ServerLevel) v.level();
        int told = 0;
        // The deaf hear no word of it, though they still see for themselves.
        for (var other : level.getEntitiesOfClass(AbstractVillager.class, v.getBoundingBox().inflate(4, 2, 4), o -> o != v && o.isAlive() && Identity.hears(o))) {
            for (var id : seen) if (!other.getData(WITNESSED).contains(id) && level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity culprit) {
                witness(other, culprit);
                told++;
            }
        }
        return told;
    }

    /** Remembers who it saw kill someone. */
    static void witness(AbstractVillager v, net.minecraft.world.entity.LivingEntity culprit) {
        var was = v.getData(WITNESSED);
        if (culprit == v || was.contains(culprit.getUUID())) return;
        var now = new java.util.ArrayList<>(was);
        now.add(culprit.getUUID());
        while (now.size() > WITNESSED_MOST) now.removeFirst();
        v.setData(WITNESSED, now);
    }
    /** Names known on the player's side, by entity id. */
    static final Map<Integer, String> NAMES = new HashMap<>();

    /** Talking to a villager, trading or not, is how one gets to know their name. */
    static void met(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide || !(e.getTarget() instanceof AbstractVillager v) || !(e.getEntity() instanceof ServerPlayer p) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        var who = Identity.of(v);
        if (who == null) return;
        var known = v.getData(KNOWN);
        if (!known.contains(p.getUUID())) {
            var more = new java.util.ArrayList<>(known);
            more.add(p.getUUID());
            // The first to meet them are forgotten first.
            while (more.size() > KNOWN_MOST) more.removeFirst();
            v.setData(KNOWN, java.util.List.copyOf(more));
        }
        if (Net.listens(p, Name.TYPE)) PacketDistributor.sendToPlayer(p, new Name(v.getId(), who.name()));
    }

    /** On the player's side, by entity id. */
    static final Map<Integer, Integer> SEEDS = new HashMap<>();
    static final Map<Integer, long[]> ACTS = new HashMap<>();

    static void receive(Told told, long time) {
        if (told.seed != 0) SEEDS.put(told.entity, told.seed);
        if (told.act != IDLE) ACTS.put(told.entity, new long[] {told.act, time + EVERY + 10});
    }

    static int seed(Entity entity) {
        int kept = entity.level().isClientSide ? SEEDS.getOrDefault(entity.getId(), 0) : entity.getData(SEED);
        return kept != 0 ? kept : entity.getUUID().hashCode() | 1;
    }

    static int act(Entity entity) {
        var act = ACTS.get(entity.getId());
        return act == null || entity.level().getGameTime() > act[1] ? IDLE : (int) act[0];
    }

    static void converted(LivingConversionEvent.Post e) {
        LivingEntity was = e.getEntity(), now = e.getOutcome();
        if (!(was instanceof AbstractVillager || was instanceof ZombieVillager) || !(now instanceof Villager || now instanceof ZombieVillager)) return;
        now.setData(SEED, seed(was));
        Net.tell(now, new Told(now.getId(), seed(was), IDLE));
    }

    static void seen(PlayerEvent.StartTracking e) {
        var target = e.getTarget();
        if (target instanceof AbstractVillager v && e.getEntity() instanceof ServerPlayer p && v.getData(KNOWN).contains(p.getUUID()) && Net.listens(p, Name.TYPE)) {
            var who = Identity.of(v);
            if (who != null) PacketDistributor.sendToPlayer(p, new Name(v.getId(), who.name()));
        }
        if (!target.hasData(SEED) || target.getData(SEED) == 0 || !(e.getEntity() instanceof ServerPlayer p) || !Net.listens(p, Told.TYPE)) return;
        PacketDistributor.sendToPlayer(p, new Told(target.getId(), target.getData(SEED), IDLE));
    }

    /** The game only tells players that a villager moves, not that it works or cheers. */
    static void tick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Villager v) || v.level().isClientSide) return;
        // Between, the game's timetable leaves what Rust chose alone (BrainMixin).
        if ((v.tickCount + v.getId()) % EVERY != 0) return;
        if (v.isSleeping()) {
            if (nightmare(v, v.getRandom().nextFloat())) return;
            Identity.live(v, hours(v), 2);
            return;
        }
        // Who it is, drawn once.
        Identity.of(v);
        var brain = v.getBrain();
        int act = brain.isActive(Activity.PANIC) ? PANIC : brain.isActive(Activity.CELEBRATE) ? CHEER
                : brain.isActive(Activity.WORK) && brain.getMemory(MemoryModuleType.JOB_SITE).map(GlobalPos::pos).filter(at -> at.closerToCenterThan(v.position(), 2.2)).isPresent() ? WORK : IDLE;
        // The game lets them stand at their work with their back to it.
        if (act == WORK && v.getNavigation().isDone()) brain.getMemory(MemoryModuleType.JOB_SITE)
                .ifPresent(at -> brain.setMemory(MemoryModuleType.LOOK_TARGET, new net.minecraft.world.entity.ai.behavior.BlockPosTracker(at.pos())));
        if (act != IDLE) Net.tell(v, new Told(v.getId(), 0, act));
        Identity.live(v, hours(v), act == PANIC ? 3 : act == WORK ? 1 : 0);
        // What it would rather be doing; for now only told by /bodysim folk, the game's own brain still leads it.
        int choice = Identity.choose(v);
        // Its village's record, a little at a time: once every ten seconds.
        if ((v.tickCount / EVERY) % 10 == 0) {
            Villages.seen(v);
            // Word of a killing goes round (2741): what one saw, those it talks to know.
            gossip(v);
        }
        if (act != PANIC && ServerConfig.VILLAGER_DAYS.get() && !Graves.bear(v)) follow(v, choice);
    }

    /** Players watching what the nearest villager thinks. */
    private static final java.util.Set<java.util.UUID> WATCHING = new java.util.HashSet<>();

    /** Turns the watch on or off for this player; true if it is now on. */
    static boolean watch(ServerPlayer player) {
        if (WATCHING.remove(player.getUUID())) return false;
        WATCHING.add(player.getUUID());
        return true;
    }

    /** Once a second for each watching player: who the nearest villager is, what it would rather do, and its two worst needs. */
    static void watched(net.minecraft.server.MinecraftServer server) {
        for (var id : WATCHING) {
            var player = server.getPlayerList().getPlayer(id);
            if (player == null) continue;
            var near = player.level().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(16), Villager::isAlive);
            var v = near.stream().min(java.util.Comparator.comparingDouble(o -> o.distanceToSqr(player))).orElse(null);
            var who = v == null ? null : Identity.of(v);
            var wants = v == null ? null : Identity.WANTS.get(v);
            if (who == null || wants == null) continue;
            var needs = v.getData(Identity.NEED);
            var worst = java.util.stream.IntStream.range(0, needs.size()).boxed().sorted((a, b) -> Float.compare(needs.get(b), needs.get(a))).limit(2).toList();
            var text = net.minecraft.network.chat.Component.literal(who.name() + ": ").append(net.minecraft.network.chat.Component.translatable("realhumancraft.choice." + Identity.CHOICES.get((int) wants[0])));
            for (int i : worst) text.append(", ").append(net.minecraft.network.chat.Component.translatable("realhumancraft.need." + Identity.NEEDS.get(i))).append(" " + Math.round(needs.get(i) * 100) + "%");
            var saw = Identity.SAW.get(v);
            if (saw != null) text.append(", ").append(net.minecraft.network.chat.Component.translatable(saw.equals("a body") ? "realhumancraft.saw.body" : "realhumancraft.saw.blood"));
            player.displayClientMessage(text, true);
        }
    }

    /** Game hours in a second, as fast as the clock goes now. */
    private static float hours(Villager v) {
        return (float) (EVERY * Clock.rate((net.minecraft.server.level.ServerLevel) v.level()) / 1000);
    }

    /** True while a villager is at work or meeting because Rust chose it, so the game's timetable leaves it there. */
    public static boolean keeps(Villager v) {
        if (!ServerConfig.VILLAGER_DAYS.get() || v.isSleeping() || v.getBrain().isActive(Activity.PANIC)) return false;
        var wants = Identity.WANTS.get(v);
        if (wants == null) return false;
        int choice = (int) wants[0];
        // Resting, eating and washing are done out of the idle hours; the timetable would send it to work or to meet.
        boolean own = (choice == 1 || choice == 4 || choice == 5) && v.getBrain().isActive(Activity.IDLE);
        return choice == 2 && v.getBrain().isActive(Activity.WORK) || choice == 3 && v.getBrain().isActive(Activity.MEET) || own;
    }

    /** What Rust chose, where the game's own day would do otherwise; behind villagerDays. */
    static void follow(Villager v, int choice) {
        // At work as long as it would rather work, the diligent into the evening; only where it has a place of work.
        if (choice == 2 && !v.isBaby() && !v.getBrain().isActive(Activity.WORK) && v.getBrain().hasMemoryValue(MemoryModuleType.JOB_SITE)) {
            v.getBrain().setActiveActivityIfPossible(Activity.WORK);
        }
        // Lonely, to the village's meeting place, if it knows one, at any hour of the day.
        if (choice == 3 && !v.getBrain().isActive(Activity.MEET) && v.getBrain().hasMemoryValue(MemoryModuleType.MEETING_POINT)) {
            v.getBrain().setActiveActivityIfPossible(Activity.MEET);
        }
        // Dirty or thirsty, to the nearest water in sight of home, looked for once a second.
        var needs = v.getData(Identity.NEED);
        boolean drinks = choice == 1 && needs.get(1) > needs.get(0);
        if ((choice == 5 || drinks) && (v.tickCount + v.getId()) % EVERY == 0 && !v.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
            var water = Identity.water(v.level(), v.blockPosition(), 12);
            if (water != null) v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(water, 0.5f, 1));
        }
        // Resting, eating or washing: off work and away from the meeting for now.
        if ((choice == 1 || choice == 4 || choice == 5) && !v.getBrain().isActive(Activity.IDLE)) v.getBrain().setActiveActivityIfPossible(Activity.IDLE);
        // Hiding from a body it saw: it gets away from it, a dozen blocks or so.
        var body = Identity.BODY_AT.get(v);
        // One of its family: it goes to them and stays, kneeling by them, and does not run (2742).
        var mourned = Identity.MOURNS.get(v);
        if (mourned != null) {
            if (v.position().distanceTo(mourned) > 1.8) v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(mourned, 0.5f, 1));
            else {
                v.getNavigation().stop();
                v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                v.setPose(net.minecraft.world.entity.Pose.CROUCHING);
                if ((v.tickCount / EVERY) % 3 == 0) cry(v);
            }
        } else if (v.getPose() == net.minecraft.world.entity.Pose.CROUCHING) v.setPose(net.minecraft.world.entity.Pose.STANDING);
        if (mourned == null && choice == 6 && body != null && v.position().distanceTo(body) < 12) {
            var away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(v, 12, 4, body);
            // Where nowhere can be found, straight away from it all the same.
            if (away == null) away = v.position().add(v.position().subtract(body).multiply(1, 0, 1).normalize().scale(12));
            v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(away, 0.6f, 1));
        }
        // Resting: it stops where it is for this second.
        if (choice == 4) {
            v.getNavigation().stop();
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }
        // The guard is called: the nearest iron golem within 24 blocks comes to the body (2710).
        if (body != null && (v.tickCount / EVERY) % 5 == 0) guard(v, body);
        // The kind go to someone they see bleeding, unless they are hiding; for now they only stay by them.
        var hurt = Identity.BLEEDING.get(v);
        var who = Identity.of(v);
        if (choice != 6 && hurt != null && hurt.isAlive() && who != null && who.traits().get(1) >= KIND_ENOUGH) {
            v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(hurt, 0.6f, 1));
            v.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new net.minecraft.world.entity.ai.behavior.EntityTracker(hurt, true));
            if (v.distanceTo(hurt) < 2.5f && (v.tickCount / EVERY) % 5 == 0) bandage(v, hurt);
        }
    }

    /** Sends the iron golem nearest the body, within 24 blocks of the villager, to it; the golem sent, or null. */
    static net.minecraft.world.entity.animal.IronGolem guard(Villager v, net.minecraft.world.phys.Vec3 body) {
        var golem = v.level().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, v.getBoundingBox().inflate(24), net.minecraft.world.entity.LivingEntity::isAlive)
                .stream().min(java.util.Comparator.comparingDouble(g -> g.distanceToSqr(body))).filter(g -> g.position().distanceTo(body) > 3).orElse(null);
        if (golem == null) return null;
        // One the villager saw kill, still about, is who the guard goes for (2748); else it goes to see.
        var level = (net.minecraft.server.level.ServerLevel) v.level();
        // The guard asks around: what the villagers near it saw or heard counts as well.
        var known = new java.util.ArrayList<>(v.getData(WITNESSED));
        for (var other : level.getEntitiesOfClass(AbstractVillager.class, golem.getBoundingBox().inflate(16), AbstractVillager::isAlive)) for (var id : other.getData(WITNESSED)) if (!known.contains(id)) known.addFirst(id);
        var culprit = known.reversed().stream().map(level::getEntity).filter(e -> e instanceof net.minecraft.world.entity.LivingEntity l && l.isAlive() && l.distanceTo(golem) < 32)
                .map(e -> (net.minecraft.world.entity.LivingEntity) e).findFirst();
        if (culprit.isPresent() && !(culprit.get() instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator()))) {
            golem.setTarget(culprit.get());
            golem.setPersistentAngerTarget(culprit.get().getUUID());
            golem.startPersistentAngerTimer();
        } else golem.getNavigation().moveTo(body.x, body.y, body.z, 0.8);
        return golem;
    }

    /**
     * A bandage on the region that bleeds most and is not yet wrapped, from the villager's pockets, or from a cleric's
     * own supplies; the region, or null if there was nothing to do or nothing to do it with.
     */
    static String bandage(Villager v, net.minecraft.world.entity.LivingEntity hurt) {
        var state = Injuries.of(hurt);
        String worst = null;
        float most = 0;
        for (var e : state.entrySet()) {
            if (!e.getKey().endsWith(".bleed") || e.getValue() <= most) continue;
            String region = e.getKey().substring(0, e.getKey().length() - 6);
            if (state.getOrDefault(region + ".bandage", 0f) > 0.6f) continue;
            worst = region;
            most = e.getValue();
        }
        if (worst == null) return null;
        boolean cleric = v.getVillagerData().getProfession() == net.minecraft.world.entity.npc.VillagerProfession.CLERIC;
        var pockets = v.getInventory();
        int slot = -1;
        for (int i = 0; i < pockets.getContainerSize() && slot < 0; i++) if (pockets.getItem(i).is(Things.BANDAGE)) slot = i;
        if (slot < 0 && !cleric) return null;
        if (slot >= 0) pockets.removeItem(slot, 1);
        Actions.wrapped(hurt, worst);
        v.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        return worst;
    }

    /** How kind a villager must be (0 to 100) to go to someone it sees bleeding, whatever else it would rather do. */
    static final int KIND_ENOUGH = 60;

    private FolkSync() {}
}
