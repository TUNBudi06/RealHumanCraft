package io.github.realhumancraft;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;

/** /bodysim status | costs | bench | ragdoll &lt;mob&gt; | corpses clear | hit &lt;part&gt; &lt;kind&gt; &lt;damage&gt; | body | heal | bleed &lt;part or organ&gt;
 * | amputate &lt;part&gt; | stabilize | revive &lt;player&gt; | faint | set &lt;vital&gt; &lt;percent&gt; | pass &lt;seconds&gt;
 * | ai debug | ai &lt;mob&gt; rust|vanilla | record | devices | export | net | memory | data [clean] | embed &lt;arrow&gt; &lt;part&gt; | poison &lt;kind&gt; | infect &lt;part&gt; | clean | panic [part]. The client adds /bodysim gpu and device. */
final class BodySimCommand {
    /** Switches a kind over at once; living mobs keep their target, place and wounds. */
    static int ai(CommandSourceStack source, net.minecraft.world.entity.EntityType<?> kind, boolean rust) {
        if (!RustAi.written(kind)) {
            source.sendFailure(Component.translatable("realhumancraft.ai.unwritten", kind.getDescription()));
            return 0;
        }
        var kinds = new java.util.ArrayList<String>(ServerConfig.RUST_AI_VANILLA.get());
        kinds.remove(RustAi.id(kind));
        if (!rust) kinds.add(RustAi.id(kind));
        ServerConfig.RUST_AI_VANILLA.set(kinds);
        if (rust) ServerConfig.RUST_AI.set(true);
        RustAi.sync();
        source.sendSuccess(() -> Component.translatable("realhumancraft.ai.kind", kind.getDescription(), rust ? "Rust" : "vanilla", RustAi.BRAINS.size()), true);
        return 1;
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context) {
        dispatcher.register(literal("bodysim").requires(s -> s.hasPermission(2))
                .then(literal("status").executes(c -> status(c.getSource())))
                .then(literal("costs").executes(c -> {
                    costs(c.getSource().getServer()).forEach(line -> c.getSource().sendSuccess(() -> line, false));
                    return 1;
                }))
                .then(literal("ai")
                        .then(literal("debug").executes(c -> {
                            var id = c.getSource().getPlayerOrException().getUUID();
                            boolean on = RustAi.WATCHERS.add(id) || !RustAi.WATCHERS.remove(id);
                            c.getSource().sendSuccess(() -> Component.translatable("realhumancraft.ai.debug", on ? "on" : "off"), false);
                            return 1;
                        }))
                        .then(argument("mob", ResourceArgument.resource(context, Registries.ENTITY_TYPE)).suggests(SuggestionProviders.SUMMONABLE_ENTITIES)
                                .then(literal("rust").executes(c -> ai(c.getSource(), ResourceArgument.getSummonableEntityType(c, "mob").value(), true)))
                                .then(literal("vanilla").executes(c -> ai(c.getSource(), ResourceArgument.getSummonableEntityType(c, "mob").value(), false)))))
                .then(literal("bench").executes(c -> bench(c.getSource())))
                .then(literal("record").executes(c -> record(c.getSource())))
                .then(literal("devices").executes(c -> devices(c.getSource())))
                .then(literal("export").executes(c -> export(c.getSource())))
                .then(literal("ragdoll").then(argument("mob", ResourceArgument.resource(context, Registries.ENTITY_TYPE))
                        .suggests(SuggestionProviders.SUMMONABLE_ENTITIES)
                        .executes(c -> ragdoll(c.getSource(), ResourceArgument.getSummonableEntityType(c, "mob").value()))))
                .then(literal("corpses").then(literal("clear").executes(c -> {
                    int n = Fallen.sweep(c.getSource().getLevel());
                    c.getSource().sendSuccess(() -> Component.translatable("realhumancraft.corpses", n), true);
                    return n;
                })))
                .then(literal("hit").then(argument("part", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(parts(c.getSource()), b))
                        .then(argument("kind", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Injuries.Kind.values()).map(Injuries.Kind::id), b))
                                .then(argument("damage", FloatArgumentType.floatArg(0.1f, 1000))
                                        .executes(c -> hit(c, c.getSource().getEntityOrException()))
                                        .then(argument("target", EntityArgument.entity()).executes(c -> hit(c, EntityArgument.getEntity(c, "target"))))))))
                .then(literal("body").executes(c -> body(c.getSource(), c.getSource().getEntityOrException()))
                        .then(argument("target", EntityArgument.entity()).executes(c -> body(c.getSource(), EntityArgument.getEntity(c, "target")))))
                .then(literal("heal").executes(c -> heal(c.getSource(), c.getSource().getEntityOrException()))
                        .then(argument("target", EntityArgument.entity()).executes(c -> heal(c.getSource(), EntityArgument.getEntity(c, "target")))))
                .then(literal("bleed").then(argument("part", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(bleeders(c.getSource()), b))
                        .executes(c -> bleed(c, c.getSource().getEntityOrException()))
                        .then(argument("target", EntityArgument.entity()).executes(c -> bleed(c, EntityArgument.getEntity(c, "target"))))))
                .then(literal("amputate").then(argument("part", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(PLACES.entrySet().stream().flatMap(p -> p.getValue().region.startsWith("_") || p.getValue().at == EAR ? Stream.of("left_" + p.getKey(), "right_" + p.getKey()) : Stream.of(p.getKey())), b))
                        .executes(c -> amputate(c, c.getSource().getEntityOrException()))
                        .then(argument("target", EntityArgument.entity()).executes(c -> amputate(c, EntityArgument.getEntity(c, "target"))))))
                .then(literal("stabilize").executes(c -> stabilize(c.getSource(), c.getSource().getEntityOrException()))
                        .then(argument("target", EntityArgument.entity()).executes(c -> stabilize(c.getSource(), EntityArgument.getEntity(c, "target")))))
                .then(literal("revive").then(argument("player", EntityArgument.player()).executes(c -> revive(c.getSource(), EntityArgument.getPlayer(c, "player")))))
                .then(literal("faint").executes(c -> set(c.getSource(), "out", 10))
                        .then(argument("seconds", FloatArgumentType.floatArg(1, 600)).executes(c -> set(c.getSource(), "out", FloatArgumentType.getFloat(c, "seconds")))))
                .then(literal("set").then(argument("vital", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(SETTABLE, b))
                        .then(argument("percent", FloatArgumentType.floatArg(0, 100))
                                .executes(c -> set(c.getSource(), StringArgumentType.getString(c, "vital"), 1 - FloatArgumentType.getFloat(c, "percent") / 100)))))
                // To see decay without waiting for it; the dead cannot be picked by a selector.
                .then(literal("rot").then(argument("percent", FloatArgumentType.floatArg(0, 100)).executes(c -> {
                    var near = c.getSource().getPosition();
                    var dead = Fallen.ALL.keySet().stream().filter(e -> !e.isAlive() && e.position().distanceToSqr(near) < 64).toList();
                    dead.forEach(e -> Fallen.mark(e, Rot.ROT, FloatArgumentType.getFloat(c, "percent") / 100));
                    return dead.size();
                })))
                .then(literal("pass").then(argument("seconds", FloatArgumentType.floatArg(1, 36000)).executes(c -> pass(c.getSource(), FloatArgumentType.getFloat(c, "seconds")))))
                .then(literal("embed").then(argument("what", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("arrow", "trident"), b))
                        .then(argument("part", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(parts(c.getSource()), b))
                                .executes(c -> embed(c, c.getSource().getEntityOrException()))
                                .then(argument("target", EntityArgument.entity()).executes(c -> embed(c, EntityArgument.getEntity(c, "target")))))))
                .then(literal("poison").then(argument("kind", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(POISONS.keySet(), b))
                        .executes(c -> poison(c, 0.5f))
                        .then(argument("percent", FloatArgumentType.floatArg(1, 100)).executes(c -> poison(c, FloatArgumentType.getFloat(c, "percent") / 100)))))
                .then(literal("infect").then(argument("part", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(parts(c.getSource()), b))
                        .executes(c -> infect(c))))
                .then(literal("clean").executes(c -> clean(c.getSource())))
                .then(literal("net").executes(c -> net(c.getSource())))
                .then(literal("folk").executes(c -> folk(c.getSource())).then(literal("watch").executes(c -> {
                    var player = c.getSource().getPlayerOrException();
                    boolean on = FolkSync.watch(player);
                    say(c.getSource(), on ? "folk.watch.on" : "folk.watch.off");
                    return 1;
                })))
                .then(literal("data").executes(c -> data(c.getSource())).then(literal("clean").executes(c -> cleanData(c.getSource()))))
                .then(literal("memory").executes(c -> memory(c.getSource())))
                .then(literal("panic").executes(c -> panic(c, "vitals")).then(argument("part", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Engine.Part.values()).map(p -> p.name().toLowerCase(Locale.ROOT)), b))
                        .executes(c -> panic(c, StringArgumentType.getString(c, "part"))))));
    }

    /** Makes Rust fail on purpose, to see that the game goes on. */
    private static int panic(CommandContext<CommandSourceStack> c, String name) {
        for (var part : Engine.Part.values()) {
            if (!part.name().equalsIgnoreCase(name)) continue;
            NativeEngine.panicNext(part.ordinal());
            say(c.getSource(), "panic", part.title());
            return 1;
        }
        c.getSource().sendFailure(Component.translatable("realhumancraft.hit.unknown", name));
        return 0;
    }

    private static int status(CommandSourceStack source) {
        say(source, "status.engine", engineName(), NativeEngine.PLATFORM);
        say(source, "status.batch", BodyBatch.SERVER.count(), num(BodyBatch.SERVER.micros()));
        say(source, "status.tick", num(source.getServer().getAverageTickTimeNanos() / 1e6));
        if (Injuries.micros > 0) say(source, "status.hit", num(Injuries.micros));
        say(source, "status.vitals", Vitals.count, num(Vitals.micros));
        var body = source.getEntity() == null ? null : BodyBatch.SERVER.read(source.getEntity());
        if (body != null) say(source, "panel.body", num(body.mass()), num(body.speed()), num(body.momentum()));
        return BodyBatch.SERVER.count();
    }

    /** Half a minute of watching, then what took the most. */
    private static int record(CommandSourceStack source) {
        var server = source.getServer();
        boolean started = PerfLog.record(30, lines -> server.execute(() -> lines.forEach(line -> source.sendSuccess(() -> line, false))));
        say(source, started ? "record.started" : "record.busy");
        return started ? 1 : 0;
    }

    /** Where every system runs, and what each device did lately. */
    private static int devices(CommandSourceStack source) {
        List<String> only = new ArrayList<>();
        for (var system : Cost.values()) {
            // Cards belong to a client; a server without one has nothing to choose.
            if (!system.gpu) only.add(system.name().toLowerCase(Locale.ROOT));
            else if (FMLEnvironment.dist.isClient()) say(source, "devices.system", system.title(), ClientConfig.compute(system).getTranslatedName(),
                    system.stopped ? Component.translatable("realhumancraft.devices.stopped") : Component.empty());
        }
        say(source, "devices.cpuOnly", String.join(", ", only));
        PerfLog.latest().forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return only.size();
    }

    private static int export(CommandSourceStack source) {
        var file = PerfLog.export();
        if (file == null) source.sendFailure(Component.translatable("realhumancraft.export.none"));
        else say(source, "export.done", file);
        return file == null ? 0 : 1;
    }

    /** What every system on the server costs. */
    static List<Component> costs(MinecraftServer server) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("realhumancraft.costs.server", num(server.getAverageTickTimeNanos() / 1e6), DeviceConfig.TICK_LIMIT.get(), num(RealHumanCraft.tickMicros / 1000), Cost.detail(Cost.Side.SERVER.level)));
        for (var c : Cost.values()) if (c.side == Cost.Side.SERVER) lines.add(c.line());
        return lines;
    }

    private static int memory(CommandSourceStack source) {
        double mb = 1 << 20;
        var java = Runtime.getRuntime();
        say(source, "memory.java", num((java.totalMemory() - java.freeMemory()) / mb), num(java.maxMemory() / mb));
        say(source, "memory.rust", num(NativeEngine.memory(0) / mb), num(NativeEngine.memory(1) / mb));
        say(source, "memory.bodies", Vitals.wounded().size(), num(Vitals.memory() / 1024.0), ServerConfig.BODY_MEMORY.get());
        say(source, "memory.cache", num(NativeEngine.memory(2) / 1024.0), Anatomy.FILES.inUse(), Anatomy.count());
        return 1;
    }

    /** What bodies cost in the network. */
    private static int net(CommandSourceStack source) {
        for (var t : Net.Traffic.values()) {
            say(source, "net", Component.translatable("realhumancraft.net." + t.name().toLowerCase(Locale.ROOT)), num(t.out / 1024), num(t.sent.sum() / 1024.0));
        }
        say(source, "net.limit", ServerConfig.BANDWIDTH.get(), Net.late, Net.bodies());
        return Net.bodies();
    }

    /** Everything alive that carries any data of this mod, in all loaded worlds. */
    private static List<LivingEntity> marked(CommandSourceStack source) {
        List<LivingEntity> found = new ArrayList<>();
        for (var level : source.getServer().getAllLevels()) for (var e : level.getAllEntities()) {
            if (e instanceof LivingEntity l && Save.TYPES.get().stream().anyMatch(l::hasData)) found.add(l);
        }
        return found;
    }

    /** Who the nearest villager within eight blocks is. */
    private static int folk(CommandSourceStack source) {
        var at = source.getPosition();
        var near = source.getLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.AbstractVillager.class, new net.minecraft.world.phys.AABB(at, at).inflate(8), v -> v.isAlive());
        var villager = near.stream().min(java.util.Comparator.comparingDouble(v -> v.distanceToSqr(at))).orElse(null);
        var who = villager == null ? null : Identity.of(villager);
        if (who == null) {
            say(source, "folk.none");
            return 0;
        }
        var traits = net.minecraft.network.chat.Component.empty();
        for (int i = 0; i < Identity.TRAITS.size(); i++) {
            if (i > 0) traits.append(", ");
            traits.append(net.minecraft.network.chat.Component.translatable("realhumancraft.trait." + Identity.TRAITS.get(i))).append(" " + who.traits().get(i));
        }
        say(source, "folk", who.name(), who.age(), traits, net.minecraft.network.chat.Component.translatable("realhumancraft.like." + who.like().replace(' ', '_')));
        var needs = net.minecraft.network.chat.Component.empty();
        var now = villager.getData(Identity.NEED);
        for (int i = 0; i < Identity.NEEDS.size() && i < now.size(); i++) {
            if (i > 0) needs.append(", ");
            needs.append(net.minecraft.network.chat.Component.translatable("realhumancraft.need." + Identity.NEEDS.get(i))).append(" " + Math.round(now.get(i) * 100) + "%");
        }
        say(source, "folk.needs", needs);
        Identity.choose(villager);
        var wants = Identity.WANTS.get(villager);
        if (wants != null) say(source, "folk.wants", net.minecraft.network.chat.Component.translatable("realhumancraft.choice." + Identity.CHOICES.get((int) wants[0])));
        return 1;
    }

    private static int data(CommandSourceStack source) {
        var all = marked(source);
        long players = all.stream().filter(e -> e instanceof Player).count();
        say(source, "data", players, all.size() - players, num(all.stream().mapToLong(Save::size).sum() / 1024.0));
        long disk = Save.disk();
        if (disk >= 0) say(source, "data.disk", num(disk / 1048576.0));
        return all.size();
    }

    /** Creatures that are still ill or bleeding simply become well; people keep everything. */
    private static int cleanData(CommandSourceStack source) {
        int cleaned = 0;
        for (var e : marked(source)) {
            if (e instanceof Player) continue;
            Save.TYPES.get().forEach(e::removeData);
            cleaned++;
        }
        say(source, "data.clean", cleaned);
        return cleaned;
    }

    /** Puts a creature three blocks ahead and kills it with an ordinary blow from the player. */
    private static int ragdoll(CommandSourceStack source, EntityType<?> type) {
        var level = source.getLevel();
        Vec3 at = source.getPosition().add(Vec3.directionFromRotation(0, source.getRotation().y).scale(3));
        if (!(type.create(level) instanceof LivingEntity victim)) {
            source.sendFailure(Component.translatable("realhumancraft.ragdoll.notAlive"));
            return 0;
        }
        victim.moveTo(at.x, at.y, at.z, source.getRotation().y + 180, 0);
        if (victim instanceof Mob mob) mob.finalizeSpawn(level, level.getCurrentDifficultyAt(victim.blockPosition()), MobSpawnType.COMMAND, null);
        level.addFreshEntityWithPassengers(victim);
        if (victim instanceof EnderDragon) {
            // It ignores blows while it can still fly off to die somewhere else.
            Health.dead(victim);
            return 1;
        }
        var player = source.getPlayer();
        Health.end(victim, player == null ? level.damageSources().generic() : level.damageSources().playerAttack(player));
        if (victim.isAlive()) victim.kill();
        return 1;
    }

    /** The body parts of whoever types the command, in both sizes: left_arm and left_forearm. */
    private static Set<String> parts(CommandSourceStack source) {
        Set<String> names = new TreeSet<>();
        if (source.getEntity() instanceof LivingEntity l && Anatomy.of(l) instanceof Anatomy a) {
            names.addAll(a.regions());
            names.addAll(a.parts());
        }
        return names;
    }

    /** Wounds the body as a blow of that kind would. */
    private static int hit(CommandContext<CommandSourceStack> c, Entity target) {
        var source = c.getSource();
        String part = StringArgumentType.getString(c, "part"), kind = StringArgumentType.getString(c, "kind");
        float damage = FloatArgumentType.getFloat(c, "damage");
        if (!(target instanceof LivingEntity victim) || !(Anatomy.of(victim) instanceof Anatomy anatomy)) {
            source.sendFailure(Component.translatable("realhumancraft.ragdoll.notAlive"));
            return 0;
        }
        var regions = regions(anatomy, part);
        var chosen = Arrays.stream(Injuries.Kind.values()).filter(k -> k.id().equals(kind)).findFirst();
        if (regions.isEmpty() || chosen.isEmpty()) {
            source.sendFailure(Component.translatable("realhumancraft.hit.unknown", regions.isEmpty() ? part : kind));
            return 0;
        }
        String region = regions.get(victim.getRandom().nextInt(regions.size()));
        var result = Injuries.hit(victim, new Injuries.Blow(chosen.get(), damage, region, null, null));
        if (Health.decides(victim)) Health.settle(victim, victim.damageSources().generic());
        else victim.hurt(victim.damageSources().generic(), damage);
        say(source, result.through() ? "hit.through" : "hit", Injuries.name(result.region()));
        return body(source, victim);
    }

    private static List<String> regions(Anatomy anatomy, String part) {
        return anatomy.regions().contains(part) ? List.of(part)
                : anatomy.regions().stream().filter(r -> anatomy.parts().get(anatomy.regions().indexOf(r)).equals(part)).toList();
    }

    /** Leaves an arrow in the body as if one had just hit it there, too slow to come out again. */
    private static int embed(CommandContext<CommandSourceStack> c, Entity target) {
        String part = StringArgumentType.getString(c, "part"), what = StringArgumentType.getString(c, "what");
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(what)).orElse(Items.AIR);
        var regions = target instanceof LivingEntity l && Anatomy.of(l) instanceof Anatomy a ? regions(a, part) : List.<String>of();
        if (regions.isEmpty() || !(item instanceof ProjectileItem)) {
            c.getSource().sendFailure(Component.translatable("realhumancraft.hit.unknown", regions.isEmpty() ? part : what));
            return 0;
        }
        Injuries.hit((LivingEntity) target, new Injuries.Blow(Injuries.Kind.PROJECTILE, 1.5f, regions.getFirst(), null, null, new Stuck.Arrow(new ItemStack(item), true), false));
        return body(c.getSource(), target);
    }

    private static final Map<String, Poison> POISONS = Map.of("venom", new Poison(1, 0, 0, 1), "food", new Poison(0, 1, 0, 1), "wither", new Poison(0, 0, 1, 1));

    private static int poison(CommandContext<CommandSourceStack> c, float share) throws CommandSyntaxException {
        String kind = StringArgumentType.getString(c, "kind");
        var player = c.getSource().getPlayerOrException();
        if (!POISONS.containsKey(kind)) {
            c.getSource().sendFailure(Component.translatable("realhumancraft.hit.unknown", kind));
            return 0;
        }
        // The dose that leaves that share in a healthy body.
        Poison.take(player, POISONS.get(kind), (float) -Math.log(1 - Math.min(share, 0.98f)));
        return body(c.getSource(), player);
    }

    /** An open wound full of germs. */
    private static int infect(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var player = c.getSource().getPlayerOrException();
        var regions = regions(Anatomy.of(player), StringArgumentType.getString(c, "part"));
        if (regions.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("realhumancraft.hit.unknown", StringArgumentType.getString(c, "part")));
            return 0;
        }
        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.CUT, 3, regions.getFirst(), null, null));
        Map<String, Float> state = Injuries.copy(Injuries.of(player));
        state.put(regions.getFirst() + ".infection", 0.7f);
        state.remove(regions.getFirst() + ".bleed");
        state.put("vital.fever", 0.6f);
        player.setData(Injuries.STATE, state);
        return body(c.getSource(), player);
    }

    /** Stands in for antiseptic until stage 6. */
    private static int clean(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        Map<String, Float> state = Injuries.copy(Injuries.of(player));
        state.keySet().removeIf(k -> k.endsWith(".infection"));
        player.setData(Injuries.STATE, state);
        return 1 + body(source, player);
    }

    /** What /bodysim set takes; 100 is full. */
    private static final List<String> SETTABLE = List.of("blood", "oxygen", "protein", "carbs", "vitamins", "water", "sleep", "weak", "numb", "adrenaline", "boost");

    /** Arteries first, then the skin of every part. */
    private static List<String> bleeders(CommandSourceStack source) {
        List<String> names = new ArrayList<>();
        if (source.getEntity() instanceof LivingEntity l && Anatomy.of(l) instanceof Anatomy a) {
            a.keys().stream().filter(k -> k.startsWith("artery") && !k.endsWith(Anatomy.LASTING)).forEach(names::add);
            names.addAll(a.regions());
        }
        return names;
    }

    private static int bleed(CommandContext<CommandSourceStack> c, Entity target) {
        String part = StringArgumentType.getString(c, "part");
        if (!(target instanceof LivingEntity victim) || !(Anatomy.of(victim) instanceof Anatomy anatomy) || !anatomy.keys().contains(part) && regions(anatomy, part).isEmpty()) {
            c.getSource().sendFailure(Component.translatable("realhumancraft.hit.unknown", part));
            return 0;
        }
        Map<String, Float> state = Injuries.copy(Injuries.of(victim));
        if (anatomy.keys().contains(part)) state.put(part, 1f);
        else for (String region : regions(anatomy, part)) {
            state.put(region + ".cut", 1f);
            state.put(region + ".bleed", 1f);
        }
        victim.setData(Injuries.STATE, state);
        Vitals.watch(victim);
        return body(c.getSource(), victim);
    }

    /** @param at how much of the region stays, or minus the fingers that go */
    private record Place(String region, float at) {}

    private static final float EAR = -1f / 31;

    /** Every place where a body comes apart; those of limbs need a side in front. */
    static final Map<String, Place> PLACES = Map.ofEntries(Map.entry("shoulder", new Place("_upper_arm", 0.17f)), Map.entry("upper_arm", new Place("_upper_arm", 0.6f)),
            Map.entry("elbow", new Place("_forearm", 0)), Map.entry("forearm", new Place("_forearm", 0.42f)), Map.entry("wrist", new Place("_forearm", 0.75f)),
            Map.entry("fingers", new Place("_forearm", -1)), Map.entry("hip", new Place("_thigh", 0.17f)), Map.entry("thigh", new Place("_thigh", 0.6f)),
            Map.entry("knee", new Place("_shin", 0)), Map.entry("shin", new Place("_shin", 0.42f)), Map.entry("ankle", new Place("_shin", 0.75f)),
            Map.entry("toes", new Place("_shin", -1)), Map.entry("ear", new Place("head", EAR)), Map.entry("neck", new Place("neck", 0.5f)), Map.entry("waist", new Place("belly", 0.5f)));

    /** Takes a part off at a place in {@link #PLACES}, or where the named region begins. False if there is no such part. */
    static boolean sever(LivingEntity target, String part) {
        String side = part.startsWith("left_") ? "left_" : part.startsWith("right_") ? "right_" : "", what = part.substring(side.length());
        var place = PLACES.get(what);
        boolean limb = place == null || place.region.startsWith("_") || place.at == EAR;
        if (limb && side.isEmpty() || !(Anatomy.of(target) instanceof Anatomy anatomy)) return false;
        var regions = regions(anatomy, place == null ? part : place.region.startsWith("_") ? side + place.region.substring(1) : place.region);
        if (regions.isEmpty()) return false;
        float at = place == null ? 0 : place.at == EAR && side.equals("right_") ? 2 * EAR : place.at;
        // Blows count for a body of 20 health points.
        Injuries.hit(target, new Injuries.Blow(Injuries.Kind.SEVER, at * target.getMaxHealth() / 20, regions.getFirst(), null, null));
        if (Pieces.ruined(Injuries.of(target)) && target.isAlive()) Vitals.fallApart(target);
        return true;
    }

    private static int amputate(CommandContext<CommandSourceStack> c, Entity target) {
        String part = StringArgumentType.getString(c, "part");
        if (target instanceof LivingEntity l && sever(l, part)) return body(c.getSource(), target);
        c.getSource().sendFailure(Component.translatable("realhumancraft.hit.unknown", part));
        return 0;
    }

    private static int revive(CommandSourceStack source, ServerPlayer player) {
        String why = player.isAlive() ? "alive" : Ghost.hopeless(player);
        if (why == null && Ghost.revive(player)) {
            source.sendSuccess(() -> Component.translatable("realhumancraft.revived", player.getDisplayName()), true);
            return 1;
        }
        source.sendFailure(Component.translatable("realhumancraft.hopeless." + why));
        return 0;
    }

    private static int stabilize(CommandSourceStack source, Entity target) {
        if (!(target instanceof LivingEntity victim)) return 0;
        Vitals.stabilise(victim);
        return 1 + body(source, victim);
    }

    private static int set(CommandSourceStack source, String vital, float value) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!vital.equals("out") && !SETTABLE.contains(vital)) {
            source.sendFailure(Component.translatable("realhumancraft.hit.unknown", vital));
            return 0;
        }
        Map<String, Float> state = Injuries.copy(Injuries.of(player));
        state.put("vital." + vital, value);
        player.setData(Injuries.STATE, state);
        return 1;
    }

    /** Lets the body live through some time at once, as if awake and standing still. */
    private static int pass(CommandSourceStack source, float seconds) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        Vitals.live(List.of(player), seconds, 0, Vitals.NOTHING);
        return 1 + body(source, player);
    }

    private static int body(CommandSourceStack source, Entity target) {
        if (!(target instanceof LivingEntity victim)) return 0;
        var lines = Injuries.describe(Injuries.of(victim), Bodies.of(victim));
        if (lines.isEmpty()) say(source, "body.healthy", victim.getDisplayName());
        lines.addAll(0, Vitals.describe(Injuries.of(victim), victim instanceof Player));
        if (victim instanceof Player p) Exam.of(p);
        for (Component line : lines) source.sendSuccess(() -> line, false);
        return lines.size();
    }

    private static int heal(CommandSourceStack source, Entity target) {
        if (!(target instanceof LivingEntity victim)) return 0;
        victim.removeData(Injuries.STATE);
        victim.removeData(Marks.MARKS);
        Stuck.drop(victim);
        victim.removeData(Stuck.STUCK);
        victim.removeData(Exam.LAST);
        if (victim instanceof Player) victim.removeEffect(MobEffects.CONFUSION);
        Health.fill(victim);
        say(source, "body.healthy", victim.getDisplayName());
        return 1;
    }

    private static int bench(CommandSourceStack source) {
        for (int bodies : new int[] {1, 100, 10_000}) {
            ByteBuffer in = Engine.buffer(bodies * Engine.INPUT), out = Engine.buffer(bodies * Engine.OUTPUT);
            for (int i = 0; i < bodies * Engine.INPUT; i++) in.putFloat(i * 4, 0.5f + i % 7);
            say(source, "bench", bodies, num(time(in, out, bodies)));
        }
        return 1;
    }

    /** Average microseconds per batch, after a warm-up. */
    private static double time(ByteBuffer in, ByteBuffer out, int bodies) {
        int runs = Math.max(20, 200_000 / bodies);
        for (int i = 0; i < runs; i++) Engine.step(in, out, bodies);
        long start = System.nanoTime();
        for (int i = 0; i < runs; i++) Engine.step(in, out, bodies);
        return (System.nanoTime() - start) / 1000.0 / runs;
    }

    static Component engineName() {
        return Component.translatable("realhumancraft.engine.rust");
    }

    static String num(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void say(CommandSourceStack source, String key, Object... args) {
        Component text = Component.translatable("realhumancraft." + key, args);
        source.sendSuccess(() -> text, false);
    }

    private BodySimCommand() {}
}
