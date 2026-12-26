package io.github.realhumancraft;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(RealHumanCraft.ID)
public final class RealHumanCraft {
    static final String ID = "realhumancraft";
    static final Logger LOG = LogUtils.getLogger();

    public RealHumanCraft() {
        Engine.init(FMLPaths.GAMEDIR.get());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> BodySimCommand.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            BodyBatch.SERVER.begin();
            for (ServerLevel level : e.getServer().getAllLevels()) BodyBatch.SERVER.add(level.getAllEntities());
            BodyBatch.SERVER.run();
        });
        // Lets go of the closed world's entities.
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> BodyBatch.SERVER.begin());
    }
}
