package com.lumina.twinstar.network;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkOrder;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.network.Refusal;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.cache.TheoryLayer;
import com.lumina.twinstar.algorithm.execution.ExecutionEnv;
import com.lumina.twinstar.algorithm.execution.ExecutionSettings;
import com.lumina.twinstar.algorithm.execution.HubState;
import com.lumina.twinstar.algorithm.execution.Job;
import com.lumina.twinstar.algorithm.execution.JobStore;
import com.lumina.twinstar.algorithm.execution.KeyIndex;
import com.lumina.twinstar.algorithm.execution.SaveCodec;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.AmountArray;
import com.lumina.twinstar.algorithm.model.ByteUnits;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.OrderMode;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.model.StockSnapshot;
import com.lumina.twinstar.algorithm.planning.OrderResult;
import com.lumina.twinstar.algorithm.planning.Planner;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The twin-star engine on one network. It works while the network has a hub; the first hub has the jobs.
 * <p>
 * Threads: each network queues its theory updates and plans in order on a shared worker pool; the jobs, the network's storage
 * and its patterns are only touched on the server thread.
 */
public final class NetworkEngine implements NetworkService {
    private static final int WORKERS = Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));
    private static final ExecutorService ENGINE = Executors.newFixedThreadPool(WORKERS, r -> {
        Thread t = new Thread(r, "TwinStar Engine");
        t.setDaemon(true);
        return t;
    });
    /** Patterns and stock are looked at about once a second; before an order always. */
    private static final int SYNC_TICKS = 20;
    /** What the hub may take of a tick. */
    private static final long TICK_BUDGET_NANOS = 5_000_000L;
    /** An order is planned once more when the stock changed since; this bounds the wait. */
    private static final long REPLAN_WAIT_MS = 2_000L;
    /** Stands for "unlimited" where an amount is needed. */
    private static final Amount UNLIMITED = Amount.of(BigInteger.ONE.shiftLeft(1 << 16));

    private final Network network;
    private final Executor worker;
    private final NetworkStock store;
    private final Set<NetworkHost> hosts = new LinkedHashSet<>();
    private final KeyIndex index = new KeyIndex();
    private final PatternReader reader = new PatternReader(index);
    private final TheoryLayer theory = new TheoryLayer();       // engine thread only
    private CompletableFuture<Void> tail = CompletableFuture.completedFuture(null);
    private @Nullable StockSnapshot previous;  // worker only
    private final HubState hub = new HubState();
    private final ArrayDeque<Replan> replans = new ArrayDeque<>();
    private final Map<Job, NetworkJob> views = new IdentityHashMap<>();
    /** by the pattern's source */
    private final Map<Object, Known> known = new HashMap<>();
    private long scan;
    private int nextPattern;
    private int ticks;
    private @Nullable Data pending;
    private boolean heldLastTick;

    /** Server thread only. The scan number deduplicates offers without rebuilding a map every tick. */
    private static final class Known {
        final int id, priority;
        final boolean inHub;
        long seen;

        Known(int id, int priority, boolean inHub, long seen) {
            this.id = id; // -1 for a pattern the engine does not use
            this.priority = priority;
            this.inHub = inHub;
            this.seen = seen;
        }
    }

    /** How amounts count against the black hole: as in AE2's cells, 8 items or buckets a byte. */
    private final ByteUnits units = id -> {
        Key key = index.key(id);
        return key == null ? 8 : 8 * Math.max(1, key.amountPerUnit());
    };

    NetworkEngine(Network network) {
        this(network, ENGINE);
    }

    NetworkEngine(Network network, Executor worker) {
        this.worker = worker;
        this.network = network;
        this.store = new NetworkStock(network.storage());
        theory.setUnits(units);
        if (Boolean.getBoolean("twinstar.dispatchDebug"))
            hub.setDebugLog(java.util.logging.Logger.getLogger("TwinStar.Dispatch")::info);
    }

    // ── the hubs ──

    private @Nullable NetworkHost first() {
        return hosts.isEmpty() ? null : hosts.iterator().next();
    }

    @Override
    public boolean hasHub() {
        NetworkHost host = first();
        return host != null && host.isActive() && network.isActive(host);
    }

    @Override
    public void added(NetworkHost host) {
        hosts.add(host);
        Data parked = host.takeParked();
        if (parked == null)
            return;
        if (host == first() && !hub.holdsAnything() && pending == null)
            pending = parked;
        else
            host.park(parked);      // a second hub: its jobs wait with it
    }

    @Override
    public void removed(NetworkHost host) {
        if (host == first()) {
            host.park(jobsOf(host));
            discardReplans();
            hub.forgetAll();
            pending = null;
        }
        hosts.remove(host);
    }

    @Override
    public void tick() {
        NetworkHost host = first();
        if (host == null)
            return;
        // as soon as the network runs, even when the hub cannot work yet
        if (pending != null && network.isActive(host)) {
            Data jobs = pending;
            pending = null;
            load(hub, jobs);
            for (Data entry : jobs.getList("replans")) {
                Key key = network.readKey(entry.getData("target"));
                if (key != null) {
                    Replan retry = retry(key, Amount.of(new BigInteger(entry.getString("amount"))), entry.getUUID("player"));
                    retry.setSuspended(entry.getBoolean("suspended"));
                }
            }
        }
        if (hasHub()) {
            if (ticks++ % SYNC_TICKS == 0) {
                syncPatterns();
                StockSnapshot stock = stock();
                enqueue(() -> refresh(stock));
            }
            resumeReplan();
            hub.hubTick(env());
        }
        // what the hub holds changes all the time: a save must never find the block unchanged. Once more when it empties
        boolean holds = hub.holdsAnything() || !replans.isEmpty();
        if (holds || heldLastTick)
            host.changed();
        heldLastTick = holds;
    }

    // ── patterns and stock ──

    private void syncPatterns() {
        scan++;
        int seen = 0;
        List<Pattern> add = new ArrayList<>();
        List<Integer> remove = new ArrayList<>();
        for (Network.Offer offer : network.patterns()) {
            Object source = offer.pattern().source();
            Known old = known.get(source);
            if (old != null && old.seen == scan)
                continue;
            seen++;
            if (old != null && old.priority == offer.priority() && old.inHub == offer.inHub()) {
                old.seen = scan;
                continue;
            }
            Pattern made = null;
            try {
                made = reader.read(offer, nextPattern);
            } catch (RuntimeException e) {
                Twinstar.platform().warn("The twin-star engine skips a pattern it cannot read: " + source, e);
            }
            if (made != null) {
                nextPattern++;
                add.add(made);
            }
            if (old != null && old.id >= 0)
                remove.add(old.id);
            known.put(source, new Known(made == null ? -1 : made.id, offer.priority(), offer.inHub(), scan));
        }
        if (seen < known.size())
            known.values().removeIf(old -> {
                if (old.seen == scan)
                    return false;
                if (old.id >= 0)
                    remove.add(old.id);
                return true;
            });
        if (!add.isEmpty() || !remove.isEmpty())
            enqueue(() -> {
                remove.forEach(theory::removePattern);
                add.forEach(theory::addPattern);
            });
    }

    /** Called on the server thread. An earlier order never sees a later pattern change.
     * Keep updates independent of the cancellable order that requested them. */
    private void enqueue(Runnable task) {
        tail = tail.handleAsync((ignored, failure) -> {
            if (failure != null)
                Twinstar.platform().warn("Updating the twin-star network failed", failure);
            task.run();
            return null;
        }, worker);
    }

    private Snapshot refresh(StockSnapshot stock) {
        StockSnapshot old = previous;
        previous = null; // a failed refresh forces a full pass next time
        if (old == null || stock.size() != old.size())
            theory.applyStock(stock);
        else
            for (int i = 0; i < stock.size(); i++) {
                Amount n = stock.stock(i);
                if (!n.equals(old.stock(i)) || stock.isInfinite(i) != old.isInfinite(i))
                    theory.onStockChanged(i, n, stock.isInfinite(i));
            }
        Snapshot snap = theory.flush();
        previous = stock;
        return snap;
    }

    /** Write straight into the snapshot. The index can grow during the first scan.
     * Duplicate entries sum exactly even when they exceed a long. */
    private StockSnapshot stock() {
        class Counts implements BiConsumer<Key, Long> {
            AmountArray amounts = new AmountArray(index.size());

            @Override
            public void accept(Key key, Long n) {
                int id = index.idOf(key);
                if (id >= amounts.size())
                    amounts = amounts.resized(Math.max(id + 1, Math.max(16, amounts.size() * 2)));
                if (n > 0)
                    amounts.add(id, Amount.of(n));
            }
        }
        Counts counts = new Counts();
        network.storage().forEach(counts);
        int size = index.size();
        AmountArray amounts = counts.amounts;
        return new StockSnapshot(amounts.size() == size ? amounts : amounts.resized(size), new BitSet());
    }

    // ── orders ──

    /**
     * How to make it with what the network has now. The stock is read here, the plan is made in the background.
     *
     * @param bestEffort as many as there is material for
     */
    public Future<Planned> plan(Key what, Amount amount, boolean bestEffort) {
        return planAsync(what, amount, bestEffort);
    }

    CompletableFuture<Planned> planAsync(Key what, Amount amount, boolean bestEffort) {
        long start = System.nanoTime();
        syncPatterns();
        int target = index.idOf(what);      // before the stock is read: that is as long as the index
        StockSnapshot stock = stock();
        Amount free = free();
        CompletableFuture<Planned> task = new CompletableFuture<>();
        enqueue(() -> {
            if (task.isCancelled())
                return;
            try {
                Snapshot snapshot = refresh(stock);
                OrderResult r = Planner.order(snapshot, stock, target, amount, bestEffort ? OrderMode.BEST_EFFORT : OrderMode.EXACT, free, new Overlay(), Deadline.NONE);
                if (task.isCancelled())
                    return;
                if (r instanceof OrderResult.Accepted accepted)
                    task.complete(Planned.prepare(what, amount, accepted.plan(), snapshot, index, true, start));
                else if (r instanceof OrderResult.Rejected rejected)
                    task.complete(Planned.prepare(what, amount, rejected.plan(), snapshot, index, false, start));
                else
                    throw new IllegalStateException("planning took too long");
            } catch (RuntimeException | Error e) {
                task.completeExceptionally(e);
                Twinstar.platform().warn("Planning " + amount + " x " + what + " failed", e);
            }
        });
        return task;
    }

    private Amount free() {
        NetworkHost host = first();
        if (host == null)
            return Amount.ZERO;
        BigInteger most = host.capacity();
        return most == null ? UNLIMITED : hub.freeCapacity(Amount.of(most));
    }

    /**
     * Takes all the materials into a new job, or nothing. When the stock changed since, it is planned once more.
     *
     * @param player who is told when it is done, or null
     */
    public Started start(Planned planned, @Nullable UUID player) {
        if (!hasHub())
            return Started.refused(Refusal.NO_HUB);
        if (!planned.fits())
            return Started.refused(Refusal.TOO_BIG);
        if (!planned.isComplete())
            return Started.refused(Refusal.INCOMPLETE);
        Job job = planned.plan().usage.compareTo(free()) > 0 ? null : hub.submit(planned.plan(), planned.snapshot(), env(), planned.prepared());
        if (job == null) {
            Replan retry = retry(planned.what(), planned.plan().amount, player);
            if (player != null)
                network.tell(player, Text.of("message.twinstar.replan.pending", retry.target()));
            return new Started(null, null, retry);
        }
        return started(job, player, planned);
    }

    private Replan retry(Key target, Amount amount, @Nullable UUID player) {
        Replan retry = new Replan(this, target, amount, player);
        replans.addLast(retry);
        return retry;
    }

    /** The worker prepares a detached job. Claim stock on the server, once, in submission order. */
    private void resumeReplan() {
        Replan retry = replans.peekFirst();
        if (retry == null)
            return;
        if (!retry.ready()) {
            if (retry.elapsedNanos() >= TimeUnit.MILLISECONDS.toNanos(REPLAN_WAIT_MS)) {
                replans.removeFirst();
                refuse(retry, Text.of("message.twinstar.replan.timeout", retry.target()));
            }
            return;
        }
        replans.removeFirst();
        Planned again = retry.result();
        if (again == null) {
            refuse(retry, Text.of("message.twinstar.replan.failed", retry.target()));
            return;
        }
        if (!again.fits() || again.plan().usage.compareTo(free()) > 0) {
            refuse(retry, Text.of("message.twinstar.replan.capacity", retry.target()));
            return;
        }
        if (!again.isComplete()) {
            refuse(retry, missing(again));
            return;
        }
        Job job = hub.submit(again.plan(), again.snapshot(), env(), again.prepared());
        if (job == null) {
            refuse(retry, Text.of("message.twinstar.replan.changed", retry.target()));
            return;
        }
        job.player = retry.player;
        retry.attach(new EngineJob(this, index, job, again.total()));
        views.put(job, retry);
        if (retry.player != null)
            network.tell(retry.player, Text.of("message.twinstar.replan.started", retry.target()));
    }

    private static Text missing(Planned again) {
        // One example keeps even a very large shortage to one message.
        for (var entry : again.plan().missing.entries()) {
            Key key = again.index().key(entry.getKey());
            if (key != null) {
                String amount = BigAmountFormat.fullForm(entry.getValue().bigValue(), key.amountPerUnit(), key.unit());
                return Text.of("message.twinstar.replan.missing", again.what(), key, amount);
            }
        }
        return Text.of("message.twinstar.replan.incomplete", again.what());
    }

    private void refuse(Replan retry, Text reason) {
        retry.discard();
        if (retry.player != null)
            network.tell(retry.player, reason);
    }

    void cancel(Replan retry) {
        if (replans.remove(retry))
            retry.discard();
    }

    private void discardReplans() {
        while (!replans.isEmpty())
            replans.removeFirst().discard();
    }

    /** Although materials are missing: what can be made is made, the rest is taken when it turns up in the network. */
    public Started startForced(Planned planned, @Nullable UUID player) {
        if (!hasHub())
            return Started.refused(Refusal.NO_HUB);
        if (!planned.fits() || planned.plan().usage.compareTo(free()) > 0)
            return Started.refused(Refusal.TOO_BIG);
        if (hub.forcedWaiting() >= ExecutionSettings.maxForcedJobs())
            return Started.refused(Refusal.BUSY);
        return started(hub.submitForced(planned.plan(), planned.snapshot(), env(), planned.prepared()), player, planned);
    }

    private Started started(@Nullable Job job, @Nullable UUID player, Planned planned) {
        if (job == null)
            return Started.refused(Refusal.INCOMPLETE);
        job.player = player;
        views.put(job, new EngineJob(this, index, job, planned.total()));
        return new Started(job, null);
    }

    @Override
    public Future<Planned> order(Key what, long amount, boolean bestEffort) {
        return plan(what, Amount.of(amount), bestEffort);
    }

    @Override
    public Submitted submit(NetworkOrder order, @Nullable UUID player, boolean anyway) {
        Planned planned = (Planned) order;
        Started started = anyway && !planned.isComplete() ? startForced(planned, player) : start(planned, player);
        return new Submitted(started.job() == null ? started.pending() : view(started.job()), started.refusal());
    }

    private NetworkJob view(Job job) {
        return views.computeIfAbsent(job, j -> new EngineJob(this, index, j));
    }

    @Override
    public List<NetworkJob> jobs() {
        views.keySet().retainAll(hub.jobs());
        List<NetworkJob> out = new ArrayList<>();
        for (Job job : hub.jobs())
            out.add(view(job));
        out.addAll(replans);
        return out;
    }

    @Override
    public long requested(Key key) {
        int id = index.find(key);
        return id < 0 ? 0 : hub.requestedAmount(id).saturatedLong();
    }

    @Override
    public long freeCapacity() {
        return free().saturatedLong();
    }

    @Override
    public int parallelism() {
        NetworkHost host = first();
        BigInteger p = host == null ? BigInteger.ZERO : host.parallelism();
        return p == null ? Integer.MAX_VALUE : p.min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
    }

    /** What it holds goes back into the network. */
    public void cancel(Job job) {
        if (hub.jobs().contains(job))
            hub.cancel(job, env());
    }

    /** Told of each job that is done. */
    public void onDone(Consumer<Job> told) {
        hub.setOnDone(told::accept);
    }

    /** The thing a number in a plan or a job stands for. */
    public @Nullable Key key(int item) {
        return index.key(item);
    }

    private ExecutionEnv env() {
        NetworkHost host = first();
        BigInteger p = host == null ? BigInteger.ONE : host.parallelism();
        return new ExecutionEnv(index, store, network.power(), null, network.sites(), List.of(), p == null ? null : Amount.of(p.max(BigInteger.ONE)),
                System.nanoTime(), TICK_BUDGET_NANOS, null);
    }

    @Override
    public long insert(Key key, long amount, boolean simulate) {
        int id = store.isDelivering() || amount <= 0 ? -1 : index.find(key);
        if (id < 0)
            return 0;
        return simulate ? Math.min(amount, hub.requestedAmount(id).saturatedLong()) : hub.onInsert(id, Amount.of(amount), System.nanoTime()).saturatedLong();
    }

    // ── saving ──

    @Override
    public @Nullable Data jobsOf(NetworkHost host) {
        if (host != first())
            return null;
        if (pending != null)
            return pending;     // not put back yet: as they were
        if (!hub.holdsAnything() && replans.isEmpty())
            return null;
        try {
            Data saved = JobStore.save(hub, index, codec, System.nanoTime(), job -> {
                Data extra = new Data();
                if (job.player != null)
                    extra.putUUID("player", job.player);
                return extra;
            });
            if (!replans.isEmpty()) {
                DataList retries = new DataList();
                for (Replan retry : replans)
                    retries.add(retry.save(network));
                saved.put("replans", retries);
            }
            return saved;
        } catch (RuntimeException e) {
            Twinstar.platform().warn("The twin-star engine could not save its jobs", e);
            return null;
        }
    }

    private void load(HubState into, Data jobs) {
        for (JobStore.Loaded loaded : JobStore.load(into, jobs, index, codec, () -> nextPattern++, units, System.nanoTime(),
                line -> Twinstar.platform().warn(line, null)))
            loaded.job().player = loaded.extra().getUUID("player");
    }

    private final SaveCodec codec = new SaveCodec() {
        @Override
        public Data writeKey(Key key) {
            return network.writeKey(key);
        }

        @Override
        public @Nullable Key readKey(Data data) {
            return network.readKey(data);
        }

        @Override
        public @Nullable Data writeSource(@Nullable Object source) {
            return source == null ? null : network.writePattern(source);
        }

        @Override
        public @Nullable Object readSource(Data data) {
            return network.readPattern(data);
        }
    };

    @Override
    public void broken(NetworkHost host, BiConsumer<Key, Long> rest) {
        boolean mine = host == first();
        Data saved = mine && pending != null ? pending : host.takeParked();
        if (mine) {
            pending = null;
            discardReplans();
        }
        // another hub than the first has only what is parked with it, which must not touch the running jobs
        HubState target = mine ? hub : new HubState();
        if (saved != null)
            load(target, saved);
        target.breakDown(env(), (key, amount) -> rest.accept(key, amount.saturatedLong()));
    }
}
