package io.github.realhumancraft;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

/** Skeleton files: read from data packs on the server, then sent to every player. */
final class Skeletons {
    record Payload(Map<ResourceLocation, String> files) implements CustomPacketPayload {
        static final Type<Payload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RealHumanCraft.ID, "skeletons"));
        static final StreamCodec<ByteBuf, Payload> CODEC = ByteBufCodecs.<ByteBuf, ResourceLocation, String, Map<ResourceLocation, String>>map(
                HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.STRING_UTF8).map(Payload::new, Payload::files);

        @Override
        public Type<Payload> type() {
            return TYPE;
        }
    }

    /** Only checked and kept as text here, because every client reads them for itself. */
    static final Shelf<String> FILES = new Shelf<>("skeleton", 1) {
        @Override
        byte[] compile(JsonElement json, Function<ResourceLocation, JsonElement> files) {
            return json.toString().getBytes(StandardCharsets.UTF_8);
        }

        @Override
        String read(byte[] page) {
            return new String(page, StandardCharsets.UTF_8);
        }
    };

    static Payload payload() {
        Map<ResourceLocation, String> text = new HashMap<>();
        for (var id : FILES.names()) if (FILES.page(id) instanceof byte[] page) text.put(id, FILES.read(page));
        return new Payload(text);
    }

    /** Client side: ready to use, by entity id. */
    private static Map<ResourceLocation, Skeleton> received = Map.of();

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

    private Skeletons() {}
}
