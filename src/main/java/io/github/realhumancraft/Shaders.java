package io.github.realhumancraft;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Asks Iris (or Oculus, which keeps the same interface) whether a shader pack is on, without needing either. */
final class Shaders {
    private static MethodHandle inUse, switchOn;
    /** Stands in for a shader pack in the self-test. */
    static boolean pretended;

    static {
        try {
            var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var config = Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig");
            var lookup = MethodHandles.publicLookup();
            Object instance = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            Object settings = lookup.findVirtual(api, "getConfig", MethodType.methodType(config)).invoke(instance);
            inUse = lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(instance);
            switchOn = lookup.findVirtual(config, "setShadersEnabledAndApply", MethodType.methodType(void.class, boolean.class)).bindTo(settings);
        } catch (Throwable notInstalled) {
            // Then there are no shaders either.
        }
    }

    static boolean active() {
        try {
            return pretended || inUse != null && (boolean) inUse.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    /** Only ever called when the player presses the button for it. */
    static void switchOff() {
        pretended = false;
        try {
            if (switchOn != null) switchOn.invokeExact(false);
        } catch (Throwable e) {
            RealHumanCraft.LOG.warn("Iris did not switch its shaders off", e);
        }
    }

    /** Shaders on a graphics card that already has enough to do with the game. */
    static boolean tooHeavy() {
        return active() && !Hardware.strong();
    }

    private Shaders() {}
}
