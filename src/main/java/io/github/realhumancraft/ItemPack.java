package io.github.realhumancraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Minecraft's weapons and tools in 3D, made by art-source/items3d.py, as a resource pack of the mod's own. Minecraft
 * leaves such a pack off, so it is switched on the first time; a player who takes it out again is left alone.
 */
final class ItemPack {
    private static final String PATH = "resourcepacks/item_models", PACK = "mod/" + RealHumanCraft.ID + ":" + PATH;
    private static final Path SEEN = FMLPaths.CONFIGDIR.get().resolve(RealHumanCraft.ID + "-item-models.seen");
    private static boolean toKeep;

    static void register(IEventBus modBus) {
        modBus.addListener((AddPackFindersEvent e) -> {
            if (e.getPackType() != PackType.CLIENT_RESOURCES) return;
            e.addPackFinders(ResourceLocation.fromNamespaceAndPath(RealHumanCraft.ID, PATH), PackType.CLIENT_RESOURCES,
                    Component.translatable("realhumancraft.pack.item_models"), PackSource.BUILT_IN, false, Pack.Position.TOP);
            var chosen = Minecraft.getInstance().options.resourcePacks;
            if (!Files.exists(SEEN) && !chosen.contains(PACK)) {
                chosen.add(0, PACK); // the lowest of the chosen ones, so that any other pack with these items wins
                toKeep = true;
            }
        });
        // Saved once the game is up: earlier, the keys of mods are not yet known and would be lost from the file.
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            if (!toKeep) return;
            toKeep = false;
            Minecraft.getInstance().options.save();
            try {
                Files.writeString(SEEN, "The 3D item pack was switched on once.\n");
            } catch (IOException failed) {
                RealHumanCraft.LOG.warn("could not note that the item pack was switched on", failed);
            }
        });
    }

    private ItemPack() {}
}
