package com.lumina.ae2_gvt.compat;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.twinstar.api.PushBatcher;
import com.lumina.twinstar.api.PushBatchers;

import java.lang.reflect.Method;

/**
 * AE2 Lightning Tech's matter warping matrix: its pattern storage takes several copies of a pattern at once
 * ({@code pushBatch}, Thunderbolt Core's batch provider). That call takes the inputs of one copy and returns the
 * copies it did <b>not</b> take: 0 means it took them all. Called by name, so neither mod is needed to compile.
 */
final class LightningMatrixBatchAdapter implements PushBatcher {
    private static final String STORAGE = "com.moakiee.ae2lt.blockentity.MatrixPatternStorageBlockEntity";

    private final Class<?> type;
    private final Method capacity, pushBatch;

    private LightningMatrixBatchAdapter() throws ReflectiveOperationException {
        type = Class.forName(STORAGE);
        capacity = type.getMethod("getBatchCapacity", IPatternDetails.class);
        pushBatch = type.getMethod("pushBatch", IPatternDetails.class, KeyCounter[].class, long.class);
    }

    static void register() {
        try {
            PushBatchers.register(new LightningMatrixBatchAdapter());
        } catch (ReflectiveOperationException | LinkageError e) {
            AE2GravityTech.LOGGER.warn("AE2 Lightning Tech's matrix takes one run per push: its batch API has changed", e);
        }
    }

    @Override
    public long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        if (!type.isInstance(provider))
            return 1;
        try {
            return Math.min(wanted, (Long) capacity.invoke(provider, pattern));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 1;
        }
    }

    @Override
    public boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        KeyCounter[] oneCopy = dividedBy(inputs, runs);
        if (oneCopy == null)
            return false;       // not one run's inputs times the runs: a whole-batch push would be taken as one run
        try {
            long left = (Long) pushBatch.invoke(provider, pattern, oneCopy, runs);
            if (left >= runs)
                return false;   // took none: the materials stay with the engine
            // some taken, so the materials are the matrix's now: offer the rest again
            while (left > 0) {
                long still = (Long) pushBatch.invoke(provider, pattern, oneCopy, left);
                if (still >= left) {
                    AE2GravityTech.LOGGER.warn("AE2 Lightning Tech's matrix left {} of {} runs of {}", left, runs,
                            pattern.getDefinition());
                    break;
                }
                left = still;
            }
            return true;
        } catch (ReflectiveOperationException e) {
            AE2GravityTech.LOGGER.warn("Could not push a batch to AE2 Lightning Tech's matrix", e);
            return false;
        }
    }

    /** One run's inputs out of those of {@code runs} runs; null when they do not divide evenly. */
    private static KeyCounter[] dividedBy(KeyCounter[] inputs, long runs) {
        KeyCounter[] one = new KeyCounter[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            one[i] = new KeyCounter();
            for (var entry : inputs[i]) {
                if (entry.getLongValue() % runs != 0)
                    return null;
                one[i].add(entry.getKey(), entry.getLongValue() / runs);
            }
        }
        return one;
    }
}
