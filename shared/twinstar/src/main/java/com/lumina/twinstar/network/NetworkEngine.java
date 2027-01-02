package com.lumina.twinstar.network;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Craft;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkOrder;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.network.Refusal;
import com.lumina.bridge.port.World;
import com.lumina.corelib.util.BigAmountFormat;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.cache.TheoryLayer;
import com.lumina.twinstar.algorithm.execution.ExecutionEnv;
import com.lumina.twinstar.algorithm.execution.ExecutionSettings;
import com.lumina.twinstar.usage.Usage;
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
import com.lumina.twinstar.algorithm.model.PatternLocation;
import com.lumina.twinstar.algorithm.model.StockSnapshot;
import com.lumina.twinstar.algorithm.planning.OrderResult;
import com.lumina.twinstar.algorithm.planning.Planner;
import com.lumina.twinstar.api.IMachineAccess;
import com.lumina.twinstar.graph.GraphNode;
import com.lumina.twinstar.graph.NodeSettings;
import com.lumina.twinstar.graph.OrderRules;
import com.lumina.twinstar.graph.PatternBook;
import com.lumina.twinstar.order.ItemMark;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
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
import java.util.function.Function;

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
    /** Between two looks at what is to be in stock. */
    private static final int REQUEST_TICKS = 10;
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
    private final PatternReader reader = new PatternReader(index, this::isMark);
    private final TheoryLayer theory = new TheoryLayer();       // engine thread only
    private CompletableFuture<Void> tail = CompletableFuture.completedFuture(null);
    private @Nullable StockSnapshot previous;  // worker only
    /** the last one, for whoever looks at it */
    private volatile @Nullable Snapshot published;
    private final HubState hub = new HubState();
    private final com.lumina.twinstar.metrics.PlanStats planStats = new com.lumina.twinstar.metrics.PlanStats();
    private final com.lumina.twinstar.metrics.Trend trend = new com.lumina.twinstar.metrics.Trend();
    /** The size of the last version that was measured. */
    private volatile Snapshot.@Nullable Memory measured;
    private long measuring = Long.MIN_VALUE;
    private volatile TheoryLayer.@Nullable FlushStats lastFlush;
    private volatile long lastFlushAt;
    private final ArrayDeque<Replan> replans = new ArrayDeque<>();
    private final Map<Job, NetworkJob> views = new IdentityHashMap<>();
    /** by the pattern's source */
    private final Map<Object, Known> known = new HashMap<>();
    private long scan;
    private int nextPattern;
    private int ticks;
    private @Nullable Data pending;
    private boolean heldLastTick;
    private final PatternBook book = new PatternBook(this::saveBook);
    private final StockRequests requests = new StockRequests(this::isMark, this::saveRequests);
    /** The machine access interfaces on the network. */
    private final Set<IMachineAccess> interfaces = Collections.newSetFromMap(new LinkedHashMap<>());
    private final List<Consumer<Job>> told = new ArrayList<>();

    /** Server thread only. The scan number deduplicates offers without rebuilding a map every tick. */
    private static final class Known {
        final int id, priority;
        final boolean inHub;
        final @Nullable Key item;
        final NetworkPattern pattern;
        final @Nullable Key machine;
        final List<GraphNode> nodes;
        /** what there was of its materials with other data on them */
        final @Nullable List<Key> variants;
        long seen;

        Known(int id, Network.Offer offer, @Nullable Key machine, List<GraphNode> nodes, @Nullable List<Key> variants, long seen) {
            this.machine = machine;
            this.id = id; // -1 for a pattern the engine does not use
            this.priority = offer.priority();
            this.inHub = offer.inHub();
            this.item = offer.pattern().item();
            this.pattern = offer.pattern();
            this.nodes = nodes;
            this.variants = variants;
            this.seen = seen;
        }
    }

    /** How amounts count against the black hole: as in AE2's cells, 8 items or buckets a byte. */
    private final ByteUnits units = id -> {
        Key key = index.key(id);
        return key == null ? 8 : 8 * Math.max(1, key.amountPerUnit());
    };

    /** Of all networks there are; one whose network is gone goes with it. */
    private static final Set<NetworkEngine> LIVE = Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private static final Consumer<String> DEBUG = java.util.logging.Logger.getLogger("TwinStar.Dispatch")::info;
    private static boolean debugging = Boolean.getBoolean("twinstar.dispatchDebug");

    /** Server thread. */
    public static List<NetworkEngine> withHub() {
        synchronized (LIVE) {
            return LIVE.stream().filter(NetworkEngine::hasHub).toList();
        }
    }

    public static boolean isDebugging() {
        return debugging;
    }

    /** The detailed log of what goes where, of every network. */
    public static void debug(boolean on) {
        debugging = on;
        synchronized (LIVE) {
            LIVE.forEach(each -> each.hub.setDebugLog(on ? DEBUG : null));
        }
    }

    NetworkEngine(Network network) {
        this(network, ENGINE);
    }

    NetworkEngine(Network network, Executor worker) {
        this.worker = worker;
        this.network = network;
        this.store = new NetworkStock(network);
        theory.setUnits(units);
        hub.setUsage(new Sent());
        hub.setOnDone(job -> {
            writeRecords(job);
            tellDone(job);
            told.forEach(t -> t.accept(job));
        });
        synchronized (LIVE) {
            LIVE.add(this);
        }
        if (debugging)
            hub.setDebugLog(DEBUG);
    }

    /** It only stands for something, and is never in stock. */
    boolean isMark(Key key) {
        return network.isMark(key);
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
        if (host == first()) {
            book.load(host.patternBook(), network::readKey);
            requests.load(host.requests(), network::readKey);
        }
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
            hosts.remove(host);
            NetworkHost next = first();
            book.load(next == null ? null : next.patternBook(), network::readKey);
            requests.load(next == null ? null : next.requests(), network::readKey);
        }
        hosts.remove(host);
    }

    /** What the player attached to the network's patterns. It is kept with the first hub, and goes with it. */
    public PatternBook patternBook() {
        return book;
    }

    // ── what is to be in stock ──

    /** Kept with the first hub, and goes with it. */
    public StockRequests requests() {
        return requests;
    }

    private void saveRequests() {
        NetworkHost host = first();
        if (host != null)
            host.requests(requests.save(network::writeKey));
    }

    /** How much of it the network stores. */
    public long amountOf(Key what) {
        return network.storage().extract(what, Long.MAX_VALUE, true);
    }

    /** Has it made for nobody in particular: by the hub, or by AE2's own CPUs while there is none. Null when nothing can be ordered now. */
    @Nullable Craft craft(Key what, long amount) {
        if (hosts.isEmpty() || !hasHub())
            return hosts.isEmpty() || pending == null ? network.craft(what, amount) : null;
        if (pending != null)
            return null;
        for (NetworkJob job : jobs())       // one from before the world was loaded
            if (isForNobody(job) && !job.isFinished() && !wasCancelled(job) && what.equals(job.target()))
                return new HubCraft(this, job);
        return new HubCraft(this, what, amount);
    }

    /** What was asked for by hand, until it is made or cannot be. */
    private final List<Craft> wishes = new ArrayList<>();

    /** Has one made for nobody in particular; false when no pattern of the network makes it. */
    public boolean makeOne(Key what) {
        if (network.patterns().stream().noneMatch(offer -> offer.pattern().outputs().stream().anyMatch(out -> out.key().equals(what))))
            return false;
        Craft craft = craft(what, 1);
        return craft != null && wishes.add(craft);
    }

    /** False for one that went with a hub. */
    boolean has(NetworkJob job) {
        return job instanceof EngineJob made ? hub.jobs().contains(made.job()) : job instanceof Replan retry && (retry.running() == null ? replans.contains(retry) : has(retry.running()));
    }

    static boolean wasCancelled(NetworkJob job) {
        return job instanceof EngineJob made ? made.job().isCancelled() : job instanceof Replan retry && (retry.running() == null ? retry.isFinished() : wasCancelled(retry.running()));
    }

    private static boolean isForNobody(NetworkJob job) {
        return job instanceof EngineJob made ? made.job().player == null : job instanceof Replan retry && retry.player == null;
    }

    /** A thing as a node's setting names it. */
    public Data write(Key key) {
        return network.writeKey(key);
    }

    public enum Stored {DONE, ALREADY_THERE, NO_ROOM}

    public Network network() {
        return network;
    }

    /** All that the network stores; with or without a hub. */
    public com.lumina.bridge.port.Contents stored() {
        return network.storage();
    }

    /** Puts a written pattern into the first hub that has room. */
    public Stored store(Key pattern) {
        for (NetworkHost host : hosts)
            if (host.patterns().contains(pattern))
                return Stored.ALREADY_THERE;
        for (NetworkHost host : hosts)
            if (host.isActive() && host.store(pattern))
                return Stored.DONE;
        return Stored.NO_ROOM;
    }

    private void saveBook() {
        NetworkHost host = first();
        if (host != null)
            host.patternBook(book.isEmpty() ? null : book.save(network::writeKey));
    }

    /** The job is done, so all its products are back: the record nodes of its patterns count their runs. */
    private void writeRecords(Job job) {
        job.plan.patternTimes.forEach((p, runs) -> {
            Pattern pattern = job.snapshot().pattern(p);
            Known k = pattern == null ? null : known.get(pattern.source());
            if (k != null && k.item != null)
                book.ran(k.item, runs.saturatedLong());
        });
    }

    // ── machines ──

    /** An interface that came to this network; it says so again after the network changed. */
    public void join(IMachineAccess access) {
        interfaces.add(access);
    }

    /** Tells what goes where. */
    private final class Sent implements HubState.UsageSink {
        @Override
        public void used(com.lumina.twinstar.api.IMachine machine, Key key, long amount) {
            Usage.used(machine, key, amount, Usage.HUB);
        }

        @Override
        public void sent(com.lumina.bridge.port.PatternSite site, Pattern pattern, long runs) {
            com.lumina.bridge.Place from = network.place(site.host());
            if (from == null)
                return;
            Usage.Source source = new Usage.Source(from, null, -1);
            for (int i = 0; i < pattern.inputCount(); i++) {
                Key key = index.key(pattern.inputItem(i));
                BigInteger amount = pattern.inputAmount(i).bigValue().multiply(BigInteger.valueOf(runs));
                // what comes back unchanged is not used up
                if (key != null && pattern.inputKind(i) != com.lumina.twinstar.algorithm.model.InputKind.CONTAINER)
                    Usage.add(source, key, amount.bitLength() < Long.SIZE ? amount.longValue() : Long.MAX_VALUE, com.lumina.twinstar.monitor.Transfers.PROVIDER);
            }
        }
    }

    /** The machine access interfaces on the network. */
    public Collection<IMachineAccess> interfaces() {
        return Collections.unmodifiableSet(interfaces);
    }

    /** What the engine last worked out of the patterns; null before that. */
    public @Nullable Snapshot snapshot() {
        return published;
    }

    /** Its number in the {@link #snapshot}, -1 for none. */
    public int find(Key key) {
        return index.find(key);
    }

    public void leave(IMachineAccess access) {
        interfaces.remove(access);
    }

    private List<IMachineAccess> machines() {
        List<IMachineAccess> out = new ArrayList<>();
        for (IMachineAccess access : interfaces)
            out.addAll(access.accessPoints());
        return out;
    }

    /** What a linked machine is doing. {@code output}: the main product of the run in it; {@code fed} of {@code total}: how much of that run's materials is in. */
    public record MachineView(State state, @Nullable Key output, long fed, long total, long runs) {
        public enum State {
            /** no power, or not on the network */
            INACTIVE,
            NO_HUB,
            /** no pattern in the hub is for it */
            NO_PATTERN,
            IDLE,
            /** materials of a run going in */
            FEEDING,
            /** runs in it whose products are not all back */
            WORKING
        }
    }

    public MachineView look(IMachineAccess access) {
        if (!access.isAccessActive())
            return new MachineView(MachineView.State.INACTIVE, null, 0, 0, 0);
        if (!hasHub())
            return new MachineView(MachineView.State.NO_HUB, null, 0, 0, 0);
        HubState.MachineStatus s = hub.machineStatus(access);
        if (s == null)
            return new MachineView(isAskedFor(access) ? MachineView.State.IDLE : MachineView.State.NO_PATTERN, null, 0, 0, 0);
        Pattern p = s.job().snapshot().pattern(s.pattern());
        Key output = null;
        for (int o = 0; o < p.outputCount() && output == null; o++)
            if (!p.isByproduct(o))
                output = index.key(p.outputItem(o));
        return new MachineView(s.feeding() ? MachineView.State.FEEDING : MachineView.State.WORKING, output, s.fed(), s.total(), s.runsIn().saturatedLong());
    }

    /** Some pattern in the hub is for that machine, or for the one it also stands for. */
    private boolean isAskedFor(IMachineAccess access) {
        World world = access.getMachineWorld();
        String there = world == null || !world.isLoaded(access.getMachinePos()) ? null : world.blockVariety(access.getMachinePos());
        for (Known k : known.values())
            if (k.inHub && k.machine != null && (k.machine.variety().equals(there) || access.getMachine() != null && k.machine.sameVariety(access.getMachine())))
                return true;
        return false;
    }

    /** What kinds of machine a pattern can be sent to now. */
    private Set<String> machineKinds() {
        Set<String> out = new HashSet<>();
        for (IMachineAccess access : machines()) {
            World world = access.getMachineWorld();
            if (world == null || !world.isLoaded(access.getMachinePos()))
                continue;
            String there = world.blockVariety(access.getMachinePos());
            if (there != null)
                out.add(there);
            if (access.getMachine() != null)
                out.add(access.getMachine().variety());
        }
        return out;
    }

    @Override
    public void tick() {
        wishes.removeIf(craft -> {
            Craft.Stage stage = craft.look(true);
            return stage == Craft.Stage.DONE || stage == Craft.Stage.FAILED;
        });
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
            if (ticks % REQUEST_TICKS == 0)
                requests.tick(this, ticks);
            hub.hubTick(env());
        }
        // what the hub holds changes all the time: a save must never find the block unchanged. Once more when it empties
        boolean holds = hub.holdsAnything() || !replans.isEmpty();
        if (holds || heldLastTick)
            host.changed();
        heldLastTick = holds;
    }

    // ── the patterns as a player sees them ──

    /** A pattern on the network with what is attached to it. */
    public record Seen(Key item, NetworkPattern pattern, boolean inHub, List<GraphNode> nodes) {
    }

    /** Who makes and who takes each thing, and the patterns by their items. */
    private record Links(Map<Key, Seen> byItem, Map<Key, List<Seen>> makers, Map<Key, List<Seen>> users) {
    }

    /** Null after a change of the patterns. */
    private @Nullable Links links;

    private Links links() {
        syncPatterns();
        if (links != null)
            return links;
        Links now = new Links(new LinkedHashMap<>(), new LinkedHashMap<>(), new HashMap<>());
        for (Known k : known.values()) {
            if (k.item == null)
                continue;
            Seen seen = new Seen(k.item, k.pattern, k.inHub, k.nodes);
            now.byItem.put(k.item, seen);
            for (NetworkPattern.Stack in : k.pattern.slots()) {
                List<Seen> users = now.users.computeIfAbsent(in.key(), key -> new ArrayList<>());
                if (users.isEmpty() || users.get(users.size() - 1) != seen)
                    users.add(seen);
            }
            for (NetworkPattern.Stack out : k.pattern.outputs())
                now.makers.computeIfAbsent(out.key(), key -> new ArrayList<>()).add(seen);
        }
        return links = now;
    }

    /** By its encoded item; null when it is not on the network. */
    public @Nullable Seen pattern(Key item) {
        return links().byItem.get(item);
    }

    public Collection<Seen> patterns() {
        return links().byItem.values();
    }

    public List<Seen> making(Key what) {
        return links().makers.getOrDefault(what, List.of());
    }

    public List<Seen> using(Key what) {
        return links().users.getOrDefault(what, List.of());
    }

    /** All that some pattern makes. */
    public Set<Key> products() {
        return links().makers.keySet();
    }

    /** What {@link #write} wrote. */
    public @Nullable Key read(Data key) {
        return network.readKey(key);
    }

    // ── patterns and stock ──

    private void syncPatterns() {
        scan++;
        int seen = 0;
        List<Pattern> add = new ArrayList<>();
        List<Integer> remove = new ArrayList<>();
        Variants variants = new Variants();
        for (Network.Offer offered : network.patterns()) {
            Key item = offered.pattern().item();
            List<GraphNode> nodes = item == null ? List.of() : book.of(item);
            Network.Offer offer = nodes.isEmpty() ? offered
                    : new Network.Offer(offered.pattern(), NodeSettings.priority(nodes, offered.priority()), offered.inHub());
            Object source = offer.pattern().source();
            Known old = known.get(source);
            if (old != null && old.seen == scan)
                continue;
            seen++;
            if (old != null && old.priority == offer.priority() && old.inHub == offer.inHub() && old.nodes.equals(nodes)
                    && (old.variants == null || old.variants.equals(variants.of(offer, nodes)))) {
                old.seen = scan;
                continue;
            }
            Pattern made = null;
            NodeSettings settings = NodeSettings.of(offer.pattern(), nodes, network::readKey);
            try {
                made = reader.read(offer, settings, variants, nextPattern);
            } catch (RuntimeException e) {
                Twinstar.platform().warn("The twin-star engine skips a pattern it cannot read: " + source, e);
            }
            if (made != null) {
                nextPattern++;
                add.add(made);
            }
            if (old != null && old.id >= 0)
                remove.add(old.id);
            links = null;
            known.put(source, new Known(made == null ? -1 : made.id, offer, settings.machine(), nodes, nodes.isEmpty() ? null : variants.of(offer, nodes), scan));
        }
        if (seen < known.size())
            known.values().removeIf(old -> {
                if (old.seen == scan)
                    return false;
                links = null;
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

    /** What the network has of a thing with other data on it. The storage is read once, and only when some pattern asks. */
    private final class Variants implements Function<Key, List<Key>> {
        private @Nullable Map<String, List<Key>> stored;

        @Override
        public List<Key> apply(Key key) {
            if (stored == null) {
                stored = new HashMap<>();
                network.storage().forEach((k, n) -> {
                    if (k.kind() == Key.Kind.ITEM)
                        stored.computeIfAbsent(k.variety(), v -> new ArrayList<>()).add(k);
                });
            }
            return stored.getOrDefault(key.variety(), List.of()).stream().filter(k -> !k.equals(key)).distinct()
                    .sorted(Comparator.comparingInt(index::idOf)).toList();
        }

        /** For all of a pattern's materials that may have any; null when it has none, so that it need not be asked again. */
        @Nullable List<Key> of(Network.Offer offer, List<GraphNode> nodes) {
            NodeSettings settings = NodeSettings.of(offer.pattern(), nodes, network::readKey);
            if (settings.anyData().isEmpty() && settings.tools().isEmpty())
                return null;
            List<Key> out = new ArrayList<>();
            settings.anyData().stream().sorted(Comparator.comparingInt(index::idOf)).forEach(k -> out.addAll(apply(k)));
            settings.tools().forEach(k -> out.addAll(apply(k)));
            return out;
        }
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
        TheoryLayer.FlushStats done = theory.lastFlushStats();
        if (done != null && done != lastFlush && (done.rebuilt() || done.processed() > 0)) {
            lastFlush = done;
            lastFlushAt = System.currentTimeMillis();
        }
        published = snap;
        previous = stock;
        return snap;
    }

    /** Write straight into the snapshot. The index can grow during the first scan.
     * Duplicate entries sum exactly even when they exceed a long. */
    public StockSnapshot stock() {
        class Counts implements BiConsumer<Key, Long> {
            AmountArray amounts = new AmountArray(index.size());
            final BitSet endless = new BitSet();

            @Override
            public void accept(Key key, Long n) {
                int id = index.idOf(key);
                if (id >= amounts.size())
                    amounts = amounts.resized(Math.max(id + 1, Math.max(16, amounts.size() * 2)));
                if (n > 0)
                    amounts.add(id, store.exact(key, n));
                if (n > 0 && network.isEndless(key))
                    endless.set(id);
            }
        }
        Counts counts = new Counts();
        network.storage().forEach(counts);
        int size = index.size();
        AmountArray amounts = counts.amounts;
        return new StockSnapshot(amounts.size() == size ? amounts : amounts.resized(size), counts.endless);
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
        return plan(what, amount, bestEffort, Map.of(), Map.of());
    }

    /**
     * The same with the player's marks, for this order only.
     *
     * @param keep for {@link ItemMark#KEEP}, how much of the stock stays; one without an amount here is kept whole
     */
    public CompletableFuture<Planned> plan(Key what, Amount amount, boolean bestEffort, Map<Key, ItemMark> marks, Map<Key, BigInteger> keep) {
        long start = System.nanoTime();
        syncPatterns();
        int target = index.idOf(what);      // before the stock is read: that is as long as the index
        Overlay marked = new Overlay();
        Map<Integer, Amount> keepSome = new HashMap<>();
        Set<Integer> keepAll = new HashSet<>();
        marks.forEach((key, mark) -> {
            int id = index.idOf(key);
            switch (mark) {
                case AVOID -> marked.markReserved(id);
                case FREE -> marked.markFree(id);
                case AUTO -> marked.markAuto(id);
                case KEEP -> {
                    BigInteger n = keep.get(key);
                    if (n == null)
                        keepAll.add(id);
                    else if (n.signum() > 0)
                        keepSome.put(id, Amount.of(n));
                }
            }
        });
        OrderRules rules = rules();
        StockSnapshot all = stock();
        // prices follow the real stock; only this plan sees what is kept as gone
        StockSnapshot stock = all.withKept(keepSome, keepAll);
        Amount free = free();
        Set<String> machines = machineKinds();
        long submitted = System.nanoTime();
        CompletableFuture<Planned> task = new CompletableFuture<>();
        enqueue(() -> {
            if (task.isCancelled())
                return;
            try {
                long begun = System.nanoTime();
                Snapshot snapshot = refresh(all);
                long ready = System.nanoTime();
                OrderMode mode = bestEffort ? OrderMode.BEST_EFFORT : OrderMode.EXACT;
                OrderResult r = order(snapshot, stock, target, amount, mode, free, marked, rules, machines, false);
                if (rules.hasLastResort() && !(r instanceof OrderResult.Accepted a && a.plan().isComplete() && a.plan().amount.equals(amount)))
                    r = order(snapshot, stock, target, amount, mode, free, marked, rules, machines, true);
                if (task.isCancelled())
                    return;
                planStats.record(System.nanoTime() - ready, false, false);      // it has no limits here
                long[] stages = {submitted - start, begun - submitted, ready - begun, System.nanoTime() - ready};
                if (r instanceof OrderResult.Accepted accepted)
                    task.complete(Planned.prepare(what, amount, accepted.plan(), snapshot, index, true, start, stages));
                else if (r instanceof OrderResult.Rejected rejected)
                    task.complete(Planned.prepare(what, amount, rejected.plan(), snapshot, index, false, start, stages));
                else
                    throw new IllegalStateException("planning took too long");
            } catch (RuntimeException | Error e) {
                task.completeExceptionally(e);
                Twinstar.platform().warn("Planning " + amount + " x " + what + " failed", e);
            }
        });
        return task;
    }

    /** One plan under what the patterns' nodes say and with the machines there are. */
    private OrderResult order(Snapshot snapshot, StockSnapshot stock, int target, Amount amount, OrderMode mode, Amount free, Overlay marked, OrderRules rules,
                              Set<String> machines, boolean othersFail) {
        Overlay allowed = marked.copy();
        rules.apply(new OrderRules.Order(snapshot, stock, target, amount, othersFail), allowed);
        Overlay here = allowed.copy();
        boolean lacks = false;
        for (int p = 0; p < snapshot.patternCount(); p++) {
            Pattern pattern = snapshot.pattern(p);
            if (pattern == null || pattern.where != PatternLocation.HUB_MACHINE)
                continue;
            Key machine = index.key(pattern.machine);
            if (machine == null || !machines.contains(machine.variety())) {
                here.disabled.set(p);
                lacks = true;
            }
        }
        OrderResult r = Planner.order(snapshot, stock, target, amount, mode, free, here, Deadline.NONE);
        if (!lacks || !(r instanceof OrderResult.Accepted a) || a.plan().isComplete())
            return r;
        // it cannot be made: when a machine is all that is missing, that is what is said
        if (!(Planner.order(snapshot, stock, target, amount, mode, free, allowed.copy(), Deadline.NONE) instanceof OrderResult.Accepted with))
            return r;
        Map<Integer, Integer> missing = new LinkedHashMap<>();
        for (int p : with.plan().patternTimes.keys())
            if (here.disabled.get(p) && !allowed.disabled.get(p))
                missing.put(p, snapshot.pattern(p).machine);
        return missing.isEmpty() ? r : new OrderResult.Accepted(with.plan().withMissingMachines(missing));
    }

    /** What the nodes of the patterns say, to be asked about an order on the engine thread. */
    private OrderRules rules() {
        List<OrderRules.Rule> rules = new ArrayList<>();
        Map<GraphNode, Integer> items = new IdentityHashMap<>();
        for (Known k : known.values()) {
            if (k.id < 0 || k.nodes.isEmpty())
                continue;
            rules.add(new OrderRules.Rule(new int[]{k.id}, k.nodes));
            for (GraphNode root : k.nodes)
                root.any(n -> {
                    Key key = n.key("item", network::readKey);
                    if (key != null)
                        items.put(n, index.idOf(key));
                    return false;
                });
        }
        return new OrderRules(rules, book.records(), (n, name) -> items.getOrDefault(n, -1));
    }

    /** What an order's page says of a thing. {@code current}: nothing waits to be taken in. */
    public record OrderInfo(BigInteger stock, boolean endless, int routes, boolean current) {
    }

    public OrderInfo orderInfo(Key what) {
        Snapshot snap = published;
        int id = index.find(what);
        boolean endless = network.isEndless(what);
        return new OrderInfo(store.exact(what, amountOf(what)).bigValue(), endless, snap == null || id < 0 || id >= snap.itemCount() ? 0 : snap.producers(id).length, tail.isDone());
    }

    /** What the hub can still hold; null without a limit. */
    public @Nullable BigInteger freeExactly() {
        Amount free = free();
        return free == UNLIMITED ? null : free.bigValue();
    }

    /** Null without a limit. */
    public @Nullable BigInteger parallelExactly() {
        NetworkHost host = first();
        return host == null ? BigInteger.ZERO : host.parallelism();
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

    /** Who ordered it gets a notice. */
    private void tellDone(Job job) {
        Key made = index.key(job.plan.target);
        if (job.player == null || made == null)
            return;
        Amount amount = job.plan.amount;
        network.show(job.player, com.lumina.twinstar.client.beside.DoneNotices.say(network.writeKey(made),
                amount.isBig() ? BigAmountFormat.unitForm(amount.bigValue()) : amount.toString(), Math.max(0, TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - job.startNanos()))));
    }

    /** What the hub's own data takes, and how fast it works; null for a job that is not its own. */
    public com.lumina.twinstar.metrics.@Nullable HubReport report(@Nullable NetworkJob of) {
        Job job = of instanceof EngineJob made ? made.job() : of instanceof Replan retry && retry.running() != null ? retry.running().job() : null;
        return of != null && job == null ? null : hub.report(job, snapshot(), 0);
    }

    /** Where its hub stands; null when that is not known. */
    public com.lumina.bridge.@Nullable Place place() {
        NetworkHost host = first();
        return host == null ? null : host.place();
    }

    /** The last update that did something; null before the first. */
    public TheoryLayer.@Nullable FlushStats lastFlush() {
        return lastFlush;
    }

    public long secondsSinceFlush() {
        return (System.currentTimeMillis() - lastFlushAt) / 1000;
    }

    /** What the jobs wait for from machines. */
    public Map<Key, BigInteger> waiting() {
        Map<Key, BigInteger> out = new LinkedHashMap<>();
        for (Job job : hub.jobs())
            for (int item : job.outstanding().keys())
                if (index.key(item) != null && job.outstanding().get(item).signum() > 0)
                    out.merge(index.key(item), job.outstanding().get(item).bigValue(), BigInteger::add);
        return out;
    }

    /** Everything that was changed is taken in. */
    public boolean isUpToDate() {
        return tail.isDone();
    }

    /** What the theory layer is now. Never waits: how large a version is is worked out in the background the first time somebody asks. */
    public com.lumina.twinstar.theory.TheoryStatus theoryStatus() {
        Snapshot snap = published;
        if (snap == null)
            return com.lumina.twinstar.theory.TheoryStatus.NONE;
        int patterns = 0;
        for (int p = 0; p < snap.patternCount(); p++)
            if (snap.pattern(p) != null)
                patterns++;
        Snapshot.Memory memory = snap.memoryIfReady();
        if (memory != null)
            measured = memory;
        else if (measuring != snap.version()) {
            measuring = snap.version();
            ENGINE.execute(() -> {
                Snapshot.Memory now = snap.memory();
                trend.add(snap.itemCount() + (long) snap.patternCount(), now.total());
                measured = now;
            });
        }
        Snapshot.Memory m = memory != null ? memory : measured;
        TheoryLayer.FlushPerf perf = theory.perf();
        com.lumina.twinstar.metrics.PlanStats.Summary plans = planStats.summary();
        return new com.lumina.twinstar.theory.TheoryStatus(snap.version(), snap.itemCount(), patterns, snap.sccCount() + snap.minedLoopCount(), isUpToDate(),
                ((java.util.concurrent.ThreadPoolExecutor) ENGINE).getQueue().size(),
                new com.lumina.twinstar.metrics.TheoryReport(m != null, snap.itemCount(), patterns, snap.sccCount(), m == null ? 0 : m.patterns(), m == null ? 0 : m.items(), m == null ? 0 : m.bom(),
                        m == null ? 0 : m.other(), perf.flushes(), perf.rebuilds(), perf.lastNanos(), perf.lastRebuilt(), perf.lastRebuildNanos(), perf.incrMaxNanos(), perf.lastAlloc(),
                        plans.plans(), plans.lastNanos(), plans.maxNanos(), plans.softHits(), plans.hardHits(), trend.growthPermille()));
    }

    /** The places of the network that have patterns for it, each with its name's block. */
    public List<com.lumina.bridge.Place> patternPlaces(Key what) {
        java.util.Set<com.lumina.bridge.Place> out = new java.util.LinkedHashSet<>();
        for (Seen each : making(what))
            for (com.lumina.bridge.port.PatternSite site : network.sites().offering(each.pattern().source())) {
                com.lumina.bridge.Place at = network.place(site.host());
                if (at != null)
                    out.add(at);
            }
        return List.copyOf(out);
    }

    /** Told of each job that is done. */
    public void onDone(Consumer<Job> told) {
        this.told.add(told);
    }

    /** The thing a number in a plan or a job stands for. */
    public @Nullable Key key(int item) {
        return index.key(item);
    }

    private ExecutionEnv env() {
        NetworkHost host = first();
        BigInteger p = host == null ? BigInteger.ONE : host.parallelism();
        return new ExecutionEnv(index, store, network.power(), null, network.sites(), machines(), p == null ? null : Amount.of(p.max(BigInteger.ONE)),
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
