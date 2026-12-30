package com.lumina.twinstar.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.execution.Job;
import com.lumina.twinstar.algorithm.execution.KeyIndex;
import com.lumina.twinstar.algorithm.execution.Task;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.AmountMap;
import com.lumina.twinstar.algorithm.planning.Plan;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

/** A {@link Job} for AE2's screens. */
final class EngineJob implements NetworkJob {
    final Job job;
    private final NetworkEngine engine;
    private final KeyIndex index;
    private final Amount total;

    EngineJob(NetworkEngine engine, KeyIndex index, Job job) {
        this(engine, index, job, totalOf(index, job.plan, job.snapshot()));
    }

    EngineJob(NetworkEngine engine, KeyIndex index, Job job, Amount total) {
        this.engine = engine;
        this.index = index;
        this.job = job;
        this.total = total;
    }

    Job job() {
        return job;
    }

    /** Uses only immutable plan data and the thread-safe key index, before claiming any stock. */
    static Amount totalOf(KeyIndex index, Plan plan, Snapshot snapshot) {
        AmountMap all = new AmountMap();
        plan.patternTimes.forEach((id, runs) -> Planned.addOutputs(all, snapshot.pattern(id), runs));
        return inItems(index, all);
    }

    /**
     * Counted the way AE2 counts its own jobs: each sort of thing divided by its units for one item. Without that the thousandths of the
     * fluids already made would outweigh the items still to make.
     */
    private static Amount inItems(KeyIndex index, AmountMap... amounts) {
        Map<Integer, Amount> byUnit = new HashMap<>();
        for (AmountMap map : amounts)
            map.forEach((id, amount) -> {
                Key key = index.key(id);
                if (key != null)
                    byUnit.merge(Math.max(1, key.amountPerUnit()), amount, Amount::add);
            });
        Amount sum = Amount.ZERO;
        for (Map.Entry<Integer, Amount> e : byUnit.entrySet())
            sum = sum.add(e.getValue().div(Amount.of(e.getKey())));
        return sum;
    }

    /** What the remaining runs of every step will still make. */
    private AmountMap pending() {
        AmountMap pending = new AmountMap();
        for (Task t : job.tasks())
            if (t.remaining().signum() > 0)
                Planned.addOutputs(pending, job.snapshot().pattern(t.pattern), t.remaining());
        return pending;
    }

    @Override
    public Key target() {
        return index.key(job.plan.target);
    }

    @Override
    public long amount() {
        return job.plan.amount.saturatedLong();
    }

    @Override
    public long total() {
        return total.saturatedLong();
    }

    /** What machines are at counts as left: it is not done until the products come back. */
    @Override
    public long left() {
        return inItems(index, pending(), job.outstanding()).min(total).saturatedLong();
    }

    @Override
    public long elapsedNanos() {
        return System.nanoTime() - job.startNanos();
    }

    @Override
    public long held() {
        return job.occupancy().saturatedLong();
    }

    @Override
    public boolean isFinished() {
        return job.isFinished();
    }

    @Override
    public boolean isSuspended() {
        return job.isSuspended();
    }

    @Override
    public void setSuspended(boolean suspended) {
        job.setSuspended(suspended);
    }

    @Override
    public void cancel() {
        engine.cancel(job);
    }

    @Override
    public void status(Lines lines) {
        AmountMap stored = job.inventory(), active = job.outstanding(), pending = pending();
        TreeSet<Integer> items = new TreeSet<>();
        for (AmountMap map : new AmountMap[]{stored, active, pending, job.shortage()})
            for (int id : map.keys())
                items.add(id);
        for (int id : items) {
            Key key = index.key(id);
            if (key != null)
                lines.line(key, stored.get(id).saturatedLong(), active.get(id).add(job.shortage().get(id)).saturatedLong(), pending.get(id).saturatedLong());
        }
    }
}
