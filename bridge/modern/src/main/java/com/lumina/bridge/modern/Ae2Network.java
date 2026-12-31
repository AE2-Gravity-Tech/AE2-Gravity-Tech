package com.lumina.bridge.modern;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.PatternSites;
import com.lumina.bridge.port.Power;
import com.lumina.bridge.port.PushBatchers;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** AE2's network parts as the engine uses them: who takes a pattern's runs, and the energy. */
public final class Ae2Network {
    private static final Logger LOG = LogUtils.getLogger();
    /** Told once each. Server thread only. */
    private static final Set<Object> KEPT = new HashSet<>();

    private Ae2Network() {
    }

    public static Power power(IEnergyService source) {
        return new Power() {
            @Override
            public double extract(double amount, boolean simulate) {
                return source.extractAEPower(amount, simulate ? Actionable.SIMULATE : Actionable.MODULATE, PowerMultiplier.CONFIG);
            }

            @Override
            public double insert(double amount) {
                return amount - source.injectPower(amount, Actionable.MODULATE);
            }

            @Override
            public double room() {
                return Math.max(0, source.getMaxStoredPower() - source.getStoredPower());
            }
        };
    }

    /** The crafting providers AE2 offers a pattern to, as sites. {@code isHub}: which of them are the engine's own. */
    public static PatternSites sites(Function<IPatternDetails, Iterable<ICraftingProvider>> providers, Predicate<Object> isHub) {
        return pattern -> {
            List<PatternSite> out = new ArrayList<>();
            if (pattern instanceof IPatternDetails details)
                for (ICraftingProvider p : providers.apply(details))
                    out.add(new Site(p, isHub.test(p)));
            return out;
        };
    }

    /** Equal by provider, so the engine's per-site records find it again. */
    private record Site(ICraftingProvider provider, boolean isHub) implements PatternSite {
        @Override
        public int priority() {
            return provider.getPatternPriority();
        }

        @Override
        public boolean isBusy() {
            return provider.isBusy();
        }

        @Override
        public Object host() {
            return provider;
        }

        @Override
        public ReusableBatch prepareReusable(Object pattern, long wanted) {
            return PushBatchers.prepareReusable(this, pattern, wanted);
        }

        @Override
        public boolean prefersFullBatch(Object pattern) {
            return PushBatchers.prefersFullBatch(this, pattern);
        }

        @Override
        public long maxRuns(Object pattern, long wanted) {
            return PushBatchers.maxRuns(this, pattern, wanted);
        }

        @Override
        public boolean push(Object pattern, List<Map<Key, Long>> inputs) {
            return pushOnce(pattern, inputs);
        }

        @Override
        public boolean push(Object pattern, List<Map<Key, Long>> inputs, long runs) {
            return PushBatchers.push(this, pattern, inputs, runs);
        }

        @Override
        public long pushRuns(Object pattern, List<Map<Key, Long>> inputs, long runs) {
            return PushBatchers.pushRuns(this, pattern, inputs, runs);
        }

        /**
         * A machine may take materials out of the counters and still refuse the run. AE2's own CPUs then put back what is left in them, no
         * more; giving back the whole run would make those materials twice.
         */
        @Override
        public boolean pushOnce(Object pattern, List<Map<Key, Long>> inputs) {
            KeyCounter[] counters = new KeyCounter[inputs.size()];
            for (int i = 0; i < counters.length; i++) {
                if (inputs.get(i) == null)
                    continue;
                counters[i] = new KeyCounter();
                for (Map.Entry<Key, Long> e : inputs.get(i).entrySet())
                    counters[i].add(Keys.toAe(e.getKey()), e.getValue());
            }
            if (provider.pushPattern((IPatternDetails) pattern, counters))
                return true;
            for (int i = 0; i < counters.length; i++)
                if (inputs.get(i) != null)
                    for (Map.Entry<Key, Long> e : inputs.get(i).entrySet())
                        e.setValue(left((IPatternDetails) pattern, counters[i], Keys.toAe(e.getKey()), e.getValue()));
            return false;
        }

        private long left(IPatternDetails pattern, KeyCounter counter, AEKey what, long sent) {
            long left = Math.max(0, Math.min(sent, counter.get(what)));
            if (left < sent && KEPT.add(pattern.getDefinition()))
                LOG.error("[twinstar] a machine refused a run but kept {} x {} of it. Provider {}, pattern {} ({})", sent - left, what,
                        provider.getClass().getName(), pattern.getDefinition(), pattern.getClass().getName());
            return left;
        }

        /** The caller's amounts are what is left after a refusal, as in {@link #pushOnce}. */
        @Override
        public boolean pushFixed(Object pattern, Key[] keys, long[] amounts, long runs) {
            return pushFixedRuns(pattern, keys, amounts, runs) == runs;
        }

        @Override
        public long pushFixedRuns(Object pattern, Key[] keys, long[] amounts, long runs) {
            if (runs == 1) {
                KeyCounter[] counters = new KeyCounter[keys.length];
                for (int i = 0; i < keys.length; i++) {
                    counters[i] = new KeyCounter();
                    counters[i].add(Keys.toAe(keys[i]), amounts[i]);
                }
                IPatternDetails details = (IPatternDetails) pattern;
                if (provider.pushPattern(details, counters))
                    return 1;
                for (int i = 0; i < keys.length; i++)
                    amounts[i] = left(details, counters[i], Keys.toAe(keys[i]), amounts[i]);
                return 0;
            }
            List<Map<Key, Long>> inputs = new ArrayList<>(keys.length);
            for (int i = 0; i < keys.length; i++) {
                Map<Key, Long> slot = new java.util.HashMap<>(2);
                slot.put(keys[i], amounts[i]);
                inputs.add(slot);
            }
            long accepted = pushRuns(pattern, inputs, runs);
            if (accepted == 0)
                for (int i = 0; i < keys.length; i++)
                    amounts[i] = inputs.get(i).getOrDefault(keys[i], 0L);
            return accepted;
        }
    }
}
