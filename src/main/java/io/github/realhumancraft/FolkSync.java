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
        if ((v.tickCount / EVERY) % 10 == 0) Villages.seen(v);
        if (act != PANIC && ServerConfig.VILLAGER_DAYS.get()) follow(v, choice);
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
        // Resting: it stops where it is for this second.
        if (choice == 4) {
            v.getNavigation().stop();
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }
    }

    private FolkSync() {}
}
