package com.lumina.ae2_gvt.compat;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import com.lumina.twinstar.api.PushBatcher;
import com.lumina.twinstar.api.PushBatchers;
import com.mojang.logging.LogUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Useless Mod's omniversal alloy furnace (and its multiblock pattern assembly) folds several runs into one push by scaling the pattern
 * ({@code SmartDoublingPatterns.scale}); it does that while its own mixin rewrites AE2's plan, which the twin-star engine replaces. Here the
 * engine's batch is turned into that same scaled pattern: a run count N becomes one pattern with N times the inputs and outputs, pushed
 * through the ordinary {@code pushPattern}. Called by name, so Useless Mod is not needed to compile.
 */
final class UselessFurnaceBatchAdapter implements PushBatcher {
    private static final String PROVIDER = "com.sorrowmist.useless.api.crafting.SmartDoublingCraftingProvider";
    private static final String PATTERNS = "com.sorrowmist.useless.content.machines.advanced_alloy_furnace.ae.SmartDoublingPatterns";

    private final Class<?> type;
    private final Method canScale;
    private final Method maximumSafeMultiplier;
    private final Method scale;

    private UselessFurnaceBatchAdapter(Class<?> type, Class<?> patterns) throws NoSuchMethodException {
        this.type = type;
        this.canScale = patterns.getMethod("canScale", IPatternDetails.class);
        this.maximumSafeMultiplier = patterns.getMethod("maximumSafeMultiplier", IPatternDetails.class);
        this.scale = patterns.getMethod("scale", IPatternDetails.class, long.class, Level.class);
    }

    static void register() {
        try {
            ClassLoader loader = UselessFurnaceBatchAdapter.class.getClassLoader();
            PushBatchers.register(new UselessFurnaceBatchAdapter(Class.forName(PROVIDER, false, loader), Class.forName(PATTERNS, false, loader)));
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().warn("Useless Mod is here but not as expected; its alloy furnace takes one run per push", e);
        }
    }

    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (!type.isInstance(provider) || provider.isBusy())
            return 1;
        try {
            if (!(Boolean) canScale.invoke(null, pattern))
                return 1;
            return Math.max(1, Math.min(wanted, ((Number) maximumSafeMultiplier.invoke(null, pattern)).longValue()));
        } catch (IllegalAccessException | InvocationTargetException e) {
            return 1;
        }
    }

    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        if (runs <= 1)
            return provider.pushPattern(pattern, inputs);
        try {
            Level level = provider instanceof BlockEntity entity ? entity.getLevel() : null;
            return level != null && provider.pushPattern((IPatternDetails) scale.invoke(null, pattern, runs, level), inputs);
        } catch (IllegalAccessException | InvocationTargetException e) {
            return false;
        }
    }
}
