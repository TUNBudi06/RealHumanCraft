package io.github.realhumancraft;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;

/** Skeleton files: read from data packs on the server, then sent to every player. */
final class Skeletons extends SimpleJsonResourceReloadListener {
    record Payload(Map<ResourceLocation, String> files) implements CustomPacketPayload {
        static final Type<Payload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RealHumanCraft.ID, "skeletons"));
        static final StreamCodec<ByteBuf, Payload> CODEC = ByteBufCodecs.<ByteBuf, ResourceLocation, String, Map<ResourceLocation, String>>map(
                HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.STRING_UTF8).map(Payload::new, Payload::files);

        @Override
        public Type<Payload> type() {
            return TYPE;
        }
    }

    static volatile Payload loaded = new Payload(Map.of());

    /** Client side: ready to use, by entity id. */
    private static Map<ResourceLocation, Skeleton> received = Map.of();

    Skeletons() {
        super(new Gson(), "skeleton");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, String> text = new HashMap<>();
        files.forEach((id, json) -> text.put(id, json.toString()));
        loaded = new Payload(text);
        RealHumanCraft.LOG.info("Loaded {} skeleton files", text.size());
    }

    static void receive(Payload payload) {
        Map<ResourceLocation, Skeleton> result = new HashMap<>();
        Map<String, JsonObject> files = new HashMap<>();
        payload.files.forEach((id, text) -> {
            if (JsonParser.parseString(text) instanceof JsonObject o) files.put(id.toString(), o);
        });
        files.forEach((id, json) -> {
            try {
                result.put(ResourceLocation.parse(id), Skeleton.parse(json, files::get));
            } catch (RuntimeException e) {
                RealHumanCraft.LOG.error("Skeleton file {} is not usable, that creature gets an automatic skeleton: {}", id, e.getMessage());
            }
        });
        received = result;
    }

    static Skeleton of(EntityType<?> type) {
        return received.getOrDefault(BuiltInRegistries.ENTITY_TYPE.getKey(type), Skeleton.AUTOMATIC);
    }

    static int count() {
        return received.size();
    }
}
