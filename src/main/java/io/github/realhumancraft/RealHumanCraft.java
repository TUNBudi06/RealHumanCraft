package io.github.realhumancraft;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.slf4j.Logger;

@Mod(RealHumanCraft.ID)
public final class RealHumanCraft {
    static final String ID = "realhumancraft";
    static final Logger LOG = LogUtils.getLogger();

    /** What this mod adds to a server tick, on average. */
    static double tickMicros;
    /** Microseconds of a tick this mod may take on average; 20 ms is the hard limit. */
    private static final double OWN = 8000;

    public RealHumanCraft(IEventBus modBus, ModContainer mod) {
        // First: without Rust there is no mod to set up.
        Engine.init(FMLPaths.GAMEDIR.get());
        mod.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        mod.registerConfig(ModConfig.Type.COMMON, DeviceConfig.SPEC);
        modBus.addListener((ModConfigEvent.Loading e) -> applyWorkers(e.getConfig()));
        modBus.addListener((ModConfigEvent.Reloading e) -> applyWorkers(e.getConfig()));
        modBus.addListener((RegisterDataMapTypesEvent e) -> {
            e.register(Nutrition.MAP);
            e.register(Poison.ITEMS);
            e.register(Poison.EFFECTS);
            e.register(Armor.Plate.MAP);
        });
        modBus.addListener(Things::register);
        modBus.addListener(Clinic::register);
        modBus.addListener(Lamps::register);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(Things.REMAINS, Mob.createMobAttributes().build()));
        modBus.addListener(Watches::register);
        modBus.addListener((RegisterEvent e) -> e.register(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("folk_seed"), () -> FolkSync.SEED));
        modBus.addListener((RegisterEvent e) -> e.register(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("identity"), () -> Identity.IDENTITY));
        modBus.addListener((RegisterEvent e) -> e.register(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("needs"), () -> Identity.NEED));
        modBus.addListener((RegisterEvent e) -> e.register(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("known_by"), () -> FolkSync.KNOWN));
        modBus.addListener((RegisterEvent e) -> e.register(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("witnessed"), () -> FolkSync.WITNESSED));
        modBus.addListener((RegisterEvent e) -> e.register(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("shaken"), () -> FolkSync.SHAKEN));
        modBus.addListener((RegisterEvent e) -> e.register(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("kin"), () -> Kin.KIN));
        NeoForge.EVENT_BUS.addListener(FolkSync::met);
        NeoForge.EVENT_BUS.addListener(FolkSync::converted);
        NeoForge.EVENT_BUS.addListener(Pickup::walkedOver);
        // Under a sack a shout is only a muffled sound, and a mob's voice is hardly heard.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.ServerChatEvent e) -> {
            if (Prisoners.hooded(e.getPlayer())) e.setMessage(Component.literal(Prisoners.muffled(e.getRawText())));
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.PlayLevelSoundEvent.AtEntity e) -> {
            if (e.getEntity() instanceof LivingEntity l && !l.level().isClientSide && Prisoners.hooded(l)) e.setNewVolume(e.getNewVolume() * 0.25f);
        });
        NeoForge.EVENT_BUS.addListener(Undead::turning);
        // Before the game wakes whoever is struck.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) -> Undead.startle(e.getEntity(), e.getSource()));
        NeoForge.EVENT_BUS.addListener(FolkSync::seen);
        NeoForge.EVENT_BUS.addListener(FolkSync::tick);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Net.Keys.TYPE, Net.Keys.CODEC, (p, c) -> Net.receive(p))
                .playToClient(Net.Change.TYPE, Net.Change.CODEC, (p, c) -> Net.receive(c.player().level(), p))
                .playToClient(Anatomy.Files.TYPE, Anatomy.Files.CODEC, (p, c) -> Anatomy.FILES.receive(p.pages()))
                .playToClient(Skeletons.Payload.TYPE, Skeletons.Payload.CODEC, (p, c) -> Skeletons.receive(p))
                .playToClient(Injuries.Reaction.TYPE, Injuries.Reaction.CODEC, (p, c) -> Reactions.receive(c.player().level(), p))
                .playToServer(Prone.Ask.TYPE, Prone.Ask.CODEC, (p, c) -> Prone.ask((ServerPlayer) c.player(), p.side()))
                .playToServer(Perch.Ask.TYPE, Perch.Ask.CODEC, (p, c) -> Perch.ask((ServerPlayer) c.player(), p.what()))
                .playToServer(Pickup.Take.TYPE, Pickup.Take.CODEC, (p, c) -> Pickup.take((ServerPlayer) c.player(), p))
                .playBidirectional(Fighting.Stance.TYPE, Fighting.Stance.CODEC, (p, c) -> {
                    if (c.player() instanceof ServerPlayer from) Fighting.stance(from, p);
                    else FightingView.seen(p);
                })
                .playToServer(Pickup.Auto.TYPE, Pickup.Auto.CODEC, (p, c) -> Pickup.auto((ServerPlayer) c.player(), !Pickup.auto(c.player())))
                .playToClient(Pickup.Seen.TYPE, Pickup.Seen.CODEC, (p, c) -> PickView.receive(p))
                .playToServer(Vitals.LieDown.TYPE, Vitals.LieDown.CODEC, (p, c) -> Vitals.lieDown((ServerPlayer) c.player(), p.down()))
                .playToServer(Actions.Grab.TYPE, Actions.Grab.CODEC, (p, c) -> Actions.grab((ServerPlayer) c.player(), p.snap()))
                .playToServer(Actions.Ask.TYPE, Actions.Ask.CODEC, (p, c) -> Actions.ask((ServerPlayer) c.player(), p))
                .playToServer(Actions.Step.TYPE, Actions.Step.CODEC, (p, c) -> Actions.step((ServerPlayer) c.player(), p, ((ServerPlayer) c.player()).server.getTickCount()))
                .playToServer(Care.Turn.TYPE, Care.Turn.CODEC, (p, c) -> Care.turn((ServerPlayer) c.player(), p.target()))
                .playToServer(Care.Feel.TYPE, Care.Feel.CODEC, (p, c) -> Care.feel((ServerPlayer) c.player(), p))
                .playToServer(Care.Pin.TYPE, Care.Pin.CODEC, (p, c) -> Care.pin((ServerPlayer) c.player(), p))
                .playToClient(Care.Felt.TYPE, Care.Felt.CODEC, (p, c) -> BodyScreen.felt(p))
                .playToClient(Care.Struggle.TYPE, Care.Struggle.CODEC, (p, c) -> Struggling.receive(p))
                .playToClient(FolkSync.Told.TYPE, FolkSync.Told.CODEC, (p, c) -> FolkSync.receive(p, c.player().level().getGameTime()))
                .playToClient(FolkSync.Name.TYPE, FolkSync.Name.CODEC, (p, c) -> FolkSync.NAMES.put(p.entity(), p.name()))
                .playToClient(Splash.TYPE, Splash.CODEC, (p, c) -> Blood.receive(p))
                .playToClient(Actions.Working.TYPE, Actions.Working.CODEC, (p, c) -> Works.receive(p))
                .playToClient(Actions.Held.TYPE, Actions.Held.CODEC, (p, c) -> Works.holds(p))
                .playToServer(Bags.Open.TYPE, Bags.Open.CODEC, (p, c) -> Bags.openWorn((ServerPlayer) c.player()))
                .playToServer(Bags.Swap.TYPE, Bags.Swap.CODEC, (p, c) -> Bags.swap((ServerPlayer) c.player()))
                .playToServer(Company.Keep.TYPE, Company.Keep.CODEC, (p, c) -> Company.keep((ServerPlayer) c.player(), p.target()))
                .playToServer(Watches.Look.TYPE, Watches.Look.CODEC, (p, c) -> Watches.look((ServerPlayer) c.player()))
                .playToServer(Watches.Swap.TYPE, Watches.Swap.CODEC, (p, c) -> Watches.swap((ServerPlayer) c.player(), p.right() ? HumanoidArm.RIGHT : HumanoidArm.LEFT))
                .playToClient(Marks.Layout.TYPE, Marks.Layout.CODEC, (p, c) -> Skin.areas = p.areas())
                .playToServer(Throws.Toss.TYPE, Throws.Toss.CODEC, (p, c) -> Throws.toss((ServerPlayer) c.player(), p))
                .playToServer(Grapple.Act.TYPE, Grapple.Act.CODEC, (p, c) -> Grapple.act((ServerPlayer) c.player(), p))
                .playToServer(Fighting.Press.TYPE, Fighting.Press.CODEC, (p, c) -> Fighting.press((ServerPlayer) c.player(), p.direction()))
                .playToClient(Fighting.Strikes.TYPE, Fighting.Strikes.CODEC, (p, c) -> FightingView.receive(c.player().level(), p))
                .playToClient(Fighting.Felt.TYPE, Fighting.Felt.CODEC, (p, c) -> FightingView.felt(c.player().level(), p))
                .playToServer(Carry.Ask.TYPE, Carry.Ask.CODEC, (p, c) -> Carry.ask((ServerPlayer) c.player(), p.toss()))
                .playToClient(Carry.Told.TYPE, Carry.Told.CODEC, (p, c) -> Carry.receive(c.player().level(), p))
                .playToClient(Undead.Gripped.TYPE, Undead.Gripped.CODEC, (p, c) -> {
                    if (p.entity() == c.player().getId()) Hints.gripped = p.held();
                })
                .playToClient(Undead.Seizes.TYPE, Undead.Seizes.CODEC, (p, c) -> Clutch.seizes(c.player().level(), p))
                .playToClient(Fallen.Struck.TYPE, Fallen.Struck.CODEC, (p, c) -> Ragdolls.strike(p.entity(), p.at(), p.speed()))
                .playToServer(Ghost.Drift.TYPE, Ghost.Drift.CODEC, (p, c) -> Ghost.drift((ServerPlayer) c.player(), p))
                .playToClient(Ghost.Seen.TYPE, Ghost.Seen.CODEC, (p, c) -> GhostView.receive(c.player().level(), p))
                .playToClient(Journal.Report.TYPE, Journal.Report.CODEC, (p, c) -> DeathView.receive(p))
                .playToClient(DeathPayload.TYPE, DeathPayload.CODEC, (p, c) -> {
                    if (c.player().level().getEntity(p.entity()) instanceof LivingEntity victim) Ragdolls.onDeath(victim, p);
                }));
        modBus.addListener((RegisterEvent e) -> {
            e.register(Registries.DATA_COMPONENT_TYPE, Injuries.id("dents"), () -> Armor.DENTS);
            e.register(Registries.DATA_COMPONENT_TYPE, Injuries.id("sterile"), () -> Grafts.STERILE);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("grafts"), () -> Grafts.GRAFTS);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("injuries"), () -> Injuries.STATE);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("marks"), () -> Marks.MARKS);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("watch"), () -> Patrol.WATCH);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("stuck"), () -> Stuck.STUCK);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("posture"), () -> Posture.TYPE);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("prone"), () -> Prone.TYPE);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("perch"), () -> Perch.TYPE);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("bound"), () -> Grapple.BOUND);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("given_up"), () -> Grapple.GIVEN);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("exam"), () -> Exam.LAST);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("watches"), () -> Watches.WORN);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("back"), () -> Bags.BACK);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("flags"), () -> Care.FLAGS);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("laden"), () -> Ghost.LADEN);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("auto_pickup"), () -> Pickup.AUTO);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("captor"), () -> Grapple.CAPTOR);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("risen"), () -> Undead.RISEN);
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("captive"), () -> Grapple.CAPTIVE);
        });
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(Skeletons.FILES);
            e.addListener(Anatomy.FILES);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Gait::onIncoming);
        NeoForge.EVENT_BUS.addListener(Gait::onUse);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) -> Stretcher.hit(e.getEntity(), e.getAmount()));
        NeoForge.EVENT_BUS.addListener(Armor::onIncoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Fighting::onIncoming);
        NeoForge.EVENT_BUS.addListener(Fighting::onSweep);
        NeoForge.EVENT_BUS.addListener(Fighting::onChange);
        NeoForge.EVENT_BUS.addListener(Armor::onWear);
        NeoForge.EVENT_BUS.addListener(Armor::onShield);
        // Last, so armour and other mods have already taken their share.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Injuries::onDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Health::onHeal);
        NeoForge.EVENT_BUS.addListener(Health::onConvert);
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> Bodies.sink(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingUseTotemEvent e) -> {
            if (!e.isCanceled() && !e.getEntity().level().isClientSide && Health.decides(e.getEntity())) Vitals.stabilise(e.getEntity());
        });
        listenForBodies();
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) ->
                e.getRelevantPlayers().forEach(p -> {
                    PacketDistributor.sendToPlayer(p, Skeletons.payload(), Marks.Layout.of(Anatomy.of(p)));
                    // Whoever runs the world in the same program has them already.
                    if (!p.server.isSingleplayerOwner(p.getGameProfile()) && Net.listens(p, Anatomy.Files.TYPE)) PacketDistributor.sendToPlayer(p, new Anatomy.Files(Anatomy.FILES.pages()));
                }));
        // Last, so a mod that prevents the death has had its say.
        // What its eyes no longer show, a mob can only fight by touch.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) -> {
            if (e.getEntity() instanceof net.minecraft.world.entity.Mob mob) Undead.grope(mob);
        });
        // Steps and blows are heard by the blind, who go towards them.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.VanillaGameEvent e) -> {
            var what = e.getVanillaEvent();
            if (Undead.SIGHTLESS.isEmpty() || e.getLevel().isClientSide || e.getCause() == null || !(what.is(net.minecraft.world.level.gameevent.GameEvent.STEP) || what.is(net.minecraft.world.level.gameevent.GameEvent.ENTITY_DAMAGE)
                    || what.is(net.minecraft.world.level.gameevent.GameEvent.HIT_GROUND))) return;
            Undead.noise(e.getLevel(), e.getEventPosition(), e.getCause());
        });
        // What a villager carried goes to its family.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> {
            if (!e.isCanceled() && e.getEntity() instanceof net.minecraft.world.entity.npc.AbstractVillager v && !v.level().isClientSide) {
                Kin.inherit(v);
                if (v instanceof net.minecraft.world.entity.npc.Villager named) Graves.bury(named);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> {
            if (!e.isCanceled()) Undead.rise(e.getEntity(), e.getSource());
            if (!e.getEntity().level().isClientSide) {
                Prosthetics.died(e.getEntity());
                Pieces.died(e.getEntity(), e.getEntity().level());
                Fallen.start(e.getEntity(), Dying.of(e.getEntity(), e.getSource()));
                Journal.onDeath(e.getEntity(), e.getSource());
            }
        });
        PerfLog.start(FMLPaths.GAMEDIR.get());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> BodySimCommand.register(e.getDispatcher(), e.getBuildContext()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel l && l.dimension() == net.minecraft.world.level.Level.OVERWORLD) Clock.tick(l);
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel l) Regrowth.tick(l);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 == 0) FolkSync.watched(e.getServer());
            long start = System.nanoTime();
            BodyBatch.SERVER.begin();
            for (ServerLevel level : e.getServer().getAllLevels()) BodyBatch.SERVER.add(level.getAllEntities());
            BodyBatch.SERVER.run();
            Cost.WEIGHT.since(start);
            timed(Cost.FALLEN, () -> {
                Pieces.tick();
                Tumbles.tick(e.getServer());
                Slips.tick(e.getServer());
                Fallen.tick(e.getServer());
            });
            timed(Cost.FIGHTING, () -> {
                Fighting.tick(e.getServer());
                Wedged.tick(e.getServer());
                Throws.tick(e.getServer());
                Grapple.tick(e.getServer());
            });
            timed(Cost.MIND, () -> {
                Clever.tick(e.getServer());
            });
            timed(Cost.VITALS, () -> Vitals.tick(e.getServer()));
            timed(Cost.MIND, () -> {
                Undead.tick(e.getServer());
                Feast.tick(e.getServer());
                Patrol.tick(e.getServer());
                Builders.tick(e.getServer());
                Undead.curing(e.getServer());
            });
            timed(Cost.ACTIONS, () -> {
                Actions.tick(e.getServer().getTickCount());
                Ghost.tick();
                Pickup.tick(e.getServer());
                Prisoners.tick(e.getServer());
                Dressing.tick();
                Company.tick();
                for (var player : e.getServer().getPlayerList().getPlayers()) {
                    Bags.tick(player);
                    Stings.gestures(player);
                }
            });
            timed(Cost.WATCHES, () -> e.getServer().getPlayerList().getPlayers().forEach(Watches::tick));
            timed(Cost.NETWORK, () -> Net.tick(e.getServer()));
            Cost.Side.SERVER.tick(0, 0, load(e.getServer().getAverageTickTimeNanos() / 1e6, tickMicros, DeviceConfig.TICK_LIMIT.get()), DeviceConfig.TICK_LIMIT.get(), 0);
            Injuries.again();
            Engine.report(line -> e.getServer().getPlayerList().broadcastSystemMessage(line, false));
            long took = System.nanoTime() - start;
            tickMicros += (took / 1000.0 - tickMicros) * 0.05;
            Cost.WEIGHT.batch = BodyBatch.SERVER.count();
            Cost.VITALS.batch = Vitals.count;
            PerfLog.serverTick(took, e.getServer().getAverageTickTimeNanos() / 1e6);
        });
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            Save.open(e.getServer().getWorldPath(LevelResource.ROOT).normalize());
            Villages.open(e.getServer().getWorldPath(LevelResource.ROOT).normalize());
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.LevelEvent.Save e) -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel l && l.dimension() == net.minecraft.world.level.Level.OVERWORLD) Villages.save();
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingFallEvent e) -> UvLight.fell(e.getEntity(), e.getDistance()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartingEvent e) -> {
            ServerConfig.migrate();
            // The tests' world lies under the midday sun: a test about something else should not hang on the zombies'
            // eyes. ZombieSenseTests turns it on for itself.
            if (e.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) ServerConfig.SUN_BLINDS.set(false);
        });
        // Lets go of the closed world's entities.
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            Villages.save();
            Undead.clear();
            BodyBatch.SERVER.begin();
            Actions.clear();
            Ghost.clear();
            Pickup.clear();
            Prisoners.clear();
            Builders.clear();
            Undead.clearCures();
            Patrol.clear();
            Dressing.clear();
            Company.clear();
            Bags.clear();
            Journal.clear();
            Fallen.clear();
            Fighting.clear();
            Wedged.clear();
            Throws.clear();
            Grapple.clear();
            Clever.clear();
            RustAi.clear();
            Pieces.clear();
            Net.clear();
            Vitals.clear();
            Cost.Side.SERVER.reset();
        });
    }

    /** Milliseconds to hold against the limit of the whole server: this mod over its own share counts as much. */
    static double load(double server, double micros, int limit) {
        return Math.max(server, micros / OWN * limit);
    }

    static void timed(Cost cost, Runnable work) {
        long start = System.nanoTime();
        try {
            work.run();
        } catch (RuntimeException e) {
            // The game goes down as before, but says which system of this mod it was.
            PerfLog.failed(cost.name().toLowerCase(Locale.ROOT), null, null, e);
            throw e;
        }
        cost.since(start);
    }

    private static void applyWorkers(ModConfig config) {
        if (config.getSpec() != DeviceConfig.SPEC) return;
        PerfLog.config("common", "workers " + DeviceConfig.WORKERS.get() + ", adaptive " + DeviceConfig.ADAPTIVE.get() + ", tick limit " + DeviceConfig.TICK_LIMIT.get() + " ms, log " + DeviceConfig.PERF_LOG.get());
        NativeEngine.workers(DeviceConfig.WORKERS.get());
    }

    private static void listenForBodies() {
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide && e.getEntity() instanceof LivingEntity l && l.hasData(Injuries.STATE)) Vitals.watch(l);
            if (!e.getLevel().isClientSide && e.loadedFromDisk() && e.getEntity() instanceof Mob m && m.isAlive()) Save.migrate(m);
            // Players are brought up to date when they log in, everyone else who is new has nothing old.
            else if (!e.getLevel().isClientSide && e.getEntity() instanceof LivingEntity l && !(l instanceof Player)) Save.stamp(l);
            if (!e.getLevel().isClientSide && e.loadedFromDisk() && e.getEntity() instanceof Mob m && !m.isAlive()) Pieces.back(m);
            if (!e.getLevel().isClientSide && !e.loadedFromDisk() && e.getEntity() instanceof AbstractArrow a) Gait.onShot(a);
            if (!e.getLevel().isClientSide && e.getEntity() instanceof FallingBlockEntity b) Tumbles.onFallingBlock(b);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (!(e.getTarget() instanceof LivingEntity l)) return;
            Net.onSeen((ServerPlayer) e.getEntity(), l);
            Carry.onSeen((ServerPlayer) e.getEntity(), l);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StopTracking e) -> {
            if (e.getTarget() instanceof LivingEntity l) Net.onLost((ServerPlayer) e.getEntity(), l);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> Net.onSeen((ServerPlayer) e.getEntity(), e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone e) -> {
            if (e.isWasDeath()) Ghost.onRespawn(e.getOriginal());
            if (e.isWasDeath()) Ghost.reborn(e.getOriginal(), e.getEntity());
            // A player who respawns is new: nothing of the old format is left to bring along.
            Save.stamp(e.getEntity());
            Watches.onClone(e.getOriginal(), e.getEntity());
            Bags.onClone(e.getOriginal(), e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            Vitals.moveIn((ServerPlayer) e.getEntity());
            Save.migrate((ServerPlayer) e.getEntity());
            if (Save.newer > 0) ((ServerPlayer) e.getEntity()).sendSystemMessage(Component.translatable("realhumancraft.world.newer"));
            Save.warn((ServerPlayer) e.getEntity());
            // Saved while holding a hand: nobody does now.
            Company.stop((ServerPlayer) e.getEntity());
            Dressing.settle((ServerPlayer) e.getEntity());
        });
        // Whatever removes a body for good, its death or a command, leaves the weapons in it behind.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) -> {
            if (!e.getLevel().isClientSide && e.getEntity() instanceof LivingEntity l && l.getRemovalReason() != null && l.getRemovalReason().shouldDestroy()) {
                Stuck.drop(l);
                Grapple.gone(l);
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel level) RustAi.unload(level, e.getChunk().getPos());
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) -> {
            if (e.getLevel().isClientSide) return;
            Clever.join(e.getEntity());
            RustAi.join(e.getEntity());
            if (e.getEntity() instanceof LivingEntity l) Grapple.settle(l);
        });
        NeoForge.EVENT_BUS.addListener(Dressing::onChange);
        NeoForge.EVENT_BUS.addListener((EntityEvent.Size e) -> {
            // Asked for the first time from inside the constructor, before there is any data.
            if (e.getEntity() instanceof LivingEntity l && l.tickCount > 0) e.setNewSize(Vitals.size(l, e.getNewSize()));
            // Sitting, there is less of anyone to hit.
            if (e.getEntity() instanceof Player p && p.tickCount > 0 && Perch.sitting(p)) e.setNewSize(e.getNewSize().scale(1, 0.7f).withEyeHeight(1.05f));
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p) Prone.tick(p);
            if (e.getEntity() instanceof Player p) Perch.tick(p);
            Vitals.checkSize(e.getEntity());
            Drips.tick(e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Start e) -> {
            if (!(e.getEntity() instanceof Player p)) return;
            if (Vitals.down(p)) e.setCanceled(true);
            else if (Vitals.armHurt(p) && isMeal(e.getItem())) e.setDuration(e.getDuration() * 11 / 8);
        });
        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Finish e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            if (Nutrition.of(e.getItem()) instanceof Nutrition meal) Vitals.live(List.of(p), 0, 0, meal);
            Poison.onMeal(p, e.getItem());
            if (e.getItem().is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE)) Regrowth.whole(p);
        });
        NeoForge.EVENT_BUS.addListener(Poison::onEffect);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide) Prone.shot(e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p) Perch.hit(p, e.getNewDamage());
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) -> Perch.stop(e.getEntity()));
        // Flat on the belly there is little to see.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent e) -> {
            if (Prone.flat(e.getEntity())) e.modifyVisibility(0.5);
        });
        // A hurt leg pays for every jump; how high it goes is Gait's business.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            var gait = Gait.of(p);
            float bad = Math.max(gait.right(), gait.left());
            if (bad < 0.2f) return;
            var state = Injuries.copy(Injuries.of(p));
            state.merge("vital.pain", 0.06f * bad, (a, b) -> Math.min(1, a + b));
            p.setData(Injuries.STATE, state);
            Vitals.watch(p);
        });
        NeoForge.EVENT_BUS.addListener(Watches::onDrops);
        NeoForge.EVENT_BUS.addListener(Bags::onDrops);
        // The night that is skipped still counts for the bodies in the beds.
        NeoForge.EVENT_BUS.addListener((SleepFinishedTimeEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel level)) return;
            var sleepers = level.players().stream().filter(ServerPlayer::isSleepingLongEnough).toList();
            Vitals.live(sleepers, Math.max(0, e.getNewTime() - level.getDayTime()) / 20f, 2, Vitals.NOTHING);
        });
        NeoForge.EVENT_BUS.addListener((PlayerWakeUpEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && Vitals.injured(p) && !Vitals.out(p)) Vitals.react(p, "get_up");
        });
        // Hands that are held or tied, or that hold, do nothing else.
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (e.getTarget() instanceof LivingEntity body && Undead.sample(e.getEntity(), body, e.getHand())) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            } else if (Grapple.use(e.getEntity(), e.getTarget(), e.getHand())) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            } else if (Grapple.occupied(e.getEntity())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (Grapple.occupied(e.getEntity())) e.setCanceled(true);
            // Someone tied and led, made fast to a fence post.
            else if (e.getEntity().isShiftKeyDown() && e.getEntity().getMainHandItem().isEmpty() && Grapple.post(e.getEntity(), e.getPos())) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            } else if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && Lamps.used(e.getEntity(), e.getPos())) {
                // A light put out or lit by hand.
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (Grapple.occupied(e.getEntity())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) -> {
            if (Grapple.occupied(e.getPlayer())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands e) -> {
            if (Grapple.occupied(e.getEntity())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre e) -> {
            if (e.getPlayer().hasData(Grapple.BOUND)) e.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
        });
        // Tied mobs: no doors, crops or things off the ground, and nothing shot or called up.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityMobGriefingEvent e) -> {
            if (e.getEntity() != null && e.getEntity().hasData(Grapple.BOUND)) e.setCanGrief(false);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) -> {
            if (e.getLevel().isClientSide || e.loadedFromDisk()) return;
            var by = e.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot ? shot.getOwner()
                    : e.getEntity() instanceof net.minecraft.world.entity.projectile.EvokerFangs fangs ? fangs.getOwner() : null;
            if (by != null && by.hasData(Grapple.BOUND)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) -> {
            var by = e.getSource().getDirectEntity();
            if (Fighting.landing == null && Undead.biting == null && by != null && Grapple.harmless(by)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) -> Grapple.beaten(e.getEntity(), e.getSource().getEntity()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) -> Undead.mauled(e.getEntity(), e.getSource()));
        NeoForge.EVENT_BUS.addListener((AttackEntityEvent e) -> {
            if (Grapple.occupied(e.getEntity())) {
                e.setCanceled(true);
                return;
            }
            if (Fighting.refuse(e)) return;
            // What the blade met is a hit already; kicking and the other hand are its own business.
            if (Fighting.landing == null && Gait.kick(e)) return;
            if (Fighting.landing == null && Vitals.useless(e.getEntity(), InteractionHand.MAIN_HAND)) e.setCanceled(true);
            else if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof LivingEntity body && Fallen.struck(p, body) && !body.isAlive()) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(Scrapes::arrow);
        NeoForge.EVENT_BUS.addListener(Undead::spawning);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ExplosionEvent.Detonate e) -> {
            if (e.getLevel() instanceof ServerLevel level) Undead.noise(level, e.getExplosion().center());
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (Grapple.occupied(e.getEntity())) {
                e.setCanceled(true);
                return;
            }
            Scrapes.slash(e);
            if (Vitals.useless(e.getEntity(), e.getHand())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            // Before the next: hands that carry a body are full.
            if (e.getHand() == InteractionHand.MAIN_HAND && Carry.hands(e.getEntity()) && e.getLevel().getBlockState(e.getPos()).is(OperatingTable.BLOCK)
                    && (e.getEntity() instanceof ServerPlayer carrier ? OperatingTable.lay(carrier, e.getPos()) : Carry.by(e.getEntity()) != null)) {
                e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
                e.setCanceled(true);
            } else if (Vitals.useless(e.getEntity(), e.getHand())) e.setCanceled(true);
            else if (Clothes.wash(e.getEntity(), e.getHand(), e.getPos())) {
                e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
                e.setCanceled(true);
            } else Drips.touch(e.getEntity(), e.getPos(), e.getHitVec().getDirection(), e.getHitVec().getLocation());
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (Vitals.useless(e.getEntity(), e.getHand())) e.setCanceled(true);
            else if (e.getEntity() instanceof ServerPlayer p && e.getItemStack().is(Items.STRING)) Clothes.sew(p, e.getHand());
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if ((e.getItemStack().getItem() instanceof Things.Treatment || e.getItemStack().is(Things.STETHOSCOPE)) && e.getTarget() instanceof LivingEntity) {
                // Otherwise Minecraft would go on and use it on yourself.
                e.setCancellationResult(InteractionResult.CONSUME);
                e.setCanceled(true);
            }
            if (e.getItemStack().isEmpty() && e.getTarget() instanceof LivingEntity piece && Pieces.is(piece) && !piece.isAlive() && !Vitals.useless(e.getEntity(), e.getHand())) {
                if (e.getEntity() instanceof ServerPlayer p) Pieces.take(p, piece);
                e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
                e.setCanceled(true);
                return;
            }
            // Hands that carry a body are full, but this is where it can be put.
            if (e.getTarget() instanceof Conveyance onto && Carry.by(e.getEntity()) != null) {
                if (e.getEntity() instanceof ServerPlayer p) onto.put(p);
                e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
                e.setCanceled(true);
                return;
            }
            // A body covers its stretcher: an empty hand on the body is one on the stretcher.
            if (e.getHand() == InteractionHand.MAIN_HAND && e.getTarget() instanceof LivingEntity lying && e.getItemStack().isEmpty() && !e.getEntity().isShiftKeyDown()
                    && Stretcher.carrying(lying) instanceof Stretcher s && !Vitals.useless(e.getEntity(), e.getHand())) {
                e.setCancellationResult(s.interact(e.getEntity(), e.getHand()));
                e.setCanceled(true);
                return;
            }
            if (Vitals.useless(e.getEntity(), e.getHand())
                    || e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof LivingEntity other && (Actions.help(p, other, e.getHand()) || Bodies.repair(p, other, e.getHand()))) e.setCanceled(true);
        });
    }

    static boolean isMeal(ItemStack stack) {
        return stack.getUseAnimation() == UseAnim.EAT || stack.getUseAnimation() == UseAnim.DRINK;
    }
}
