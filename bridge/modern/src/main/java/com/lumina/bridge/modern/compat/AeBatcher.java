package com.lumina.bridge.modern.compat;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.PatternSite.ReusableBatch;
import com.lumina.bridge.port.PushBatcher;
import com.lumina.bridge.port.PushBatchers;

import java.util.List;
import java.util.Map;

/** A {@link PushBatcher} in AE2's own words: which providers of another mod take several runs of a pattern at once. */
abstract class AeBatcher implements PushBatcher {
    static void register(AeBatcher batcher) {
        PushBatchers.register(batcher);
    }

    ReusableBatch prepareReusable(ICraftingProvider provider, IPatternDetails pattern, long wanted) {
        return null;
    }

    abstract long maxRuns(ICraftingProvider provider, IPatternDetails pattern, long wanted);

    boolean push(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        return provider.pushPattern(pattern, inputs);
    }

    /** Those it took; nothing of the others may be kept. */
    long pushRuns(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs, long runs) {
        return push(provider, pattern, inputs, runs) ? runs : 0;
    }

    private static KeyCounter[] counters(List<Map<Key, Long>> inputs) {
        KeyCounter[] out = new KeyCounter[inputs.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = new KeyCounter();
            if (inputs.get(i) != null)
                for (Map.Entry<Key, Long> each : inputs.get(i).entrySet())
                    out[i].add(Keys.toAe(each.getKey()), each.getValue());
        }
        return out;
    }

    @Override
    public final ReusableBatch prepareReusable(PatternSite site, Object pattern, long wanted) {
        return site.host() instanceof ICraftingProvider provider ? prepareReusable(provider, (IPatternDetails) pattern, wanted) : null;
    }

    @Override
    public final long maxRuns(PatternSite site, Object pattern, long wanted) {
        return site.host() instanceof ICraftingProvider provider ? maxRuns(provider, (IPatternDetails) pattern, wanted) : 1;
    }

    @Override
    public final boolean push(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
        return push((ICraftingProvider) site.host(), (IPatternDetails) pattern, counters(inputs), runs);
    }

    @Override
    public final long pushRuns(PatternSite site, Object pattern, List<Map<Key, Long>> inputs, long runs) {
        return pushRuns((ICraftingProvider) site.host(), (IPatternDetails) pattern, counters(inputs), runs);
    }
}
