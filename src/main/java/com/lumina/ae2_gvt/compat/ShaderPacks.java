package com.lumina.ae2_gvt.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Whether a shader pack is drawing the world (Iris; Oculus on Forge has the same API). Called by name, not compiled against. */
public final class ShaderPacks {
    private static final MethodHandle IN_USE = find();

    private ShaderPacks() {
    }

    public static boolean inUse() {
        if (IN_USE == null)
            return false;
        try {
            return (boolean) IN_USE.invoke();
        } catch (Throwable e) {
            return false;
        }
    }

    private static MethodHandle find() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = api.getMethod("getInstance").invoke(null);
            return MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class))
                    .bindTo(instance);
        } catch (ReflectiveOperationException e) {
            return null;    // no shader mod
        }
    }
}
