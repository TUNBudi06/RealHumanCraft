package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import java.nio.ByteBuffer;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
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
     * @param sawn  for an amputation by hand how ragged the stump is, 0 for clean; else below 0
     */
    record Blow(Kind kind, float damage, String aimed, Vec3 origin, Vec3 direction, Stuck.Arrow arrow, boolean claws, float sawn) {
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
    record Result(String region, String part, boolean through, Vec3 entry, Vec3 way, String exitRegion, Vec3 exit, float letIn, Vec3 place) {}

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
            .serialize(Save.numbered(Codec.unboundedMap(Codec.STRING.xmap(Anatomy::shared, s -> s), Codec.FLOAT).xmap(Injuries::copy, s -> s)))
            .build();

    private static final TagKey<DamageType> IS_BLUNT = TagKey.create(Registries.DAMAGE_TYPE, id("blunt"));
    private static final TagKey<DamageType> IS_PIERCE = TagKey.create(Registries.DAMAGE_TYPE, id("pierce"));
    private static final TagKey<Item> CUTS = TagKey.create(Registries.ITEM, id("cuts")), PIERCES = TagKey.create(Registries.ITEM, id("pierces"));
    private static final TagKey<EntityType<?>> CLAWS = TagKey.create(Registries.ENTITY_TYPE, id("claws"));
    private static final TagKey<EntityType<?>> BITES = TagKey.create(Registries.ENTITY_TYPE, id("bites"));

    private static final int RESULT = Hitboxes.RESULT;
    private static final Map<LivingEntity, String> LAST_HIT = new WeakHashMap<>();
    /** Fall damage from which a player lands hard. */
    private static final float HARD_FALL = 4;
    /** What is left of a cracked cast. */
    private static final float CRACKED = 0.5f;

    /** Share of a wounding blow that players feel at once, as health points. */
    private static final float SHOCK = 0.35f;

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

    static void onDamage(LivingDamageEvent.Pre e) {
        var victim = e.getEntity();
        if (victim.level().isClientSide || !(e.getNewDamage() > 0)) return;
        if (e.getSource().is(DamageTypes.DROWN)) e.setNewDamage(Bodies.inWater(victim, e.getNewDamage()));
        // A bee leaves a stinger in living flesh, not a stab wound.
        if (e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.animal.Bee && Anatomy.of(victim) != null && Bodies.of(victim) == Bodies.Kind.FLESH) {
            Stings.sting(victim);
            if (victim instanceof Player && !Vitals.out(victim)) e.setNewDamage(shock(victim, e.getNewDamage()));
            return;
        }
        Kind kind = Undead.biting != null && e.getSource().getDirectEntity() == Undead.biting ? Kind.BITE : kind(e.getSource());
        if (kind == null) return;
        var blow = blow(kind, victim, e.getSource(), e.getNewDamage());
        if (kind == Kind.BITE && Undead.biting != null) blow = new Blow(kind, blow.damage, Undead.bitePlace(victim), blow.origin, blow.direction, null, false);
        boolean headless = Pieces.ruined(of(victim)), ours = Armor.ours(victim, e.getSource());
        var pegs = Prosthetics.worn(of(victim));
        var result = hit(victim, blow, ours);
        if (result != null && blow.arrow != null) Stuck.takeTrident(e.getSource());
        // Wood and iron neither bleed nor hurt.
        if (result != null && pegs.contains(result.region) && (kind == Kind.CUT || kind == Kind.PIERCE || kind == Kind.PROJECTILE || kind == Kind.BLUNT || kind == Kind.BITE)) {
            e.setNewDamage(0);
            return;
        }
        // Armour that stops the teeth stops the infection.
        if (result != null && kind == Kind.BITE && e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.monster.Zombie && result.letIn > 0.3f) Undead.bitten(victim, result.region);
        if (result != null) Scrapes.after(victim, e.getSource(), e.getNewDamage());
        if (result != null && (blow.kind == Kind.CUT || blow.kind == Kind.PIERCE || blow.kind == Kind.SEVER) && e.getSource().getDirectEntity() instanceof LivingEntity attacker) Drips.cut(attacker);
        if (result != null && ours) {
            e.setNewDamage(blow.damage * result.letIn);
            if (Armor.afterHit(victim, e.getSource(), kind, result, blow.damage) && victim instanceof Player && result.letIn < 0.6f) Vitals.react(victim, "armor_hit");
        }
        // Nobody lives on in two halves.
        if (result != null && Pieces.ruined(of(victim)) && !headless) e.setNewDamage(victim.getMaxHealth() * 10);
        // For people the wound itself decides what happens next. Only someone who is already down is finished off.
        // A blow worth all health, such as a fall from a tower, still kills at once.
        if (victim instanceof Player && !Vitals.out(victim) && e.getNewDamage() < victim.getMaxHealth()) {
            e.setNewDamage(shock(victim, e.getNewDamage()));
        }
        if (result != null && e.getNewDamage() < victim.getHealth()) Tumbles.afterHit(victim, e.getSource(), blow, result);
    }

    static float shock(LivingEntity victim, float damage) {
        return Math.min(damage * SHOCK, Math.max(0, victim.getHealth() - 1));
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
        var anatomy = Anatomy.of(victim);
        if (anatomy == null) return null;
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

        Engine.hit(in, used, out, RESULT + size);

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
                vec(2), vec(5), exit < 0 ? null : anatomy.regions().get(exit), vec(9), out.getFloat(12 * 4), vec(13));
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
        victim.setData(STATE, after);
        Vitals.watch(victim);
        LAST_HIT.put(victim, result.region);
        Marks.add(victim, anatomy, result, blow.claws, state, after);
        Pieces.drop(victim, anatomy, state, after, blow);
        Grafts.cut(victim, anatomy, state, after);
        if (blow.arrow != null) Stuck.land(victim, anatomy, blow.arrow, result, blow.damage * 20 / victim.getMaxHealth());
        if (after.keySet().stream().anyMatch(k -> k.endsWith(".lost"))) Stuck.loseWith(victim);
        Bodies.afterHit(victim, blow.kind, result, blow.damage * 20 / victim.getMaxHealth());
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
            if (percent == 0 || key.endsWith(".at") || key.endsWith(".foreign")) return;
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
