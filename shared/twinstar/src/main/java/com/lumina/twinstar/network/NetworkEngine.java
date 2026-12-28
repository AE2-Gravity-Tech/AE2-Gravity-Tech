package com.lumina.twinstar.network;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkOrder;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.network.Refusal;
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
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The twin-star engine on one network. It works while the network has a hub; the first hub has the jobs.
 * <p>
 * Threads: the theory layer and planning are on one background thread, all their changes queued there; the jobs, the network's storage
 * and its patterns are only touched on the server thread.
 */
public final class NetworkEngine implements NetworkService {
    private static final ExecutorService ENGINE = Executors.newSingleThreadExecutor(r -> {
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
    private final NetworkStock store;
    private final Set<NetworkHost> hosts = new LinkedHashSet<>();
    private final KeyIndex index = new KeyIndex();
    private final PatternReader reader = new PatternReader(index);
    private final TheoryLayer theory = new TheoryLayer();       // engine thread only
    private final ConcurrentLinkedQueue<Runnable> patternChanges = new ConcurrentLinkedQueue<>();
    private final HubState hub = new HubState();
    private final Map<Job, EngineJob> views = new IdentityHashMap<>();
    /** by the pattern's source */
    private Map<Object, Known> known = new HashMap<>();
    private int nextPattern;
    private int ticks;
    private @Nullable Data pending;
    private boolean heldLastTick;

    /** @param id -1: the engine does not use it */
    private record Known(int id, int priority, boolean inHub) {
    }

    /** How amounts count against the black hole: as in AE2's cells, 8 items or buckets a byte. */
    private final ByteUnits units = id -> {
        Key key = index.key(id);
        return key == null ? 8 : 8 * Math.max(1, key.amountPerUnit());
    };

    NetworkEngine(Network network) {
        this.network = network;
        this.store = new NetworkStock(network.storage());
        theory.setUnits(units);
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
        }
        if (hasHub()) {
            if (ticks++ % SYNC_TICKS == 0) {
                syncPatterns();
                StockSnapshot stock = stock();
                ENGINE.execute(() -> {
                    applyPatternChanges();
                    theory.applyStock(stock);
                    theory.flush();
                });
            }
            hub.hubTick(env());
        }
        // what the hub holds changes all the time: a save must never find the block unchanged. Once more when it empties
        boolean holds = hub.holdsAnything();
        if (holds || heldLastTick)
            host.changed();
        heldLastTick = holds;
    }

    // ── patterns and stock ──

    private void syncPatterns() {
        Map<Object, Known> now = new HashMap<>();
        List<Pattern> add = new ArrayList<>();
        List<Integer> remove = new ArrayList<>();
        for (Network.Offer offer : network.patterns()) {
            Object source = offer.pattern().source();
            if (now.containsKey(source))
                continue;
            Known old = known.get(source);
            if (old != null && old.priority == offer.priority() && old.inHub == offer.inHub()) {
                now.put(source, old);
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
            now.put(source, new Known(made == null ? -1 : made.id, offer.priority(), offer.inHub()));
        }
        known.forEach((source, old) -> {
            if (old.id >= 0 && !now.containsKey(source))
                remove.add(old.id);
        });
        known = now;
        if (!add.isEmpty() || !remove.isEmpty())
            patternChanges.add(() -> {
                remove.forEach(theory::removePattern);
                add.forEach(theory::addPattern);
            });
    }

    /** Engine thread. */
    private void applyPatternChanges() {
        for (Runnable change; (change = patternChanges.poll()) != null; )
            change.run();
    }

    private StockSnapshot stock() {
        Map<Integer, Amount> byId = new LinkedHashMap<>();
        network.storage().forEach((key, n) -> byId.merge(index.idOf(key), Amount.of(Math.max(0, n)), Amount::add));
        AmountArray amounts = new AmountArray(index.size());
        byId.forEach(amounts::set);
        return new StockSnapshot(amounts, new BitSet());
    }

    // ── orders ──

    /**
     * How to make it with what the network has now. The stock is read here, the plan is made in the background.
     *
     * @param bestEffort as many as there is material for
     */
    public Future<Planned> plan(Key what, Amount amount, boolean bestEffort) {
        syncPatterns();
        int target = index.idOf(what);      // before the stock is read: that is as long as the index
        StockSnapshot stock = stock();
        Amount free = free();
        return ENGINE.submit(() -> {
            try {
                applyPatternChanges();
                theory.applyStock(stock);
                Snapshot snapshot = theory.flush();
                long start = System.nanoTime();
                OrderResult r = Planner.order(snapshot, stock, target, amount, bestEffort ? OrderMode.BEST_EFFORT : OrderMode.EXACT, free, new Overlay(), Deadline.NONE);
                long nanos = System.nanoTime() - start;
                if (r instanceof OrderResult.Accepted accepted)
                    return new Planned(what, amount, accepted.plan(), snapshot, index, true, nanos);
                if (r instanceof OrderResult.Rejected rejected)
                    return new Planned(what, amount, rejected.plan(), snapshot, index, false, nanos);
                throw new IllegalStateException("planning took too long");
            } catch (RuntimeException | Error e) {
                Twinstar.platform().warn("Planning " + amount + " x " + what + " failed", e);
                throw e;
            }
        });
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
        Job job = planned.plan().usage.compareTo(free()) > 0 ? null : hub.submit(planned.plan(), planned.snapshot(), env());
        if (job == null) {
            Planned again;
            try {
                again = plan(planned.what(), planned.plan().amount, false).get(REPLAN_WAIT_MS, TimeUnit.MILLISECONDS);
            } catch (Exception e) {
                return Started.refused(Refusal.INCOMPLETE);
            }
            if (!again.fits())
                return Started.refused(Refusal.TOO_BIG);
            job = again.isComplete() ? hub.submit(again.plan(), again.snapshot(), env()) : null;
        }
        return started(job, player);
    }

    /** Although materials are missing: what can be made is made, the rest is taken when it turns up in the network. */
    public Started startForced(Planned planned, @Nullable UUID player) {
        if (!hasHub())
            return Started.refused(Refusal.NO_HUB);
        if (!planned.fits() || planned.plan().usage.compareTo(free()) > 0)
            return Started.refused(Refusal.TOO_BIG);
        if (hub.forcedWaiting() >= ExecutionSettings.maxForcedJobs())
            return Started.refused(Refusal.BUSY);
        return started(hub.submitForced(planned.plan(), planned.snapshot(), env()), player);
    }

    private static Started started(@Nullable Job job, @Nullable UUID player) {
        if (job == null)
            return Started.refused(Refusal.INCOMPLETE);
        job.player = player;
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
        return new Submitted(started.job() == null ? null : view(started.job()), started.refusal());
    }

    private EngineJob view(Job job) {
        return views.computeIfAbsent(job, j -> new EngineJob(this, index, j));
    }

    @Override
    public List<EngineJob> jobs() {
        views.keySet().retainAll(hub.jobs());
        List<EngineJob> out = new ArrayList<>();
        for (Job job : hub.jobs())
            out.add(view(job));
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

    /** The jobs to save with the host's block; null when they are not its or there are none. */
    public @Nullable Data jobsOf(NetworkHost host) {
        if (host != first())
            return null;
        if (pending != null)
            return pending;     // not put back yet: as they were
        if (!hub.holdsAnything())
            return null;
        try {
            return JobStore.save(hub, index, codec, System.nanoTime(), job -> {
                Data extra = new Data();
                if (job.player != null)
                    extra.putUUID("player", job.player);
                return extra;
            });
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

    /** The hub's block is broken: all its jobs end, back into the network, and to {@code rest} what does not fit there. */
    public void broken(NetworkHost host, BiConsumer<Key, Amount> rest) {
        boolean mine = host == first();
        Data saved = mine && pending != null ? pending : host.takeParked();
        if (mine)
            pending = null;
        // another hub than the first has only what is parked with it, which must not touch the running jobs
        HubState target = mine ? hub : new HubState();
        if (saved != null)
            load(target, saved);
        target.breakDown(env(), rest::accept);
    }
}
