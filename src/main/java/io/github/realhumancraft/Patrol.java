package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * A village's guards. Each village with a bell keeps just enough of its villagers as guards that it beats an ordinary
 * zombie raid about as often as the server wants (patrolWinChance), and trains them to that. Guards take watches in
 * turn, one by day and one by night, and walk a round about the village. Whoever sees zombies takes up arms and rings
 * the bell, which sends the other villagers indoors and every guard out. A guard who is badly hurt goes back to the
 * middle of the village and another takes their place until they are well. Rust decides how many and what each one
 * does (native/mind/src/patrol.rs); this carries it out.
 */
public final class Patrol {
    /** 0 a villager like any other; 1 on watch by day, 2 by night. Saved with the villager. */
    static final AttachmentType<Integer> WATCH = AttachmentType.builder(() -> 0).serialize(Codec.INT).build();

    /** Ticks between two looks at the villages, and between two thinks of a guard. */
    static final int PLANS = 200, THINKS = 10;
    /** Blocks about the bell that count as the village, at least and at most. */
    private static final int NEAR = 12, FAR = 40;
    /** Points of a round. */
    private static final int POINTS = 8;
    /** Ticks after the bell in which everyone is out, and between two blows with a sword. */
    private static final int ALARM = 600, SWINGS = 20;
    /** Arm's length with a sword. */
    private static final double REACH = 2.3;
    /** A guard back from treatment goes out again from this health. */
    private static final float WELL = 0.6f;
    /** Foes a guard weighs at once. */
    private static final int MOST_FOES = 12;

    static final class Village {
        final GlobalPos bell;
        /** Zombies in the raids it has seen, on the mean; 0 for none yet. */
        float raid;
        float vigour = 1, odds;
        int wanted;
        long rung = -ALARM;
        List<Vec3> round = List.of();

        Village(GlobalPos bell) {
            this.bell = bell;
        }

        boolean alarmed(long now) {
            return now - rung < ALARM;
        }
    }

    private static final class Guard {
        int next;
        int act = OFF;
        LivingEntity foe;
        Vec3 goal;
        float pace;
        long struck;
        boolean treated;
    }

    static final int OFF = 0, ROUNDS = 1, FIGHTS = 2, TREATED = 3;

    static final Map<GlobalPos, Village> VILLAGES = new HashMap<>();
    private static final Map<Villager, Guard> GUARDS = new WeakHashMap<>();
    private static final ByteBuffer PLAN = Engine.buffer(3);
    private static final ByteBuffer IN = Engine.buffer(12 + POINTS * 3 + MOST_FOES * 5), OUT = Engine.buffer(8);

    static void tick(MinecraftServer server) {
        if (!ServerConfig.VILLAGE_GUARDS.get() || !Engine.Part.MIND.ready()) return;
        for (var level : server.getAllLevels()) {
            long now = level.getGameTime();
            if (now % PLANS == 0) plan(level);
            for (var v : level.getEntities(net.minecraft.world.entity.EntityType.VILLAGER, v -> v.isAlive() && on(v))) {
                if ((now + v.getId()) % THINKS == 0) think(level, v, now);
                act(level, v, now);
            }
        }
    }

    static void clear() {
        VILLAGES.clear();
        GUARDS.clear();
    }

    static boolean on(Villager v) {
        return v.getExistingData(WATCH).orElse(0) > 0;
    }

    /** Whether this guard is out and the villager's own mind must wait; asked by mixin/BrainMixin. */
    public static boolean drives(LivingEntity body) {
        return body instanceof Villager v && !v.level().isClientSide && !v.isSleeping() && (GUARDS.get(v) instanceof Guard g && g.act != OFF || Builders.drives(v));
    }

    static int act(Villager v) {
        return GUARDS.get(v) instanceof Guard g ? g.act : OFF;
    }

    static Village village(Villager v) {
        return v.getBrain().getMemory(MemoryModuleType.MEETING_POINT).filter(p -> p.dimension() == v.level().dimension()).map(p -> VILLAGES.computeIfAbsent(p, Village::new)).orElse(null);
    }

    // --- How many ----------------------------------------------------------------

    /** Every village keeps as many guards as it needs, and lets go of those it does not. */
    static void plan(ServerLevel level) {
        Map<GlobalPos, List<Villager>> folk = new HashMap<>();
        for (var v : level.getEntities(net.minecraft.world.entity.EntityType.VILLAGER, v -> v.isAlive() && !v.isBaby())) {
            var bell = v.getBrain().getMemory(MemoryModuleType.MEETING_POINT);
            if (bell.isPresent() && bell.get().dimension() == level.dimension()) folk.computeIfAbsent(bell.get(), k -> new ArrayList<>()).add(v);
            else if (on(v)) dismiss(v);
        }
        for (var e : folk.entrySet()) plan(level, VILLAGES.computeIfAbsent(e.getKey(), Village::new), e.getValue());
    }

    static void plan(ServerLevel level, Village village, List<Villager> adults) {
        var centre = Vec3.atBottomCenterOf(village.bell.pos());
        double spread = Math.clamp(adults.stream().mapToDouble(v -> v.position().distanceTo(centre)).max().orElse(0) + 4, NEAR, FAR);
        int golems = level.getEntitiesOfClass(IronGolem.class, new AABB(village.bell.pos()).inflate(spread), IronGolem::isAlive).size();
        int written = NativeEngine.mindPatrolPlan(adults.size(), golems, village.raid, ServerConfig.PATROL_WINS.get().floatValue(), ServerConfig.GUARD_SHARE.get().floatValue(), PLAN);
        if (written != 3) {
            Engine.Part.MIND.failed(written);
            return;
        }
        var p = PLAN.asFloatBuffer();
        village.wanted = Math.round(p.get(0));
        village.vigour = p.get(1);
        village.odds = p.get(2);
        village.round = round(level, centre, spread);
        // Those in treatment still count as guards but hold no post: a reserve takes it meanwhile.
        var guards = new ArrayList<>(adults.stream().filter(Patrol::on).toList());
        long fit = guards.stream().filter(g -> !(GUARDS.get(g) instanceof Guard s && s.treated)).count();
        if (fit < village.wanted) {
            adults.stream().filter(v -> !on(v) && !v.isSleeping()).sorted(Comparator.comparingInt(Patrol::keeps)).limit(village.wanted - fit).forEach(v -> {
                recruit(v, guards.size());
                guards.add(v);
            });
        } else {
            // The newest go back to their work first.
            for (int i = guards.size() - 1; i >= 0 && fit > village.wanted; i--) {
                var g = guards.get(i);
                if (GUARDS.get(g) instanceof Guard s && (s.treated || s.act == FIGHTS)) continue;
                dismiss(g);
                fit--;
            }
        }
    }

    /** How much the village would miss this one at its work: those without a trade go first. */
    private static int keeps(Villager v) {
        var job = v.getVillagerData().getProfession();
        return job == VillagerProfession.NONE || job == VillagerProfession.NITWIT ? -1 : v.getVillagerXp();
    }

    /** From the village's store: a sword, a shield and a chain shirt. */
    static void recruit(Villager v, int others) {
        v.setData(WATCH, others % 2 + 1);
        arm(v, EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        arm(v, EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        arm(v, EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
        GUARDS.put(v, new Guard());
    }

    private static void arm(Villager v, EquipmentSlot slot, ItemStack stack) {
        if (!v.getItemBySlot(slot).isEmpty()) return;
        v.setItemSlot(slot, stack);
        // Back to the store, not on the ground.
        v.setDropChance(slot, 0);
    }

    static void dismiss(Villager v) {
        v.removeData(WATCH);
        for (var slot : List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.CHEST)) {
            var held = v.getItemBySlot(slot);
            if (held.is(Items.IRON_SWORD) || held.is(Items.SHIELD) || held.is(Items.CHAINMAIL_CHESTPLATE)) v.setItemSlot(slot, ItemStack.EMPTY);
        }
        GUARDS.remove(v);
    }

    /** Points on a ring about the bell, on the ground. */
    private static List<Vec3> round(ServerLevel level, Vec3 centre, double spread) {
        List<Vec3> points = new ArrayList<>();
        double far = spread * 0.75;
        for (int i = 0; i < POINTS; i++) {
            double a = Math.PI * 2 * i / POINTS;
            var at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(centre.x + Math.cos(a) * far, centre.y, centre.z + Math.sin(a) * far));
            if (Math.abs(at.getY() - centre.y) < 12) points.add(Vec3.atBottomCenterOf(at));
        }
        return points;
    }

    // --- One guard -------------------------------------------------------------

    static void think(ServerLevel level, Villager v, long now) {
        var guard = GUARDS.computeIfAbsent(v, k -> new Guard());
        var village = village(v);
        if (village == null) {
            dismiss(v);
            return;
        }
        var home = Vec3.atBottomCenterOf(village.bell.pos());
        float health = Health.condition(v);
        if (guard.treated && health >= WELL) guard.treated = false;
        float bleeds = 0;
        for (var e : Injuries.of(v).entrySet()) if (e.getKey().endsWith(".bleed")) bleeds += e.getValue();
        boolean day = level.getDayTime() % 24000 < 12000;
        int watch = v.getExistingData(WATCH).orElse(0);
        boolean single = village.wanted <= 1;
        int duty = village.alarmed(now) ? 2 : single || watch == 1 && day || watch == 2 && !day ? 1 : 0;
        List<Zombie> foes = level.getEntitiesOfClass(Zombie.class, v.getBoundingBox().inflate(24, 8, 24), z -> z.isAlive() && !z.isSpectator());
        foes.sort(Comparator.comparingDouble(z -> z.distanceToSqr(v)));
        if (foes.size() > MOST_FOES) foes = foes.subList(0, MOST_FOES);
        var f = IN.asFloatBuffer();
        f.put((float) v.getX()).put((float) v.getY()).put((float) v.getZ()).put(guard.treated ? 0 : health).put(Math.min(bleeds, 1)).put(duty).put(guard.next)
                .put(village.round.size()).put(foes.size()).put((float) home.x).put((float) home.y).put((float) home.z);
        for (var p : village.round) f.put((float) p.x).put((float) p.y).put((float) p.z);
        for (var z : foes) f.put((float) z.getX()).put((float) z.getY()).put((float) z.getZ()).put(Health.condition(z)).put(z.getTarget() instanceof Villager ? 1 : 0);
        int used = 12 + village.round.size() * 3 + foes.size() * 5;
        int written = NativeEngine.mindWatch(IN, used, OUT, 8);
        if (written != 8) {
            Engine.Part.MIND.failed(written);
            return;
        }
        var o = OUT.asFloatBuffer();
        guard.act = (int) o.get(0);
        guard.goal = new Vec3(o.get(1), o.get(2), o.get(3));
        int pick = (int) o.get(4);
        guard.foe = pick >= 0 && pick < foes.size() ? foes.get(pick) : null;
        guard.pace = o.get(5);
        guard.next = (int) o.get(6);
        if (guard.act == TREATED) guard.treated = true;
        if (o.get(7) > 0) ring(level, village, now);
        if (guard.act == OFF) v.getNavigation().stop();
    }

    /** The bell sends everyone else indoors, and calls every guard out. */
    static void ring(ServerLevel level, Village village, long now) {
        if (village.alarmed(now)) return;
        village.rung = now;
        var pos = village.bell.pos();
        if (level.getBlockState(pos).getBlock() instanceof BellBlock bell) bell.attemptToRing(level, pos, null);
        // How big the raids on this village are.
        int zombies = level.getEntitiesOfClass(Zombie.class, new AABB(pos).inflate(FAR + 16, 16, FAR + 16), Zombie::isAlive).size();
        if (zombies >= 2) village.raid = village.raid <= 0 ? zombies : village.raid * 0.75f + zombies * 0.25f;
    }

    static void act(ServerLevel level, Villager v, long now) {
        if (!(GUARDS.get(v) instanceof Guard guard) || guard.act == OFF || guard.goal == null || v.isSleeping()) return;
        if (guard.act == FIGHTS && guard.foe != null && guard.foe.isAlive()) {
            var foe = guard.foe;
            v.getLookControl().setLookAt(foe, 30, 30);
            if (v.distanceTo(foe) > REACH - 0.5) v.getNavigation().moveTo(foe, guard.pace);
            else v.getNavigation().stop();
            if (v.distanceTo(foe) <= REACH && now - guard.struck >= SWINGS && v.hasLineOfSight(foe)) {
                guard.struck = now;
                v.swing(InteractionHand.MAIN_HAND);
                var village = village(v);
                float vigour = village == null ? 1 : village.vigour;
                foe.hurt(v.damageSources().mobAttack(v), damage(v.getMainHandItem()) * vigour);
                foe.knockback(0.4, v.getX() - foe.getX(), v.getZ() - foe.getZ());
            }
            return;
        }
        if (v.getNavigation().isDone() || v.position().distanceToSqr(guard.goal) > 4 && now % 40 == v.getId() % 40) v.getNavigation().moveTo(guard.goal.x, guard.goal.y, guard.goal.z, guard.pace);
    }

    /** What a blow with this does, as the game has it for a player. */
    static float damage(ItemStack held) {
        double[] sum = {1};
        held.getAttributeModifiers().forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) sum[0] += modifier.amount();
        });
        return (float) sum[0];
    }

    private Patrol() {}
}
