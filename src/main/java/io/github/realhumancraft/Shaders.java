package io.github.realhumancraft;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Asks Iris (or Oculus, which keeps the same interface) whether a shader pack is on, without needing either. */
final class Shaders {
    private static final MethodHandle IN_USE = find();

    private static MethodHandle find() {
        try {
            var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var lookup = MethodHandles.publicLookup();
            Object instance = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            return lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(instance);
        } catch (Throwable notInstalled) {
            return null;
        }
    }

    static boolean active() {
        try {
            return IN_USE != null && (boolean) IN_USE.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    private Shaders() {}
}
