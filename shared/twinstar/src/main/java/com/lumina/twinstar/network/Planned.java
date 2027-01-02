package com.lumina.twinstar.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkOrder;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.execution.HubState;
import com.lumina.twinstar.algorithm.execution.KeyIndex;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.AmountMap;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.planning.Plan;

import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * How an order would be made, with the patterns it was planned with.
 *
 * @param exact what was asked for, of any size
 * @param fits  whether the hub has the capacity for it
 * @param nanos elapsed time including network capture, queueing and planning
 * @param stages of it: reading the stock, waiting, bringing the patterns up to date, planning
 */
public record Planned(Key what, Amount exact, Plan plan, Snapshot snapshot, KeyIndex index, boolean fits, long nanos,
                      @Nullable HubState.Prepared prepared, Amount total, long[] stages) implements NetworkOrder {
    public Planned(Key what, Amount exact, Plan plan, Snapshot snapshot, KeyIndex index, boolean fits, long nanos) {
        this(what, exact, plan, snapshot, index, fits, nanos, null,
                fits ? EngineJob.totalOf(index, plan, snapshot) : Amount.ZERO, new long[0]);
    }

    static Planned prepare(Key what, Amount exact, Plan plan, Snapshot snapshot, KeyIndex index, boolean fits, long start, long[] stages) {
        HubState.Prepared prepared = fits ? new HubState.Prepared(plan, snapshot) : null;
        Amount total = fits ? EngineJob.totalOf(index, plan, snapshot) : Amount.ZERO;
        return new Planned(what, exact, plan, snapshot, index, fits, System.nanoTime() - start, prepared, total, stages);
    }

    /** What the plan makes: with "as many as there is material for" that may be less than was asked. */
    @Override
    public long amount() {
        return plan.amount.saturatedLong();
    }

    @Override
    public boolean isComplete() {
        return plan.isComplete();
    }

    @Override
    public long size() {
        return Math.max(1, plan.usage.saturatedLong());
    }

    private void each(AmountMap amounts, BiConsumer<Key, Long> each) {
        amounts.forEach((id, amount) -> {
            Key key = index.key(id);
            if (key != null && amount.signum() > 0)
                each.accept(key, amount.saturatedLong());
        });
    }

    @Override
    public void used(BiConsumer<Key, Long> each) {
        each(plan.pulled, each);
    }

    @Override
    public void missing(BiConsumer<Key, Long> each) {
        each(plan.missing, each);
    }

    @Override
    public void made(BiConsumer<Key, Long> each) {
        AmountMap all = new AmountMap();
        plan.patternTimes.forEach((id, runs) -> addOutputs(all, snapshot.pattern(id), runs));
        each(all, each);
    }

    static void addOutputs(AmountMap to, Pattern pattern, Amount runs) {
        for (int o = 0; o < pattern.outputCount(); o++)
            to.add(pattern.outputItem(o), pattern.outputAmount(o).mul(runs));
    }

    @Override
    public Map<Object, Long> runs() {
        Map<Object, Long> out = new LinkedHashMap<>();
        plan.patternTimes.forEach((id, runs) -> {
            Pattern pattern = snapshot.pattern(id);
            if (pattern != null && pattern.source() != null)
                out.merge(pattern.source(), runs.saturatedLong(), (a, b) -> a + b < 0 ? Long.MAX_VALUE : a + b);
        });
        return out;
    }
}
