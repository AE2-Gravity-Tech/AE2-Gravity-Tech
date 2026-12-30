package com.lumina.bridge.port;

import com.lumina.bridge.key.Key;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/** Every {@link PushBatcher} there is; mods add theirs once at start-up. */
public final class PushBatchers {
    private static final List<PushBatcher> BATCHERS = new CopyOnWriteArrayList<>();

    private PushBatchers() {
    }

    /** Adds a batcher (the same instance twice is kept once). */
    public static void register(PushBatcher batcher) {
        if (!BATCHERS.contains(batcher))
            BATCHERS.add(batcher);
    }

    public static boolean prefersFullBatch(PatternSite site, Object pattern) {
        for (PushBatcher batcher : BATCHERS) {
            try {
                if (batcher.prefersFullBatch(site, pattern))
                    return true;
            } catch (RuntimeException | LinkageError unavailable) {
                // Missing optional integration. Preserve immediate dispatch.
            }
        }
        return false;
    }

    public static PatternSite.ReusableBatch prepareReusable(PatternSite site, Object pattern, long wanted) {
        for (var batcher : BATCHERS) {
            try {
                var offer = batcher.prepareReusable(site, pattern, wanted);
                if (offer != null && offer.runs() > 1 && offer.runs() <= wanted) {
                    return offer;
                }
            } catch (RuntimeException | LinkageError unavailable) {
                // Probing transfers nothing, so another batcher can safely try.
            }
        }
        return null;
    }

    /** The runs one push may carry: the most any batcher allows, at least 1 and at most {@code wanted}. */
    public static long maxRuns(PatternSite site, Object pattern, long wanted) {
        long most = 1;
        for (PushBatcher batcher : BATCHERS) {
            try {
                most = Math.max(most, batcher.maxRuns(site, pattern, wanted));
            } catch (RuntimeException | LinkageError e) {
                // a batcher the other mod has outgrown: one run at a time there
            }
        }
        return Math.min(most, Math.max(1, wanted));
    }

    /**
     * One push of {@code runs} runs. A single run is the provider's ordinary push; more go through the batcher that
     * allows the most. When none allows several any more the push is refused: a provider that does not expect a
     * batch would take all the materials for one run.
     */
    public static boolean push(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
        if (runs <= 1)
            return site.pushOnce(pattern, inputs);
        PushBatcher chosen = null;
        long most = 1;
        for (PushBatcher batcher : BATCHERS) {
            try {
                long allowed = batcher.maxRuns(site, pattern, runs);
                if (allowed > most) {
                    most = allowed;
                    chosen = batcher;
                }
            } catch (RuntimeException | LinkageError e) {
                // outgrown, as in maxRuns
            }
        }
        return chosen != null && chosen.push(site, pattern, inputs, runs);
    }

    /** {@link #push} where a provider may take only some of the runs: how many it took. */
    public static long pushRuns(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
        if (runs <= 1)
            return site.pushOnce(pattern, inputs) ? 1 : 0;
        PushBatcher chosen = null;
        long most = 1;
        for (PushBatcher batcher : BATCHERS) {
            try {
                long allowed = batcher.maxRuns(site, pattern, runs);
                if (allowed > most) {
                    most = allowed;
                    chosen = batcher;
                }
            } catch (RuntimeException | LinkageError e) {
                // outgrown, as in maxRuns
            }
        }
        return chosen == null ? 0 : Math.max(0, Math.min(runs, chosen.pushRuns(site, pattern, inputs, runs)));
    }
}
