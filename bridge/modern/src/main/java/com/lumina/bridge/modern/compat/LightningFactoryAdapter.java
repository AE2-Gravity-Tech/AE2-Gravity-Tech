package com.lumina.bridge.modern.compat;

//? if <26.1 {
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import com.mojang.logging.LogUtils;
import com.lumina.bridge.modern.MachineEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

/**
 * Tells AE2 Lightning Tech's overloaded pattern provider that the gravity factory takes many copies of a pattern in one
 * push. Its own rule for AE2 crafting machines (the molecular assembler kind, which the factory is one of) is one copy a
 * push, so each push of a big order put a single run in and the provider ran its whole dispatch again for the next one,
 * dozens of times a tick. The factory works out the runs from what it is given, so the copies go in together.
 * <p>
 * Lightning Tech's machine adapter interface is implemented by a proxy, called by name: the mod is not needed to compile.
 * It is registered once Lightning Tech has set up its own adapters (it puts each new one first, so ours must come after).
 */
final class LightningFactoryAdapter implements InvocationHandler {
    private static final String REGISTRY = "com.moakiee.ae2lt.logic.provider.MachineAdapterRegistry";
    private static final String ADAPTER = "com.moakiee.ae2lt.logic.provider.MachineAdapter";
    private static final String RESULT = "com.moakiee.ae2lt.logic.provider.PushResult";

    private final Constructor<?> result;
    private final Object rejected;
    private final Object proxy;
    private final Method register, getAll;

    private LightningFactoryAdapter(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> adapter = Class.forName(ADAPTER, false, loader);
        Class<?> registry = Class.forName(REGISTRY, false, loader);
        Class<?> pushResult = Class.forName(RESULT, false, loader);
        result = pushResult.getConstructor(int.class, List.class);
        rejected = pushResult.getField("REJECTED").get(null);
        register = registry.getMethod("register", adapter);
        getAll = registry.getMethod("getAll");
        proxy = Proxy.newProxyInstance(loader, new Class<?>[] { adapter }, this);
    }

    private static LightningFactoryAdapter instance;

    static void register() {
        //? if >=1.21 {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerAboutToStartEvent e) -> install());
        //?} else {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.server.ServerAboutToStartEvent e) -> install());
        *///?}
    }

    private static synchronized void install() {
        try {
            if (instance == null)
                instance = new LightningFactoryAdapter(LightningFactoryAdapter.class.getClassLoader());
            if (!((List<?>) instance.getAll.invoke(null)).contains(instance.proxy))
                instance.register.invoke(null, instance.proxy);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LogUtils.getLogger().warn("AE2 Lightning Tech's overloaded provider gives the gravity factory one copy a push: its machine adapter API has changed", e);
        }
    }

    @Override
    public Object invoke(Object self, Method method, Object[] args) throws Throwable {
        switch (method.getName()) {
            case "supports":
                return factory(args[0], args[1]) != null;
            case "canAccept":
                return factory(args[0], args[1]) != null;   // whether it fits is the push's answer
            case "supportsBatch":
                return true;
            case "pushCopies":
                return push(args);
            case "hashCode":
                return System.identityHashCode(self);
            case "equals":
                return self == args[0];
            case "toString":
                return "AE2 Gravity Tech";
            default:
                if (method.isDefault())
                    return InvocationHandler.invokeDefault(self, method, args);
                throw new UnsupportedOperationException(method.getName());
        }
    }

    private static MachineEntity factory(Object level, Object pos) {
        return level instanceof ServerLevel l && pos instanceof BlockPos p
                && l.getBlockEntity(p) instanceof MachineEntity f && f.takesPatterns() ? f : null;
    }

    /**
     * {@code args}: level, position, face, pattern, one copy's inputs, copies, … The factory refuses what its input slots
     * cannot hold, so fewer copies are offered until some fit (the provider sends the rest later).
     */
    private Object push(Object[] args) throws ReflectiveOperationException {
        MachineEntity factory = factory(args[0], args[1]);
        if (factory == null)
            return rejected;
        IPatternDetails pattern = (IPatternDetails) args[3];
        KeyCounter[] one = (KeyCounter[]) args[4];
        int copies = (Integer) args[5];
        for (int n = copies; n >= 1; n /= 2)
            if (factory.pushCopies(pattern, one, n))
                return result.newInstance(n, List.of());
        return rejected;
    }
}
//?}
