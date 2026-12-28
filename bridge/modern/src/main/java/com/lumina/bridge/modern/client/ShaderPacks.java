package com.lumina.bridge.modern.client;

import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Whether a shader pack is drawing the world (Iris; Oculus on Forge has the same API). Called by name: the bridge does not need either. */
final class ShaderPacks {
    private static final @Nullable MethodHandle IN_USE = find();

    private ShaderPacks() {
    }

    static boolean inUse() {
        if (IN_USE == null)
            return false;
        try {
            return (boolean) IN_USE.invoke();
        } catch (Throwable e) {
            return false;
        }
    }

    private static @Nullable MethodHandle find() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class))
                    .bindTo(api.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
