package io.github.realhumancraft;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

@Mod(RealHumanCraft.ID)
public final class RealHumanCraft {
    static final String ID = "realhumancraft";
    static final Logger LOG = LogUtils.getLogger();

    public RealHumanCraft(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Skeletons.Payload.TYPE, Skeletons.Payload.CODEC, (p, c) -> Skeletons.receive(p))
                .playToClient(Injuries.Reaction.TYPE, Injuries.Reaction.CODEC, (p, c) -> Reactions.receive(c.player().level(), p))
                .playToClient(DeathPayload.TYPE, DeathPayload.CODEC, (p, c) -> {
                    if (c.player().level().getEntity(p.entity()) instanceof LivingEntity victim) Ragdolls.onDeath(victim, p);
                }));
        modBus.addListener((RegisterEvent e) -> e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Injuries.id("injuries"), () -> Injuries.STATE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(new Skeletons());
            e.addListener(new Anatomy.Loader());
        });
        NeoForge.EVENT_BUS.addListener(Injuries::onDamage);
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) ->
                e.getRelevantPlayers().forEach(p -> PacketDistributor.sendToPlayer(p, Skeletons.loaded)));
        // Last, so a mod that prevents the death has had its say.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> {
            if (!e.getEntity().level().isClientSide) {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(e.getEntity(), DeathPayload.of(e.getEntity(), e.getSource()));
            }
        });
        Engine.init(FMLPaths.GAMEDIR.get());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> BodySimCommand.register(e.getDispatcher(), e.getBuildContext()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            BodyBatch.SERVER.begin();
            for (ServerLevel level : e.getServer().getAllLevels()) BodyBatch.SERVER.add(level.getAllEntities());
            BodyBatch.SERVER.run();
        });
        // Lets go of the closed world's entities.
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> BodyBatch.SERVER.begin());
    }
}
