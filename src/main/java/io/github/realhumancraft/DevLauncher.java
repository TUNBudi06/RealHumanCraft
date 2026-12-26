package io.github.realhumancraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Double-clicking the jar inside the project opens Minecraft with the mod. Players put the jar in their mods folder instead. */
public final class DevLauncher {
    public static void main(String[] args) throws Exception {
        Path jar = Path.of(DevLauncher.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path project = jar.resolve("../../..").normalize();
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        Path gradlew = project.resolve(windows ? "gradlew.bat" : "gradlew");
        if (!Files.exists(gradlew)) {
            System.out.println("RealHumanCraft adalah mod NeoForge 1.21.1. Taruh file ini di folder mods Minecraft.");
            return;
        }
        List<String> command = new ArrayList<>(List.of(gradlew.toString(), "runClient"));
        Path result = null;
        for (int i = 0; i + 1 < args.length; i += 2) {
            String property = switch (args[i]) {
                case "--screenshot" -> "screenshot";
                case "--self-test" -> "selftest";
                default -> throw new IOException("Unknown option: " + args[i]);
            };
            result = Path.of(args[i + 1]).toAbsolutePath();
            Files.deleteIfExists(result);
            command.add("-Prhc." + property + "=" + result);
        }
        int code = new ProcessBuilder(command).directory(project.toFile()).inheritIO().start().waitFor();
        System.exit(code == 0 && result != null && !Files.exists(result) ? 1 : code);
    }
}
