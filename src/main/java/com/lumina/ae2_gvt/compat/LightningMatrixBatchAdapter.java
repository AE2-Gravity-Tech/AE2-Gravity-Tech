package com.lumina.ae2_gvt.compat;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.twinstar.api.PushBatcher;
import com.lumina.twinstar.api.PushBatchers;

import java.lang.reflect.Method;

/**
 * Providers of AE2 Lightning Tech and Thunderbolt Core that take several copies of a pattern at once: the matter warping
 * matrix's pattern storage and the overloaded pattern provider both implement Thunderbolt Core's
 * {@code IBatchCraftingProvider} ({@code getBatchCapacity}, {@code pushBatch}). That call takes the inputs of one copy and
 * returns the copies it did <b>not</b> take: 0 means it took them all. Called by name, so neither mod is needed to compile.
 */
final class LightningMatrixBatchAdapter implements PushBatcher {
    private static final String STORAGE = "com.moakiee.thunderbolt.api.crafting.batch.IBatchCraftingProvider";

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
            AE2GravityTech.LOGGER.warn("AE2 Lightning Tech's batch providers take one run per push: Thunderbolt Core's batch API has changed", e);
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
        return pushRuns(provider, pattern, inputs, runs) == runs;
    }

    /**
     * Pushes the runs and says how many were taken: a provider that is full part-way takes only some, and the engine gives the
     * materials of the others back to the job (reporting all of them as sent loses them).
     */
    @Override
    public long pushRuns(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        KeyCounter[] oneCopy = dividedBy(inputs, runs);
        if (oneCopy == null)
            return 0;       // not one run's inputs times the runs: a whole-batch push would be taken as one run
        try {
            // one call a push: a provider that ramps up (or is full) takes a part now and the engine offers the rest next tick;
            // asking again here would repeat its whole dispatch for every chunk, many times in one tick
            long left = (Long) pushBatch.invoke(provider, pattern, oneCopy, runs);
            return Math.max(0, runs - left);
        } catch (ReflectiveOperationException e) {
            AE2GravityTech.LOGGER.warn("Could not push a batch to AE2 Lightning Tech's batch provider", e);
            return 0;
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
