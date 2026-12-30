package com.lumina.bridge.port;

import java.util.List;
import java.util.Map;

import com.lumina.bridge.key.Key;

/**
 * Says which crafting providers take several runs of a pattern in one push: the pattern itself, with the inputs of
 * all those runs. A batcher knows the block behind a site by {@link PatternSite#host()}, so it lives in the bridge. Registered with {@link PushBatchers}; without one the engine pushes one run at a time.
 */
public interface PushBatcher {
    /** Fixed first-choice inputs only. A self-returning input is shared across all runs of the offer. */
    default PatternSite.ReusableBatch prepareReusable(PatternSite site, Object pattern, long wanted) {
        return null;
    }

    /** Opt in only for known providers and patterns. No transfer during this probe. */
    default boolean prefersFullBatch(PatternSite site, Object pattern) {
        return false;
    }

    /** How many runs one push to {@code site} may carry, of {@code wanted}; 1 or less: no batching. */
    long maxRuns(PatternSite site, Object pattern, long wanted);

    /**
     * Sends {@code runs} (2 or more) runs, for a provider this batcher allowed that many: {@code inputs}, slot by
     * slot, hold the materials of all of them. Override it where the provider takes a batch through its own entry
     * point; the default is the ordinary push, for a provider that reads the count from what it gets.
     * False when refused, and then nothing of {@code inputs} may have been taken.
     */
    default boolean push(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
        return site.pushOnce(pattern, inputs);
    }

    /**
     * Like {@link #push} for a provider that may take only some of the runs (a machine that is full part-way): how many
     * it took, 0 to {@code runs}. The materials of the runs it did not take go back to the job, so none may be kept for them.
     * The default is all or none.
     */
    default long pushRuns(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
        return push(site, pattern, inputs, runs) ? runs : 0;
    }
}
