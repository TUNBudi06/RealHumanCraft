package io.github.realhumancraft;

import net.minecraft.core.BlockPos;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** What is broken in a body. What that does over time is in {@link Vitals}. */
final class Injuries {
    /** The order matches KINDS in native/src/anatomy.rs. */
    enum Kind {
        BLUNT, CUT, PIERCE, PROJECTILE, BLAST, BURN, FALL, SEVER, BITE;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param aimed region to hit, or null; origin, direction and arrow may be null
     * @param deep  how squarely an edge or point met: -1 the very tip grazing, 1 the middle of a blade at speed
     * @param sawn  for an amputation by hand how ragged the stump is, 0 for clean; else below 0
     */
    record Blow(Kind kind, float damage, String aimed, Vec3 origin, Vec3 direction, Stuck.Arrow arrow, boolean claws, float sawn, float deep) {
        Blow(Kind kind, float damage, String aimed, Vec3 origin, Vec3 direction, Stuck.Arrow arrow, boolean claws, float sawn) {
            this(kind, damage, aimed, origin, direction, arrow, claws, sawn, 0);
        }

        Blow(Kind kind, float damage, String aimed, Vec3 origin, Vec3 direction, Stuck.Arrow arrow, boolean claws) {
            this(kind, damage, aimed, origin, direction, arrow, claws, -1);
        }

        Blow(Kind kind, float damage, String aimed, Vec3 origin, Vec3 direction) {
            this(kind, damage, aimed, origin, direction, null, false);
        }
    }

    /**
     * @param entry      where it went in, as shares of the region's box: x to the left, y up, z to the front
     * @param way        its direction in the region's own space, as if the body stood at rest
     * @param exitRegion where it came out, or null
     * @param letIn      share of the blow that armour let through
     * @param place      where it went in, seen from the entity in the world
     */
    /** @param killed the blow went into the one place that ends this body at once, see native/wounds/src/blade.rs */
    record Result(String region, String part, boolean through, Vec3 entry, Vec3 way, String exitRegion, Vec3 exit, float letIn, Vec3 place, boolean killed) {}

    /** What the blow that is landing was struck with, for Rust to know its edge; null when not known. */
    static ItemStack weapon;

    /** Tells clients to play a player's reaction, at {@code pace} times its usual speed: nobody ever moves the same way twice. */
    record Reaction(int entity, String animation, float pace, float from, float strength) implements CustomPacketPayload {
        static final Type<Reaction> TYPE = new Type<>(id("reaction"));
        static final StreamCodec<ByteBuf, Reaction> CODEC = Net.Traffic.REACTIONS.counted(StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Reaction::entity, ByteBufCodecs.STRING_UTF8, Reaction::animation, ByteBufCodecs.FLOAT, Reaction::pace,
                ByteBufCodecs.FLOAT, Reaction::from, ByteBufCodecs.FLOAT, Reaction::strength, Reaction::new));

        @Override
        public Type<Reaction> type() {
            return TYPE;
        }
    }

    /**
     * Damage by name, 0 to 1, without the healthy ones. Saved with the creature, sent to players near it by {@link Net},
     * and gone when a player respawns.
     */
    static final AttachmentType<Map<String, Float>> STATE = AttachmentType.<Map<String, Float>>builder(() -> Map.of())
            .serialize(Save.stored("injuries", Codec.unboundedMap(Codec.STRING.xmap(Anatomy::shared, s -> s), Codec.FLOAT).xmap(Injuries::copy, s -> s)))
            .build();

    private static final TagKey<DamageType> IS_BLUNT = TagKey.create(Registries.DAMAGE_TYPE, id("blunt"));
    private static final TagKey<DamageType> IS_PIERCE = TagKey.create(Registries.DAMAGE_TYPE, id("pierce"));
    static final TagKey<Item> CUTS = TagKey.create(Registries.ITEM, id("cuts")), PIERCES = TagKey.create(Registries.ITEM, id("pierces"));
    private static final TagKey<EntityType<?>> CLAWS = TagKey.create(Registries.ENTITY_TYPE, id("claws"));
    private static final TagKey<EntityType<?>> BITES = TagKey.create(Registries.ENTITY_TYPE, id("bites"));

    private static final int RESULT = Hitboxes.RESULT;
    private static final Map<LivingEntity, String> LAST_HIT = new WeakHashMap<>();
    /** Fall damage from which a player lands hard. */
    private static final float HARD_FALL = 4;
    /** What is left of a cracked cast. */
    private static final float CRACKED = 0.5f;

    /** Share of the way to going down that a fist adds, on the head and elsewhere. */
    private static final float DAZES_HEAD = 0.11f, DAZES = 0.05f;

    /** Average cost of one blow. */
    static double micros;
    private static ByteBuffer in = Engine.buffer(1024), out = Engine.buffer(256);

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(RealHumanCraft.ID, path);
    }

    static Map<String, Float> of(LivingEntity entity) {
        return entity.getExistingData(STATE).orElse(Map.of());
    }

    /** A third of the memory of Java's own maps, which matters with a horde. */
    static Map<String, Float> copy(Map<String, Float> state) {
        return new Object2FloatOpenHashMap<>(state);
    }

    /** The one gate: what hurts a body goes into the body, and only a lethal result reaches Minecraft's health. */
    static void onDamage(LivingDamageEvent.Pre e) {
        var victim = e.getEntity();
        if (victim.level().isClientSide || !(e.getNewDamage() > 0)) return;
        boolean body = Health.decides(victim);
        float amount = e.getNewDamage(), absorbed = 0;
        if (body) {
            if (Health.passes(e)) return;
            // Minecraft takes this off its hearts after us, and only the rest reaches the body.
            absorbed = Math.min(victim.getAbsorptionAmount(), amount);
            amount -= absorbed;
            if (amount <= 0) return;
            // Minecraft only counts what reaches its number.
            if (victim instanceof Player player) player.awardStat(Stats.DAMAGE_TAKEN, Math.round(amount * 10));
        }
        var source = e.getSource();
        if (source.is(DamageTypes.DROWN)) amount = Bodies.inWater(victim, amount);
        // A bee leaves a stinger in living flesh, not a stab wound.
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.animal.Bee && Anatomy.of(victim) != null && Bodies.of(victim) == Bodies.Kind.FLESH) {
            Stings.sting(victim);
            if (body) e.setNewDamage(absorbed);
            return;
        }
        if (source.getEntity() instanceof LivingEntity by && by != victim) WOUNDED_BY.put(victim, new Wounder(by, victim.level().getGameTime()));
        var met = Fighting.landing != null && Fighting.landing.victim() == victim && source.getDirectEntity() == Fighting.landing.attacker() ? Fighting.landing : null;
        Kind kind = met != null ? met.kind() : Undead.biting != null && source.getDirectEntity() == Undead.biting ? Kind.BITE : kind(source);
        if (kind != null) {
            // The blade knows where it went in and which way.
            var blow = met != null ? new Blow(kind, amount, met.region(), met.origin(), met.way(), null, met.attacker().getType().is(CLAWS), -1, met.deep()) : blow(kind, victim, source, amount);
            if (kind == Kind.BITE && Undead.biting != null) blow = new Blow(kind, blow.damage, Undead.bitePlace(victim), blow.origin, blow.direction, null, false);
            boolean ours = Armor.ours(victim, source);
            float dealt = amount, kept = absorbed, before = e.getNewDamage();
            var with = met != null ? met.attacker() instanceof LivingEntity a ? a.getMainHandItem() : null : source.getWeaponItem();
            weapon = with;
            float left = struck(victim, source, blow, ours, met, dealt, kept, before);
            weapon = null;
            if (Float.isNaN(left)) {
                // Nothing reaches the body or its health until Rust has said where this went.
                e.setNewDamage(body ? absorbed : before);
                var later = blow;
                OWED.add(() -> {
                    if (gone(victim)) return true;
                    weapon = with;
                    float end = struck(victim, source, later, ours, met, dealt, kept, before);
                    weapon = null;
                    if (Float.isNaN(end)) return false;
                    if (body && end >= Health.LETHAL) Health.end(victim, source);
                    return true;
                });
            } else e.setNewDamage(left);
        } else if (body) {
            without(victim, source, amount / victim.getMaxHealth());
            e.setNewDamage(settle(victim, 0) ? Health.LETHAL : absorbed);
        }
    }

    /**
     * Everything a blow does once Rust has said where it went. Returns the damage that goes on to Minecraft's number,
     * or NaN with nothing done when there was no answer.
     */
    private static float struck(LivingEntity victim, DamageSource source, Blow blow, boolean ours, Fighting.Landing met, float amount, float absorbed, float before) {
        boolean body = Health.decides(victim), headless = Pieces.ruined(of(victim));
        var kind = blow.kind;
        var pegs = Prosthetics.worn(of(victim));
        var result = land(victim, blow, ours);
        if (unanswered) return Float.NaN;
        float harm = 0, left = before;
        if (met != null && met == Fighting.landing) Fighting.struck = result;
        if (result != null && blow.arrow != null) Stuck.takeTrident(source);
        // Wood and iron neither bleed nor hurt.
        if (result != null && pegs.contains(result.region) && (kind == Kind.CUT || kind == Kind.PIERCE || kind == Kind.PROJECTILE || kind == Kind.BLUNT || kind == Kind.BITE)) return absorbed;
        // Armour that stops the teeth stops the infection.
        if (result != null && kind == Kind.BITE && source.getDirectEntity() instanceof net.minecraft.world.entity.monster.Zombie && result.letIn > 0.3f) Undead.bitten(victim, result.region);
        if (result != null) Scrapes.after(victim, source, amount);
        if (result != null && (kind == Kind.CUT || kind == Kind.PIERCE || kind == Kind.SEVER) && source.getDirectEntity() instanceof LivingEntity attacker) Drips.cut(attacker);
        if (result != null && ours) {
            amount = blow.damage * result.letIn;
            if (Armor.afterHit(victim, source, kind, result, blow.damage) && victim instanceof Player && result.letIn < 0.6f) Vitals.react(victim, "armor_hit");
        }
        // Fire wears out more than the skin.
        if (kind == Kind.BURN || result == null || Health.boss(victim)) harm = amount;
        if (result != null && !body) left = amount;
        // Nobody lives on in two halves.
        if (result != null && Pieces.ruined(of(victim)) && !headless) return Health.LETHAL;
        // Through the core of a slime, or a netherite sword in the heart of a warden.
        if (result != null && result.killed()) return Health.LETHAL;
        if (body) left = settle(victim, harm / victim.getMaxHealth()) ? Health.LETHAL : absorbed;
        if (result != null && (body ? left < Health.LETHAL : left < victim.getHealth())) Tumbles.afterHit(victim, source, blow, result);
        return left;
    }

    private static boolean settle(LivingEntity victim, float harm) {
        if (harm > 0) mark(victim, "vital.trauma", harm, 1);
        return Vitals.settle(victim, 0);
    }

    private static void mark(LivingEntity victim, String key, float more, float most) {
        Map<String, Float> state = copy(of(victim));
        state.merge(key, Math.min(most, more), (a, b) -> Math.max(a, Math.min(most, a + b)));
        victim.setData(STATE, state);
        Vitals.watch(victim);
    }

    private static boolean lies(LivingEntity body) {
        return Fallen.of(body) != null;
    }

    private static boolean headInBlock(LivingEntity body) {
        var head = BlockPos.containing(body.getEyePosition());
        return body.level().getBlockState(head).isSuffocating(body.level(), head);
    }

    /** No air inside a block. Minecraft's box reaches past a body lying by a wall; there only a head really in it chokes. */
    static boolean smothered(LivingEntity body) {
        return body.isInWall() && (!lies(body) || headInBlock(body));
    }

    /** Damage without a wound, as what it is in a body. */
    private static void without(LivingEntity victim, DamageSource source, float share) {
        if (source.is(DamageTypes.IN_WALL) && lies(victim) && !headInBlock(victim)) return;
        boolean breathes = Bodies.of(victim) == Bodies.Kind.FLESH;
        if (breathes && (source.is(DamageTypes.DROWN) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.DRY_OUT))) {
            mark(victim, "vital.oxygen", share, 1);
        } else if (source.is(DamageTypes.MAGIC) && victim.hasEffect(MobEffects.POISON)) {
            // Like Minecraft's poison it weakens to the brink and no further.
            mark(victim, "vital.venom", share, 0.7f);
        } else {
            // An equal harm to the whole body, which heals and kills only when it goes on until the organs give up.
            mark(victim, "vital.trauma", share, 1);
        }
    }

    /** Null for damage that does not wound, such as hunger or drowning. */
    static Kind kind(DamageSource source) {
        // Falling onto a spike goes in.
        if (source.is(IS_PIERCE) || source.is(DamageTypes.STALAGMITE)) return Kind.PIERCE;
        if (source.is(IS_BLUNT)) {
            var weapon = source.getWeaponItem();
            if (weapon != null && weapon.is(CUTS)) return Kind.CUT;
            boolean stabs = weapon != null && weapon.is(PIERCES);
            return stabs || source.getDirectEntity() != null && source.getDirectEntity().getType().is(BITES) ? Kind.PIERCE : Kind.BLUNT;
        }
        if (source.is(DamageTypeTags.IS_EXPLOSION)) return Kind.BLAST;
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.LIGHTNING_BOLT)) return Kind.BURN;
        if (source.is(DamageTypeTags.IS_FALL)) return Kind.FALL;
        return source.is(DamageTypeTags.IS_PROJECTILE) ? Kind.PROJECTILE : null;
    }

    private static Blow blow(Kind kind, LivingEntity victim, DamageSource source, float damage) {
        var direct = source.getDirectEntity();
        if (kind != Kind.BLAST && direct instanceof Projectile) {
            Vec3 way = direct.getDeltaMovement();
            // It may already be inside the hitbox.
            return new Blow(kind, damage, null, direct.position().subtract(way.normalize().scale(2)), way, Stuck.Arrow.of(source), false);
        }
        if (kind != Kind.BLAST && direct instanceof LivingEntity attacker && attacker != victim) {
            // Only players aim; where a mob hits is left to chance.
            return new Blow(kind, damage, null, attacker.getEyePosition(), attacker instanceof Player ? attacker.getLookAngle() : null, null, attacker.getType().is(CLAWS));
        }
        return new Blow(kind, damage, null, source.getSourcePosition(), null);
    }

    /** Region of the last blow, or the first one of the body. */
    static String lastHit(LivingEntity body) {
        var anatomy = Anatomy.of(body);
        return LAST_HIT.getOrDefault(body, anatomy.regions().contains("chest") ? "chest" : anatomy.regions().getFirst());
    }

    private static Vec3 vec(int at) {
        return new Vec3(out.getFloat(at * 4), out.getFloat(at * 4 + 4), out.getFloat(at * 4 + 8));
    }

    /** Wounds the body and, for players, plays the reaction. Null when nothing could be hit. */
    static Result hit(LivingEntity victim, Blow blow) {
        return hit(victim, blow, true);
    }

    /** @param armor whether what the victim wears counts */
    static Result hit(LivingEntity victim, Blow blow, boolean armor) {
        var result = land(victim, blow, armor);
        if (unanswered) OWED.add(() -> gone(victim) || land(victim, blow, armor) != null || !unanswered);
        return result;
    }

    /** Who last wounded each creature, and when: named when it dies of the wounds later. */
    record Wounder(LivingEntity who, long when) {}

    static final java.util.Map<LivingEntity, Wounder> WOUNDED_BY = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    /** Ten minutes of game time. */
    private static final long REMEMBERED = 12000;

    /** Who wounded it in the last ten minutes, still there, or null. */
    static LivingEntity woundedBy(LivingEntity victim) {
        var w = WOUNDED_BY.get(victim);
        return w == null || w.who.isRemoved() || victim.level().getGameTime() - w.when > REMEMBERED ? null : w.who;
    }

    /** Blows Rust could not be asked about yet; true once landed. shortcut: lost if the world is closed first. */
    private static final Deque<BooleanSupplier> OWED = new ArrayDeque<>();
    /** Whether the last {@link #land} got no answer. */
    private static boolean unanswered;

    /** Says all that went into a blow Rust would not take, so that its cause can be found. */
    private static void refused(LivingEntity victim, Anatomy anatomy, Blow blow, it.unimi.dsi.fastutil.floats.FloatArrayList input, Map<String, Float> state) {
        var bad = new StringBuilder();
        for (int i = 0; i < input.size(); i++) if (!Float.isFinite(input.getFloat(i))) bad.append(i).append(' ');
        long lost = anatomy.regions().stream().filter(r -> state.getOrDefault(r + ".lost", 0f) > 0).count();
        var by = woundedBy(victim);
        RealHumanCraft.LOG.warn("Rust refused a blow: {} on {} (alive {}, posture {}, {} of {} parts gone), by {} with {}, damage {}, aimed {}, from {}, way {}, {} numbers{}; first numbers {}",
                blow.kind, net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()), victim.isAlive(), input.getFloat(2), lost, anatomy.regions().size(),
                by == null ? "nobody known" : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(by.getType()), weapon == null ? "nothing" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(weapon.getItem()),
                blow.damage, blow.aimed, blow.origin, blow.direction, input.size(), bad.isEmpty() ? "" : ", not numbers at " + bad, input.subList(0, Math.min(28, input.size())));
    }

    private static boolean gone(LivingEntity victim) {
        return victim.isRemoved() || !victim.isAlive();
    }

    /** Lands what is owed. One that fails again goes to the back, so that it holds up nobody else. */
    static void again() {
        if (OWED.isEmpty() || !Engine.Part.HITS.ready()) return;
        for (int n = OWED.size(); n > 0; n--) {
            var owed = OWED.poll();
            if (owed.getAsBoolean()) continue;
            OWED.add(owed);
            break;
        }
    }

    static void forgetOwed() {
        OWED.clear();
    }

    private static Result land(LivingEntity victim, Blow blow, boolean armor) {
        unanswered = false;
        var anatomy = Anatomy.of(victim);
        if (anatomy == null) return null;
        PerfLog.doing(Engine.Part.HITS, blow.kind.id() + " blow", victim);
        long start = System.nanoTime();
        var state = of(victim);
        int size = anatomy.keys().size(), used;
        var input = Hitboxes.describe(victim, anatomy, blow, victim.getRandom().nextFloat(), armor);
        used = input.size() + size;
        if (in.capacity() < used * 4) in = Engine.buffer(used * 2);
        if (out.capacity() < (RESULT + size) * 4) out = Engine.buffer((RESULT + size) * 2);

        // Everyone's body counts as 20 health points, so a hit that nearly kills a hen also tears it apart.
        in.asFloatBuffer().put(input.elements(), 0, input.size());
        var pegs = Prosthetics.worn(state);
        for (int i = 0; i < size; i++) in.putFloat((used - size + i) * 4, Prosthetics.hides(pegs, anatomy.keys().get(i)) ? 0 : state.getOrDefault(anatomy.keys().get(i), 0f));

        int answer = Engine.hit(in, used, out, RESULT + size);
        if (answer < 0) refused(victim, anatomy, blow, input, state);
        if (answer <= 0) {
            // A refused blow hits no part, and only its harm to the whole body counts.
            unanswered = answer == 0;
            return null;
        }

        Map<String, Float> after = copy(state);
        for (int i = 0; i < size; i++) {
            float value = out.getFloat((RESULT + i) * 4);
            if (value > 0) after.put(anatomy.keys().get(i), value);
            else after.remove(anatomy.keys().get(i));
        }
        if (blow.sawn >= 0) {
            if (blow.sawn > 0) after.put(blow.aimed + ".bite", blow.sawn);
            else after.remove(blow.aimed + ".bite");
            // A tourniquet on what is left stays where it was tied.
            for (String tied : new String[] {blow.aimed + ".tourniquet", blow.aimed + ".slack"}) if (state.containsKey(tied)) after.put(tied, state.get(tied));
        }
        int region = (int) out.getFloat(0), exit = (int) out.getFloat(8 * 4);
        var result = new Result(anatomy.regions().get(region), anatomy.parts().get(region), out.getFloat(4) != 0,
                vec(2), vec(5), exit < 0 ? null : anatomy.regions().get(exit), vec(9), out.getFloat(12 * 4), vec(13), out.getFloat(16 * 4) > 0);
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * (micros == 0 ? 1 : 0.2);
        // A hard blow or fall cracks a cast where it lands, and a second one breaks it off.
        if (blow.damage * 20 / victim.getMaxHealth() >= HARD_FALL && blow.kind != Kind.BURN) {
            for (String r : anatomy.regions()) {
                float cast = state.getOrDefault(r + ".cast", 0f);
                if (cast == 0 || !r.equals(result.region) && after.getOrDefault(r + ".bone", 0f) <= state.getOrDefault(r + ".bone", 0f)
                        && after.getOrDefault(r + ".bruise", 0f) <= state.getOrDefault(r + ".bruise", 0f)) continue;
                if (cast > CRACKED) after.put(r + ".cast", CRACKED);
                else after.remove(r + ".cast");
            }
        }
        if (!pegs.isEmpty()) Prosthetics.afterHit(victim, anatomy, state, after, result.region, blow.damage * 20 / victim.getMaxHealth());
        if (blow.kind == Kind.BLUNT && Health.person(victim) && Bodies.of(victim) == Bodies.Kind.FLESH) {
            String part = anatomy.parts().get(anatomy.regions().indexOf(result.region));
            float daze = (part.equals("head") ? DAZES_HEAD : DAZES) * (float) Math.sqrt(blow.damage * result.letIn * 20 / victim.getMaxHealth());
            // At 1 they go down, see Vitals in Rust.
            if (daze > 0) after.merge("vital.weak", Math.min(1, daze), (a, b) -> Math.min(1, a + b));
        }
        victim.setData(STATE, after);
        Vitals.watch(victim);
        Bodies.special(victim, blow.kind, state, after);
        LAST_HIT.put(victim, result.region);
        Marks.add(victim, anatomy, result, blow.claws, state, after);
        Pieces.drop(victim, anatomy, state, after, blow);
        Grafts.cut(victim, anatomy, state, after);
        if (blow.arrow != null) Stuck.land(victim, anatomy, blow.arrow, result, blow.damage * 20 / victim.getMaxHealth());
        if (after.keySet().stream().anyMatch(k -> k.endsWith(".lost"))) Stuck.loseWith(victim);
        Bodies.afterHit(victim, blow.kind, result, blow.damage * 20 / victim.getMaxHealth());
        if (blow.kind != Kind.BURN) Fighting.wounded(victim, result.region, blow.damage * 20 / victim.getMaxHealth(), state, after);
        if (victim instanceof Player && victim.isAlive()) {
            Watches.afterHit(victim, result.region, blow.damage);
            if (victim instanceof Player p) Gait.letGo(p, state);
            boolean lostLimb = anatomy.regions().stream().anyMatch(r -> after.containsKey(r + ".lost") && !state.containsKey(r + ".lost"));
            String animation = lostLimb ? "limb_lost" : switch (blow.kind) {
                case BLAST -> "stagger";
                case FALL -> blow.damage >= HARD_FALL ? "hard_fall" : null;
                // Patting out the flames follows from burning itself.
                case BURN, SEVER -> null;
                default -> (blow.arrow != null && !result.through ? "stuck_" : "hit_") + result.part;
            };
            if (animation != null && (animation.startsWith("hit_") || animation.equals("stagger"))) {
                Vec3 way = blow.direction != null ? blow.direction : blow.origin != null ? victim.position().subtract(blow.origin) : Vec3.ZERO;
                Vitals.react(victim, animation, Vitals.pace(victim), Push.from(way.x, way.z, victim.yBodyRot), Push.strength(blow.damage, victim.getMaxHealth()));
            } else if (animation != null) Vitals.react(victim, animation);
            Journal.note(victim, lostLimb ? "note.lost" : "note.hit", Component.translatable("realhumancraft.blow." + blow.kind.id()), name(result.region));
        }
        return result;
    }

    /** One line per injured part, for the panel and the commands. */
    static List<Component> describe(Map<String, Float> state) {
        return describe(state, Bodies.Kind.FLESH);
    }

    static List<Component> describe(Map<String, Float> state, Bodies.Kind made) {
        List<Component> lines = new ArrayList<>();
        Map<String, MutableComponent> regions = new TreeMap<>();
        // From the skin inwards.
        var order = Comparator.comparing((String key) -> Anatomy.CHANNELS.indexOf(key.substring(key.indexOf('.') + 1))).thenComparing(Comparator.naturalOrder());
        state.keySet().stream().sorted(order).forEach(key -> {
            float value = state.get(key);
            int percent = Math.round(value * 100);
            if (percent == 0 || key.endsWith(".at") || key.endsWith(".foreign") || key.endsWith(Grapple.STRETCH)) return;
            if (key.startsWith("vital.")) return;
            int dot = key.indexOf('.');
            if (key.endsWith(Anatomy.LASTING)) {
                lines.add(name(key.substring(0, dot)).append(" ").append(Component.translatable("realhumancraft.layer.lasting", percent + "%")));
                return;
            }
            if (dot < 0) {
                lines.add(name(key).append(" " + percent + "%"));
                return;
            }
            String layer = key.substring(dot + 1);
            if (layer.equals("prosthetic")) {
                lines.add(name(key.substring(0, dot)).append(": ").append(Component.translatable("realhumancraft.layer.prosthetic" + Math.round(value))));
                return;
            }
            if (layer.equals("lost")) {
                regions.put(key.substring(0, dot), name(key.substring(0, dot)).append(": ").append(Component.translatable("realhumancraft.layer.lost")));
                return;
            }
            if (layer.equals("digits")) value = Integer.bitCount(Math.round(value * Limbs.FIVE));
            if (layer.equals("bone") && value >= 0.5f) layer = value >= 1 ? "broken" : "cracked";
            if (layer.equals("bone") && made == Bodies.Kind.METAL) layer = "dented";
            var line = regions.get(key.substring(0, dot));
            if (line == null) regions.put(key.substring(0, dot), line = name(key.substring(0, dot)).append(": "));
            else line.append(", ");
            if (layer.equals("digits") && key.startsWith("head")) layer = "ears";
            line.append(Component.translatable("realhumancraft.layer." + layer)).append(layer.equals("digits") ? " " + (int) value : layer.equals("hang") ? "" : " " + percent + "%");
        });
        lines.addAll(0, regions.values());
        return lines;
    }

    /** Falls back to the name in the file, for bodies from other mods. */
    static MutableComponent name(String part) {
        return Component.translatableWithFallback("realhumancraft.body." + part, part.replace('_', ' '));
    }

    private Injuries() {}
}
