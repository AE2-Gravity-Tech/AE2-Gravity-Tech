package com.lumina.twinstar.algorithm.planning;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.NumberedKeys;
import com.lumina.bridge.port.PatternSite;
import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.execution.ExecutionEnv;
import com.lumina.twinstar.algorithm.execution.HubState;
import com.lumina.twinstar.algorithm.execution.Job;
import com.lumina.twinstar.algorithm.execution.KeyIndex;
import com.lumina.twinstar.algorithm.execution.Stock;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.OrderMode;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.model.PatternLocation;
import com.lumina.twinstar.metrics.Alloc;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;

/** An external processor for the same growing ring as BigLoopTest. Results enter
 * the actual return pool one simulated tick later, never inside the push. */
final class BigLoopRun implements Stock, PatternSite {
    private static final int ORE = 1_000_000;
    private static final int DEMAND = 100;

    static TestGraphs ring(int size, boolean external) {
        TestGraphs graph = new TestGraphs();
        for (int i = 1; i <= size; i++) {
            int from = i == 1 ? size : i - 1;
            int to = i;
            graph.pattern(b -> {
                b.input(from, 1);
                if (to == 1)
                    b.input(size + 1, 1);
                b.output(to, to == 1 ? 4 : 1);
                if (external)
                    b.source(to).where(PatternLocation.EXTERNAL_PROCESS);
            });
        }
        return graph;
    }

    private final int size;
    private final KeyIndex index = new KeyIndex();
    private final long[] stock;
    private final long[] ran;
    private final ArrayDeque<Product> pending = new ArrayDeque<>();
    private final HubState hub = new HubState();
    private final List<PatternSite> sites = List.of(this);
    private CycleContract order;
    private int pushes;
    private long received;

    private record Product(int item, long amount) {}

    BigLoopRun(int size) {
        this.size = size;
        stock = new long[size + 2];
        ran = new long[size];
        for (int i = 0; i < stock.length; i++)
            index.idOf(NumberedKeys.item("ring", i));
        stock[size] = 1;
        stock[size + 1] = ORE;
    }

    @Override
    public Amount extract(Key key, Amount amount) {
        int id = index.find(key);
        long taken = Math.min(stock[id], amount.longValue());
        stock[id] -= taken;
        return Amount.of(taken);
    }

    @Override
    public Amount insert(Key key, Amount amount) {
        stock[index.find(key)] += amount.longValue();
        return amount;
    }

    @Override
    public boolean isInfinite(Key key) { return false; }

    @Override
    public int priority() { return 0; }

    @Override
    public boolean isHub() { return false; }

    @Override
    public boolean isBusy() { return false; }

    @Override
    public long maxRuns(Object pattern, long wanted) { return wanted; }

    @Override
    public boolean push(Object pattern, List<Map<Key, Long>> inputs) {
        throw new AssertionError("Expected fixed ring inputs");
    }

    @Override
    public boolean pushFixed(Object pattern, Key[] keys, long[] amounts, long runs) {
        int to = (Integer) pattern;
        int from = to == 1 ? size : to - 1;
        if (pushes >= order.patterns().length || order.patterns()[pushes] != to - 1
                || runs <= 0 || order.batches()[pushes].longValue() != runs)
            throw new AssertionError("Unexpected batch at step " + pushes);
        if (keys.length != (to == 1 ? 2 : 1) || !keys[0].equals(index.key(from)) || amounts[0] != runs
                || (to == 1 && (!keys[1].equals(index.key(size + 1)) || amounts[1] != runs)))
            throw new AssertionError("Wrong material at step " + pushes);
        ran[to - 1] += runs;
        pushes++;
        pending.addLast(new Product(to, to == 1 ? runs * 4 : runs));
        return true;
    }

    private ExecutionEnv env(int tick) {
        return new ExecutionEnv(index, this, (amount, simulate) -> amount, null, p -> sites,
                List.of(), null, tick * 50_000_000L, 5_000_000L, null);
    }

    record Result(int ticks, int pushes, long graphNs, long planNs, long submitNs, long executeNs,
                  long insertNs, long maxTickNs, long submitBytes, long executeBytes) {}

    Result run() {
        long start = System.nanoTime();
        TestGraphs graph = ring(size, true).stock(size + 1, ORE).stock(size, 1);
        var snap = graph.flush();
        long built = System.nanoTime();
        var result = Planner.order(snap, graph.stockSnapshot(), size / 2, Amount.of(DEMAND), OrderMode.EXACT,
                Amount.of(BigInteger.ONE.shiftLeft(64)), new Overlay(), Deadline.NONE);
        if (!(result instanceof OrderResult.Accepted accepted) || !accepted.plan().isComplete())
            throw new AssertionError("Rejected ring " + size);
        Plan plan = accepted.plan();
        if (plan.contracts.size() != 1 || plan.patternTimes.size() != size)
            throw new AssertionError("Expected one complete ring");
        order = plan.contracts.values().iterator().next();
        long planned = System.nanoTime();
        long beforeSubmit = Alloc.threadBytes();
        Job job = hub.submit(plan, snap, env(0));
        if (job == null)
            throw new AssertionError("Could not submit ring " + size);
        job.setFinalSink((key, amount) -> {
            if (!key.equals(index.key(size / 2)))
                throw new AssertionError("Wrong delivery " + key);
            long take = Math.min(amount, DEMAND - received);
            received += take;
            return take;
        });
        long submitBytes = Alloc.since(beforeSubmit);
        long submitted = System.nanoTime();
        int ticks = 0;
        long beforeRun = Alloc.threadBytes(), insertNs = 0, maxTickNs = 0;
        while (!job.isFinished()) {
            if (++ticks > order.patterns().length + 100)
                throw new AssertionError("Stalled at step " + pushes + " of " + order.patterns().length);
            ExecutionEnv env = env(ticks);
            long tickStart = System.nanoTime();
            while (!pending.isEmpty()) {
                Product product = pending.removeFirst();
                Amount amount = Amount.of(product.amount);
                if (!amount.equals(hub.onInsert(product.item, amount, env.nowNanos())))
                    throw new AssertionError("Unexpected return at step " + pushes);
            }
            insertNs += System.nanoTime() - tickStart;
            hub.hubTick(env);
            maxTickNs = Math.max(maxTickNs, System.nanoTime() - tickStart);
        }
        long finished = System.nanoTime();
        long executeBytes = Alloc.since(beforeRun);
        if (job.isCancelled() || !hub.jobs().isEmpty() || hub.holdsAnything() || hub.isRequestingAny()
                || !hub.used().isZero() || !job.outstanding().isEmpty() || !job.inventory().isEmpty()
                || !pending.isEmpty() || !job.occupancy().isZero() || pushes != order.patterns().length)
            throw new AssertionError("Unfinished work after " + ticks + " ticks");
        if (received != DEMAND || ran[0] != 34 || stock[size + 1] != ORE - 34)
            throw new AssertionError("Delivered " + received + ", growth runs " + ran[0] + ", ore " + stock[size + 1]);
        for (int i = 0; i < size; i++) {
            if (ran[i] != plan.patternTimes.get(i).longValue())
                throw new AssertionError("Run count mismatch at " + i);
            long balance = (i == size - 1 ? 1 : 0) + ran[i] * (i == 0 ? 4 : 1) - ran[(i + 1) % size];
            if (balance != stock[i + 1] + (i + 1 == size / 2 ? received : 0))
                throw new AssertionError("Lost or duplicated item " + (i + 1));
        }
        return new Result(ticks, pushes, built - start, planned - built, submitted - planned, finished - submitted,
                insertNs, maxTickNs, submitBytes, executeBytes);
    }
}
