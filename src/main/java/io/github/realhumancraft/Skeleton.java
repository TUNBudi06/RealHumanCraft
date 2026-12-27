package io.github.realhumancraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.minecraft.util.GsonHelper;

/** One data/&lt;modid&gt;/skeleton/&lt;entity&gt;.json. The format is described in docs/kerangka.md. */
record Skeleton(String root, boolean loose, boolean soft, Map<String, Part> parts) {
    /** Limits are x, y, z minimums, then maximums, in degrees; null when the file leaves them out. */
    record Part(String parent, float mass, boolean rigid, float[] limits, Bend bend) {
        Part bent(Bend other) {
            return new Part(parent, mass, rigid, limits, other);
        }
    }

    record Bend(float at, float[] limits) {}

    static final Skeleton AUTOMATIC = new Skeleton("", false, false, Map.of());

    /** Reads a file on top of its template, which {@code files} looks up. */
    static Skeleton parse(JsonObject json, Function<String, JsonObject> files) {
        Skeleton base = AUTOMATIC;
        // A template can't have its own template, so files can't refer to each other in a circle.
        if (json.has("template")) {
            String id = GsonHelper.getAsString(json, "template");
            JsonObject template = files.apply(id);
            if (template == null) throw new IllegalArgumentException("no such template: " + id);
            base = parse(template, none -> null);
        }
        Map<String, Part> parts = new LinkedHashMap<>();
        for (var e : GsonHelper.getAsJsonObject(json, "parts", new JsonObject()).entrySet()) {
            JsonObject p = GsonHelper.convertToJsonObject(e.getValue(), e.getKey());
            Bend bend = null;
            if (p.has("bend")) {
                JsonObject b = GsonHelper.getAsJsonObject(p, "bend");
                float at = GsonHelper.getAsFloat(b, "at", 0.5f);
                if (!(at > 0 && at < 1)) throw new IllegalArgumentException(e.getKey() + ": bend.at must be between 0 and 1");
                bend = new Bend(at, limits(b));
            }
            parts.put(e.getKey(), new Part(GsonHelper.getAsString(p, "parent", ""), GsonHelper.getAsFloat(p, "mass", 0),
                    GsonHelper.getAsBoolean(p, "rigid", false), limits(p), bend));
        }
        // The file's own entries come first, so they win over the template's patterns.
        base.parts.forEach(parts::putIfAbsent);
        return new Skeleton(GsonHelper.getAsString(json, "root", base.root), GsonHelper.getAsBoolean(json, "loose", base.loose),
                GsonHelper.getAsBoolean(json, "soft", base.soft), parts);
    }

    /** An exact name wins; otherwise the first pattern with a * that fits. */
    Part part(String name) {
        Part exact = parts.get(name);
        if (exact != null) return exact;
        for (var e : parts.entrySet()) {
            if (e.getKey().contains("*") && Pattern.matches(Pattern.quote(e.getKey()).replace("*", "\\E.*\\Q"), name)) return e.getValue();
        }
        return null;
    }

    private static float[] limits(JsonObject o) {
        if (!o.has("x") && !o.has("y") && !o.has("z")) return null;
        float[] limits = new float[6];
        for (int axis = 0; axis < 3; axis++) {
            JsonArray range = GsonHelper.getAsJsonArray(o, "xyz".substring(axis, axis + 1), null);
            if (range == null) continue;
            float lo = range.get(0).getAsFloat(), hi = range.get(1).getAsFloat();
            if (!(lo <= hi)) throw new IllegalArgumentException("limits must be [smallest, largest]: " + range);
            limits[axis] = lo;
            limits[axis + 3] = hi;
        }
        return limits;
    }
}
