package com.lumina.twinstar.algorithm.execution;

import com.lumina.bridge.key.Key;
import com.lumina.twinstar.algorithm.cache.Scc;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.AmountMap;
import com.lumina.twinstar.algorithm.model.Mem;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.planning.CycleContract;
import com.lumina.twinstar.algorithm.planning.Plan;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

/**
 * One running job. Everything it needs was pulled into its own isolated inventory at submit, so
 * jobs never fight over network stock and never re-plan. Progress is a set of tasks peeled off when
 * their runs reach zero; readiness is driven by inventory changes.
 */
public final class Job {
    public final long id;
    public final Plan plan;
    final Snapshot snap;
    final long startNanos;

    final AmountMap inventory;
    final List<Task> tasks;
    // Derived from positive remaining runs, including on restore. A partial push changes none of these.
    int unfinishedTasks;
    int targetConsumers;
    private final Map<Integer, Integer> unfinishedByScc;
    /** ready tasks, low level first so hub-internal chains finish within one tick; one that ate the last tick's budget goes last */
    final PriorityQueue<Task> ready;
    final Map<Integer, List<Task>> waitingOn;
    /** tasks with materials but no free machine (or no power): tried again next tick */
    final List<Task> retry = new ArrayList<>();
    /** expected returns: pushed to machines, not yet taken from the return pool */
    final AmountMap outstanding = AmountMap.forReturns();
    /** last time each expected item decreased (or was first expected): stuck detection */
    final Map<Integer, Long> outstandingSince = new HashMap<>();
    final Map<Integer, StuckMark> stuck = new TreeMap<>();
    /** black-hole capacity still held (AE2's bytes); released as items leave the job and runs are done */
    Amount occupancy;
    /** keys counted in fractions of a byte (fluids): amounts released so far and the whole bytes they made */
    final AmountMap releasedUnits = new AmountMap();
    final AmountMap releasedBytes = new AmountMap();
    Amount delivered = Amount.ZERO;

    /** seeds of loops still running: other tasks may not eat them */
    final AmountMap protectedSeeds;
    final Map<Integer, AmountMap> sccSeeds;
    /** seeds of items the plan uses again through a loop (Plan.recycles), still held for their loop */
    final List<Plan.Recycle> recycleGuards;
    final Map<Integer, Integer> contractStep;
    final Map<Integer, Amount> contractLeft;
    /** read from the plan when first asked (the same after loading a save) */
    private @Nullable OrderGates gates;
    /** substitutes still to be used up in place of a slot's own item */
    private @Nullable StandIns standIns;
    /** durability tools: runs used so far per tool item */
    final AmountMap toolUses = new AmountMap();
    /** infinite-source items still to be drawn from the network as the job needs them */
    final AmountMap drawLater;
    /** runs per pattern lost with a machine that was taken away (its products are no longer waited for) */
    final AmountMap machineLost = new AmountMap();
    /** patterns that had work but nobody offered them at the last try (等樣板) */
    final java.util.Set<Integer> waitingPatterns = new java.util.HashSet<>();

    /**
     * A forced order (started although the plan lacked materials): what the job still lacks from the network. It is taken
     * from network storage as it appears; the job is not done while any is lacking.
     */
    final AmountMap shortage = new AmountMap();
    /** started as a forced order */
    boolean forced;
    /** cancelled because a forced order waited too long for its materials */
    boolean timedOut;
    /** last time (nanos) the job made progress: ran a task, got a return or a material; for the forced order's time limit */
    long lastProgress;
    /** last time a forced order looked in network storage for what it lacks */
    long lastTopUp;
    private java.util.Set<Integer> virtualItems;

    /** Items of this job's patterns that are only marks (see {@link Pattern#isVirtualOutput}). */
    java.util.Set<Integer> virtualItems() {
        if (virtualItems == null) {
            java.util.Set<Integer> set = new java.util.HashSet<>();
            for (Task t : tasks) {
                Pattern p = snap.pattern(t.pattern);
                if (p != null)
                    for (int item : p.virtualOutputItems())
                        set.add(item);
            }
            virtualItems = set.isEmpty() ? java.util.Set.of() : set;
        }
        return virtualItems;
    }

    boolean suspended;
    boolean unloaded;
    boolean cancelled;
    boolean finished;
    /** Where finished products go first (the requester behind AE2's crafting link); the rest goes to storage. */
    @Nullable FinalSink sink;
    /** The player who ordered it, told when it is done; null when nobody did (an automated request). */
    public @Nullable java.util.UUID player;

    /** Takes up to {@code amount} of a finished product; returns how much it took. */
    @FunctionalInterface
    public interface FinalSink {
        long insert(Key key, long amount);
    }

    public void setFinalSink(@Nullable FinalSink sink) {
        this.sink = sink;
    }

    OrderGates gates() {
        if (gates == null)
            gates = new OrderGates(plan.contracts, snap, plan.patternTimes.keys());
        return gates;
    }

    StandIns standIns() {
        if (standIns == null)
            standIns = new StandIns(plan.standIns);
        return standIns;
    }

    Job(long id, Plan plan, Snapshot snap, long nowNanos) {
        this(id, plan, snap, nowNanos, plan.usage);
        plan.pulled.forEach(inventory::add);
        plan.drawLater.forEach((item, a) -> {
            inventory.sub(item, a);     // not pulled at submit: drawn while running
            drawLater.add(item, a);
        });
        plan.patternTimes.forEach((p, runs) -> {
            Pattern pat = snap.pattern(p);
            int level = 0;
            int s = -1;
            for (int o = 0; o < pat.outputCount(); o++) {
                level = Math.max(level, snap.level(pat.outputItem(o)));
                int so = snap.scc(pat.outputItem(o));
                if (so != -1 && inLoop(snap.sccAt(so), p, pat.outputItem(o)))
                    s = so;
            }
            addTask(new Task(p, level, s, runs));
        });
        // A recipe can belong to a cycle in the network but run just once outside it.
        // Only the plan knows which cycles actually need seeds for this order.
        plan.loopSeeds.forEach((scc, seeds) -> {
            if (unfinishedByScc.containsKey(scc)) {
                sccSeeds.put(scc, seeds.copy());
                seeds.forEach(protectedSeeds::add);
            }
        });
        for (Plan.Recycle r : plan.recycles) {
            recycleGuards.add(r);
            protectedSeeds.add(r.item(), r.seed());
        }
        for (Map.Entry<Integer, CycleContract> e : plan.contracts.entrySet()) {
            contractStep.put(e.getKey(), 0);
            contractLeft.put(e.getKey(), e.getValue().batches()[0]);
        }
    }

    /** A job read back from a save: everything but the plan is filled in by {@link JobStore}. */
    Job(long id, Plan plan, Snapshot snap, long startNanos, Amount occupancy) {
        this(id, plan, snap, startNanos, occupancy, null);
    }

    /** Transfer a private, single-use draft without copying tasks. Identity and time start at commit. */
    Job(long id, Job prepared, long startNanos) {
        this(id, prepared.plan, prepared.snap, startNanos, prepared.occupancy, prepared);
    }

    private Job(long id, Plan plan, Snapshot snap, long startNanos, Amount occupancy, @Nullable Job prepared) {
        this.id = id;
        this.plan = plan;
        this.snap = snap;
        this.startNanos = startNanos;
        this.occupancy = occupancy;
        inventory = prepared == null ? new AmountMap() : prepared.inventory;
        tasks = prepared == null ? new ArrayList<>() : prepared.tasks;
        unfinishedByScc = prepared == null ? new HashMap<>() : prepared.unfinishedByScc;
        ready = prepared == null ? new PriorityQueue<>(
            Comparator.<Task>comparingInt(t -> t.heavy ? 1 : 0).thenComparingInt(t -> t.level).thenComparingInt(t -> t.pattern)) : prepared.ready;
        waitingOn = prepared == null ? new HashMap<>() : prepared.waitingOn;
        protectedSeeds = prepared == null ? new AmountMap() : prepared.protectedSeeds;
        sccSeeds = prepared == null ? new HashMap<>() : prepared.sccSeeds;
        recycleGuards = prepared == null ? new ArrayList<>() : prepared.recycleGuards;
        contractStep = prepared == null ? new HashMap<>() : prepared.contractStep;
        contractLeft = prepared == null ? new HashMap<>() : prepared.contractLeft;
        drawLater = prepared == null ? new AmountMap() : prepared.drawLater;
        if (prepared != null) {
            unfinishedTasks = prepared.unfinishedTasks;
            targetConsumers = prepared.targetConsumers;
            gates = prepared.gates;
            standIns = prepared.standIns;
        }
    }

    void addTask(Task task) {
        tasks.add(task);
        if (!plan.contracts.isEmpty())
            task.order = gates().orderOf(task.pattern);
        if (task.remaining.signum() <= 0)
            return;
        unfinishedTasks++;
        if (snap.pattern(task.pattern).hasInput(plan.target))
            targetConsumers++;
        if (task.scc != -1)
            unfinishedByScc.merge(task.scc, 1, Integer::sum);
    }

    /** Called once when a task exhausts its runs. True when its loop can release its seeds. */
    boolean taskFinished(Task task) {
        unfinishedTasks--;
        if (snap.pattern(task.pattern).hasInput(plan.target))
            targetConsumers--;
        return task.scc != -1 && unfinishedByScc.merge(task.scc, -1, Integer::sum) == 0;
    }

    void clearTasks() {
        tasks.clear();
        unfinishedTasks = targetConsumers = 0;
        unfinishedByScc.clear();
    }

    private static boolean inLoop(Scc s, int p, int output) {
        if (s.policy(s.memberIndex(output)) == p)
            return true;
        for (int j = 0; j < s.patternCount(); j++)
            if (s.pattern(j) == p)
                return true;
        return false;
    }

    // ── Java memory (estimated structure by structure, see Mem) ──

    /**
     * Java memory of this job's own data: its inventory and the other amount maps, tasks, queues and
     * the plan it runs. The theory version it runs on is shared and not counted (see
     * {@link com.lumina.twinstar.algorithm.cache.Snapshot#memory}).
     */
    public long memoryBytes() {
        long b = Mem.obj(8 + 4 * 5 + 4 * 30 + 4 + 3 * 4) + Mem.hashMapOfInts(unfinishedByScc);
        b += inventory.memoryBytes() + outstanding.memoryBytes() + releasedUnits.memoryBytes() + releasedBytes.memoryBytes()
                + protectedSeeds.memoryBytes() + drawLater.memoryBytes() + machineLost.memoryBytes() + shortage.memoryBytes()
                + toolUses.memoryBytes() + occupancy.memoryBytes() + delivered.memoryBytes();
        b += Mem.arrayList(tasks.size()) + tasks.size() * Mem.obj(5 * 4 + 3 * 4 + 2);
        for (Task t : tasks)
            b += t.remaining.memoryBytes() + t.inFlight.memoryBytes();
        b += Mem.priorityQueue(ready.size()) + Mem.arrayList(retry.size());
        b += Mem.hashMap(waitingOn.size());
        for (Map.Entry<Integer, List<Task>> e : waitingOn.entrySet())
            b += Mem.boxedInt(e.getKey()) + Mem.arrayList(e.getValue().size());
        b += Mem.hashMapOfLongs(outstandingSince);
        b += Mem.treeMap(stuck.size()) + Mem.boxedKeys(stuck.keySet()) + stuck.size() * Mem.obj(16);
        b += Mem.hashMap(sccSeeds.size());
        for (Map.Entry<Integer, AmountMap> e : sccSeeds.entrySet())
            b += Mem.boxedInt(e.getKey()) + e.getValue().memoryBytes();
        b += Mem.arrayList(recycleGuards.size());      // the guards are the plan's own recycles
        b += Mem.hashMapOfInts(contractStep) + Mem.hashMapOfAmounts(contractLeft);
        b += Mem.hashMap(waitingPatterns.size()) + Mem.boxedKeys(waitingPatterns);
        return b + plan.memoryBytes();
    }

    /** Sets the bit of every kind of item this job tracks right now (its inventory, expected returns, seeds, tools, drawn-later items). */
    public void markTrackedItems(java.util.BitSet into) {
        inventory.markKeys(into);
        outstanding.markKeys(into);
        drawLater.markKeys(into);
        protectedSeeds.markKeys(into);
        toolUses.markKeys(into);
        shortage.markKeys(into);
    }

    // ── read access for the CPU screen ──

    public Snapshot snapshot() {
        return snap;
    }

    public AmountMap inventory() {
        return inventory.copy();
    }

    public AmountMap outstanding() {
        return outstanding.copy();
    }

    /** Infinite-source items still to be drawn as the job runs. */
    public AmountMap drawLater() {
        return drawLater.copy();
    }

    public List<Task> tasks() {
        return Collections.unmodifiableList(tasks);
    }

    /** 缺少的材料: what a forced order still lacks from the network. */
    public AmountMap shortage() {
        return shortage.copy();
    }

    /** Started although the plan lacked materials (a forced order). */
    public boolean isForced() {
        return forced;
    }

    /** A forced order cancelled because it waited too long. */
    public boolean isTimedOut() {
        return timedOut;
    }

    /** Per pattern: runs whose materials stayed in a machine that was taken away. */
    public AmountMap machineLosses() {
        return machineLost.copy();
    }

    /** Patterns waiting for someone to offer them again (taken out, or a restored job's pattern is gone). */
    public java.util.Set<Integer> waitingPatterns() {
        return java.util.Set.copyOf(waitingPatterns);
    }

    public List<StuckMark> stuckMarks() {
        return List.copyOf(stuck.values());
    }

    public Amount occupancy() {
        return occupancy;
    }

    public Amount delivered() {
        return delivered;
    }

    public long startNanos() {
        return startNanos;
    }

    public boolean isSuspended() {
        return suspended;
    }

    /** Pause: capacity stays held, returns still go to the pool, nothing runs, the stuck timer stops. */
    public void setSuspended(boolean suspended) {
        this.suspended = suspended;
    }

    /** The hub stopped while things were out: some returns may have gone into network storage. */
    public boolean wasUnloaded() {
        return unloaded;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isCancelled() {
        return cancelled;
    }
}
