package com.lumina.ae2_gvt.compat;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import com.lumina.twinstar.api.PushBatcher;
import com.lumina.twinstar.api.PushBatchers;
import com.mojang.logging.LogUtils;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Neo ECO's large integrated working station takes several runs in one push ({@code eco$pushPatternBatch}) and says how
 * many it can hold at once ({@code eco$getAvailableParallelSlots}, 0 while it cannot take a pattern). Without this the
 * engine hands it one run at a time. Called by name, so Neo ECO is not needed to compile.
 */
final class EcoBatchAdapter implements PushBatcher {
    private static final String PROVIDER = "cn.dancingsnow.neoecoae.api.me.provider.ECOParallelCraftingProvider";

    private final Class<?> type;
    private final Method slots;
    private final Method push;

    private EcoBatchAdapter(Class<?> type) throws NoSuchMethodException {
        this.type = type;
        this.slots = type.getMethod("eco$getAvailableParallelSlots");
        this.push = type.getMethod("eco$pushPatternBatch", IPatternDetails.class, KeyCounter[].class, long.class, UUID.class);
    }

    static void register() {
        try {
            PushBatchers.register(new EcoBatchAdapter(Class.forName(PROVIDER, false, EcoBatchAdapter.class.getClassLoader())));
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().warn("Neo ECO is here but not as expected; its working station takes one run per push", e);
        }
    }

    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (!type.isInstance(provider))
            return 1;
        try {
            return Math.min(wanted, ((Number) slots.invoke(provider)).longValue());
        } catch (IllegalAccessException | InvocationTargetException e) {
            return 1;
        }
    }

    /**
     * No job id: the station sends a finished batch back to the job of that id in Neo ECO's or another known CPU, and
     * holds it for ever when none has it (ours are not asked). Without one it goes into the network, as a single push does.
     */
    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        try {
            return (Boolean) push.invoke(provider, pattern, inputs, runs, null);
        } catch (IllegalAccessException | InvocationTargetException e) {
            return false;
        }
    }
}
