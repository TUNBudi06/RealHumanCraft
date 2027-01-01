package io.github.realhumancraft;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The keys of docs/tombol.md: one meaning for each press in each situation, and none on Minecraft's own defaults. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class KeyTests {
    @GameTest(template = "empty")
    public static void everyPressHasOneMeaningInEachSituation(GameTestHelper test) {
        var clashes = KeyPlan.clashes();
        test.assertTrue(clashes.isEmpty(), "keys clash: " + clashes);
        var vanilla = KeyPlan.onVanilla();
        test.assertTrue(vanilla.isEmpty(), "on vanilla keys: " + vanilla);
        // Every situation in which the mod's own keys mean something knows what each of them does.
        for (var use : KeyPlan.ALL) {
            test.assertTrue(use.key().contains(":") || KeyPlan.names().contains(use.key()), use.action() + " has no key " + use.key());
        }
        // Each can be found and changed in Controls: it has a part there, and a name in both languages.
        for (var lang : new String[] {"en_us", "id_id"}) {
            var words = words(lang);
            for (var name : KeyPlan.names()) {
                test.assertTrue(KeyPlan.GROUPS.containsKey(name), name + " is in no part of Controls");
                test.assertTrue(words.has("key.realhumancraft." + name), name + " has no name in " + lang);
                test.assertTrue(words.has(KeyPlan.category(name)), KeyPlan.category(name) + " has no name in " + lang);
            }
            for (var label : KeyPlan.WHEEL) test.assertTrue(words.has("realhumancraft.wheel." + label), "the wheel's " + label + " has no name in " + lang);
            // A hint with no words would show its key next to nothing.
            for (var file : new String[] {"items", "vanilla"}) {
                try (var in = KeyTests.class.getResourceAsStream("/assets/realhumancraft/key_hints/" + file + ".json")) {
                    var hints = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("hints");
                    for (var hint : hints) {
                        String label = hint.getAsJsonObject().get("label").getAsString();
                        test.assertTrue(words.has("realhumancraft.hint." + label), "the hint " + label + " has no words in " + lang);
                    }
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        test.succeed();
    }

    private static com.google.gson.JsonObject words(String lang) {
        try (var in = KeyTests.class.getResourceAsStream("/assets/realhumancraft/lang/" + lang + ".json")) {
            return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private KeyTests() {}
}
