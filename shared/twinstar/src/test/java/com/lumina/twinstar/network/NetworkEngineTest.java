package com.lumina.twinstar.network;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.NamedKeys;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkJob;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.network.Refusal;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.PatternSites;
import com.lumina.bridge.port.Power;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.graph.GraphData;
import com.lumina.twinstar.graph.GraphNode;
import com.lumina.twinstar.graph.NodeKind;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A network of maps: a machine takes 2 ore for 3 ingots and gives nothing back by itself. */
class NetworkEngineTest {
    private static final Key ORE = NamedKeys.item("ore"), INGOT = NamedKeys.item("ingot"), PLATE = NamedKeys.item("plate"), MARK = NamedKeys.item("mark");

    private final Map<Key, Long> stored = new HashMap<>(Map.of(ORE, 10L));
    private long room = Long.MAX_VALUE;
    private long extraOre;
    private boolean refuseOnce;
    private final Net net = new Net();
    private final NetworkEngine engine = new NetworkEngine(net);

    private record Written(String name, Kind kind, List<Input> inputs, List<Stack> outputs) implements NetworkPattern {
        @Override
        public Object source() {
            return name;
        }

        @Override
        public Key item() {
            return NamedKeys.item("pattern of " + name);
        }
    }

    private static Written pattern(NetworkPattern.Kind kind, Key in, long n, Key out, long m) {
        return new Written(in + ">" + out, kind, List.of(new NetworkPattern.Input(List.of(new NetworkPattern.Stack(in, n)), null, 1)), List.of(new NetworkPattern.Stack(out, m)));
    }

    private final class Net implements Network {
        private final ArrayDeque<Map.Entry<UUID, Text>> notices = new ArrayDeque<>();

        public void tell(UUID player, Text message) { notices.add(Map.entry(player, message)); }

        private List<Offer> offers = List.of(new Offer(pattern(NetworkPattern.Kind.PROCESSING, ORE, 2, INGOT, 3), 0, false));

        public List<Offer> patterns() { return offers; }

        public PatternSites sites() {
            return p -> List.of(new PatternSite() {
                public int priority() { return 0; }
                public boolean isBusy() { return false; }
                public boolean isHub() { return offers.stream().anyMatch(o -> o.inHub() && o.pattern().source().equals(p)); }
                public boolean push(Object pattern, List<Map<Key, Long>> inputs) { return true; }
                public boolean equals(Object o) { return o != null && o.getClass() == getClass(); }
                public int hashCode() { return 1; }
            });
        }

        private final Contents storage = new Contents() {
            public void forEach(BiConsumer<Key, Long> each) {
                stored.forEach(each);
                if (extraOre != 0)
                    each.accept(ORE, extraOre);
            }

            public long insert(Key key, long amount, boolean simulate) {
                long n = Math.min(room, amount);
                room -= n;
                stored.merge(key, n, Long::sum);
                return n;
            }

            public long extract(Key key, long amount, boolean simulate) {
                if (!simulate && refuseOnce) {
                    refuseOnce = false;
                    return 0;
                }
                long n = Math.min(amount, stored.getOrDefault(key, 0L));
                if (!simulate)
                    stored.merge(key, -n, Long::sum);
                return n;
            }
        };

        public Contents storage() { return storage; }
        public Power power() { return (amount, simulate) -> amount; }
        public boolean isActive(NetworkHost host) { return true; }
        public boolean isMark(Key key) { return key.equals(MARK); }
        public Data writeKey(Key key) { return new Data().putString("id", key.id()); }
        public Key readKey(Data data) { return NamedKeys.item(data.getString("id")); }
        public Data writePattern(Object source) { return new Data().putString("name", (String) source); }
        public Object readPattern(Data data) { return data.getString("name"); }
    }

    private static final class Hub implements NetworkHost {
        Data parked, book, requests;
        public Data requests() { return requests; }
        public void requests(Data now) { requests = now; }
        BigInteger capacity;

        public BigInteger parallelism() { return null; }
        public BigInteger capacity() { return capacity; }
        public boolean isActive() { return true; }
        public void park(Data jobs) { parked = jobs; }
        public Data patternBook() { return book; }
        public void patternBook(Data now) { book = now; }

        public Data takeParked() {
            Data jobs = parked;
            parked = null;
            return jobs;
        }

        public void changed() { }
    }

    private Started order(Key what, long amount) throws Exception {
        return engine.start(engine.plan(what, Amount.of(amount), false).get(), null);
    }

    private void ticks(int n) {
        for (int i = 0; i < n; i++)
            engine.tick();
    }

    @Test
    void queuedPlansSeeTheirOwnPatternsAndInventory() throws Exception {
        engine.added(new Hub());
        for (int i = 0; i < 100; i++)
            stored.put(NamedKeys.item("other" + i), 1L);
        stored.put(ORE, 1L);
        extraOre = 1;
        var first = engine.order(INGOT, 3, false);
        extraOre = -1;
        var second = engine.order(INGOT, 3, false);
        stored.remove(ORE);
        var empty = engine.order(INGOT, 3, false);
        stored.put(ORE, Long.MAX_VALUE);
        extraOre = Long.MAX_VALUE;
        var large = engine.order(INGOT, 3, false);
        net.offers = List.of();
        var removed = engine.order(INGOT, 3, false);
        assertTrue(first.get().isComplete());
        assertEquals(Amount.ONE, second.get().plan().missing.total());
        assertEquals(Amount.of(2), empty.get().plan().missing.total());
        assertTrue(large.get().isComplete());
        assertTrue(!removed.get().isComplete());
    }

    @Test
    void cancellingOneJobKeepsTheOtherJobsReturns() throws Exception {
        engine.added(new Hub());
        var first = order(INGOT, 3).job();
        var second = order(INGOT, 3).job();
        assertNotNull(first);
        assertNotNull(second);
        for (int i = 0; i < 30 && engine.requested(INGOT) < 6; i++)
            engine.tick();
        assertEquals(6, engine.requested(INGOT));
        engine.cancel(first);
        assertEquals(3, engine.insert(INGOT, 6, false));
        ticks(2);
        assertTrue(engine.jobs().isEmpty());
        assertEquals(3, stored.get(INGOT));
    }

    @Test
    void withoutAHubNothingStarts() throws Exception {
        assertEquals(Refusal.NO_HUB, order(INGOT, 3).refusal());
    }

    @Test
    void moreThanTheBlackHoleHoldsIsRefused() throws Exception {
        Hub hub = new Hub();
        hub.capacity = BigInteger.ONE;
        engine.added(hub);
        assertEquals(Refusal.TOO_BIG, order(INGOT, 9).refusal());
        assertEquals(10, stored.get(ORE));
    }

    @Test
    void theFirstHubHasTheJobsAndASecondKeepsItsOwn() throws Exception {
        Hub first = new Hub(), second = new Hub();
        engine.added(first);
        assertNotNull(order(INGOT, 3).job());
        ticks(3);
        Data others = new Data().putString("jobs", "of another network");
        second.parked = others;
        engine.added(second);
        assertEquals(others, second.parked);
        assertNull(engine.jobsOf(second));
        assertNotNull(engine.jobsOf(first));
        engine.removed(second);
        assertEquals(1, engine.jobs().size());
        assertEquals(others, second.parked);
        // the first one leaves with its job, and brings it to another network
        engine.removed(first);
        assertTrue(engine.jobs().isEmpty());
        NetworkEngine next = new NetworkEngine(net);
        next.added(first);
        next.tick();
        assertEquals(1, next.jobs().size());
        assertEquals(3, next.insert(INGOT, 5, true));
        assertEquals(3, next.insert(INGOT, 5, false));
        next.tick();
        assertTrue(next.jobs().isEmpty());
        assertEquals(3, stored.get(INGOT));
        assertEquals(8, stored.get(ORE));
    }

    @Test
    void aBrokenHubGivesBackWhatItsJobsHold() throws Exception {
        Hub hub = new Hub();
        engine.added(hub);
        assertNotNull(order(INGOT, 6).job());       // 4 ore, not sent to the machine yet
        assertEquals(6, stored.get(ORE));
        room = 1;
        Map<Key, Long> rest = new HashMap<>();
        engine.broken(hub, rest::put);
        assertEquals(7, stored.get(ORE));
        assertEquals(Map.of(ORE, 3L), rest);
        assertTrue(engine.jobs().isEmpty());
    }

    @Test
    void aHubMakesOnlyRecipesOfTheGame() throws Exception {
        net.offers = List.of(new Network.Offer(pattern(NetworkPattern.Kind.PROCESSING, ORE, 1, INGOT, 64), 0, true),
                new Network.Offer(pattern(NetworkPattern.Kind.RECIPE, ORE, 1, PLATE, 2), 0, true));
        engine.added(new Hub());
        assertEquals(Refusal.INCOMPLETE, order(INGOT, 1).refusal());
        assertNotNull(order(PLATE, 4).job());
        // the engine paces itself by the clock, not by ticks
        for (int i = 0; i < 100 && !engine.jobs().isEmpty(); i++) {
            engine.tick();
            Thread.sleep(20);
        }
        assertEquals(4, stored.get(PLATE));
        assertEquals(8, stored.get(ORE));
    }

    @Test
    void anOrderAndItsJobAsScreensShowThem() throws Exception {
        engine.added(new Hub());
        Planned plan = engine.order(INGOT, 6, false).get();
        Map<Key, Long> used = new HashMap<>(), made = new HashMap<>(), missing = new HashMap<>();
        plan.used(used::put);
        plan.made(made::put);
        plan.missing(missing::put);
        assertEquals(Map.of(ORE, 4L), used);
        assertEquals(Map.of(INGOT, 6L), made);
        assertEquals(Map.of(), missing);
        assertEquals(Map.of("ITEM:ore>ITEM:ingot", 2L), plan.runs());
        NetworkJob job = engine.submit(plan, null, false).job();
        assertEquals(List.of(job), engine.jobs());
        assertEquals(6, job.total());
        assertEquals(6, job.left());
        for (int i = 0; i < 100 && engine.requested(INGOT) < 6; i++) {
            engine.tick();
            Thread.sleep(20);
        }
        engine.insert(INGOT, 4, false);
        engine.tick();
        assertEquals(2, job.left());
        Map<Key, List<Long>> lines = new HashMap<>();
        job.status((key, stored, active, pending) -> lines.put(key, List.of(active, pending)));
        assertEquals(List.of(2L, 0L), lines.get(INGOT));
        job.cancel();
        assertTrue(engine.jobs().isEmpty());

        // more than there is material for: refused, unless it may wait
        Planned large = engine.order(INGOT, 60, false).get();
        large.missing(missing::put);
        assertEquals(Map.of(ORE, 34L), missing);
        assertEquals(Refusal.INCOMPLETE, engine.submit(large, null, false).refusal());
        assertNotNull(engine.submit(large, null, true).job());
    }

    /** What a pattern's nodes say of an order, and that they stay with the hub. */
    @Test
    void nodesLimitAnOrderAndGoWithTheHub() throws Exception {
        Written made = pattern(NetworkPattern.Kind.PROCESSING, ORE, 2, INGOT, 3);
        Hub hub = new Hub();
        engine.added(hub);
        assertTrue(engine.order(INGOT, 6, false).get().isComplete());
        engine.patternBook().set(made.item(), List.of(GraphNode.of(NodeKind.MAX_RUNS).with("n", 1)));
        assertFalse(engine.order(INGOT, 6, false).get().isComplete());
        assertTrue(engine.order(INGOT, 3, false).get().isComplete());
        // only when 20 ore are there: 10 are
        GraphNode enough = GraphNode.of(NodeKind.COMPARE).with("item", engine.write(ORE)).with("n", 20);
        engine.patternBook().set(made.item(), List.of(enough));
        assertFalse(engine.order(INGOT, 3, false).get().isComplete());
        engine.patternBook().set(made.item(), List.of(enough.with("skip", true)));
        assertTrue(engine.order(INGOT, 3, false).get().isComplete());

        engine.removed(hub);
        assertTrue(engine.patternBook().isEmpty());
        NetworkEngine next = new NetworkEngine(net);
        next.added(hub);
        assertEquals(1, next.patternBook().of(made.item()).size());
        assertTrue(next.patternBook().of(made.item()).get(0).values().getBoolean("skip"));
    }

    @Test
    void recordsCountTheRunsOfAJobThatIsDone() throws Exception {
        engine.added(new Hub());
        engine.patternBook().set(pattern(NetworkPattern.Kind.PROCESSING, ORE, 2, INGOT, 3).item(),
                List.of(GraphNode.of(NodeKind.RECORD).with("name", "ingots").with("n", 5)));
        assertNotNull(order(INGOT, 6).job());
        for (int i = 0; i < 100 && engine.requested(INGOT) < 6; i++) {
            engine.tick();
            Thread.sleep(20);
        }
        engine.insert(INGOT, 6, false);
        ticks(2);
        assertTrue(engine.jobs().isEmpty());
        assertEquals(10, engine.patternBook().record("ingots"));
    }

    /** A pattern in the hub for a machine nobody linked: the plan says that it is the machine. */
    @Test
    void aMissingMachineIsNamed() throws Exception {
        Written made = pattern(NetworkPattern.Kind.PROCESSING, ORE, 1, INGOT, 1);
        net.offers = List.of(new Network.Offer(made, 0, true));
        engine.added(new Hub());
        assertFalse(engine.order(INGOT, 1, false).get().isComplete());
        engine.patternBook().set(made.item(), List.of(GraphNode.of(NodeKind.MACHINE).with("item", engine.write(PLATE))));
        Planned plan = engine.order(INGOT, 1, false).get();
        assertFalse(plan.isComplete());
        assertEquals(List.of(PLATE), plan.plan().missingMachines.values().stream().map(engine::key).toList());
    }

    /** The graph's desk: what it answers comes through as data. */
    @Test
    void theGraphShowsAPatternWithItsNeighbours() {
        Written smelt = pattern(NetworkPattern.Kind.PROCESSING, ORE, 2, INGOT, 3), press = pattern(NetworkPattern.Kind.PROCESSING, INGOT, 1, PLATE, 1);
        net.offers = List.of(new Network.Offer(smelt, 0, false), new Network.Offer(press, 0, true));
        engine.added(new Hub());
        List<GraphData.Answer> said = new java.util.ArrayList<>();
        java.util.concurrent.atomic.AtomicInteger back = new java.util.concurrent.atomic.AtomicInteger();
        GraphDesk desk = new GraphDesk(() -> engine, player -> back.incrementAndGet());
        desk.opened(null, data -> said.add(GraphData.Answer.read(data, engine::read)));
        assertEquals(java.util.Set.of(INGOT, PLATE), java.util.Set.copyOf(said.get(0).products()));
        desk.told(GraphData.list(7, List.of(PLATE)).save(engine::write));
        assertEquals(7, said.get(1).listed().number());
        assertEquals(List.of(press.item()), said.get(1).listed().cards().stream().map(GraphData.Card::definition).toList());
        assertTrue(said.get(1).listed().cards().get(0).inHub());
        GraphNode limit = GraphNode.of(NodeKind.MAX_RUNS).with("n", 4);
        desk.told(GraphData.show(press.item(), List.of(limit), 0).save(engine::write));
        GraphData.View view = said.get(2).view();
        assertEquals(List.of(smelt.item()), view.before().stream().map(GraphData.Card::definition).toList());
        assertTrue(view.after().isEmpty());
        assertEquals(4, view.attached().get(0).amount("n"));
        assertEquals(1, view.centre().nodes());
        assertEquals(List.of(new NetworkPattern.Stack(INGOT, 1)), view.centre().inputs());
        assertEquals(1, engine.patternBook().of(press.item()).size());
        desk.told(GraphData.back().save(engine::write));
        assertEquals(1, back.get());
    }

    private final ArrayDeque<Runnable> work = new ArrayDeque<>();

    private void drain() {
        while (!work.isEmpty())
            work.removeFirst().run();
    }

    private Planned prepare(NetworkEngine network, Hub host) throws Exception {
        network.added(host);
        var order = network.order(INGOT, 6, false);
        drain();
        assertTrue(order.isDone());
        return order.get();
    }

    private NetworkJob queueRetry(NetworkEngine network, Planned plan) {
        return queueRetry(network, plan, null);
    }

    private NetworkJob queueRetry(NetworkEngine network, Planned plan, UUID buyer) {
        refuseOnce = true;
        var submitted = network.submit(plan, buyer, false);
        assertNull(submitted.refusal());
        assertNotNull(submitted.job());
        assertFalse(refuseOnce);
        if (buyer != null)
            assertEquals(Map.entry(buyer, Text.of("message.twinstar.replan.pending", plan.what())), net.notices.poll());
        return submitted.job();
    }

    @Test
    void previewIsDetachedAndReusingItCreatesIndependentJobs() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        network.added(new Hub());
        var preview = network.order(INGOT, 3, false);
        drain();
        Planned plan = preview.get();
        assertNotNull(plan.prepared());
        assertTrue(network.jobs().isEmpty());
        assertEquals(10, stored.get(ORE));
        var first = network.start(plan, null).job();
        var second = network.start(plan, null).job();
        assertEquals(1, first.id);
        assertEquals(2, second.id);
        assertEquals(6, stored.get(ORE));
        NetworkJob a = network.jobs().get(0);
        NetworkJob b = network.jobs().get(1);
        a.setSuspended(true);
        for (int i = 0; i < 10 && network.requested(INGOT) == 0; i++)
            network.tick();
        assertEquals(3, network.requested(INGOT));
        assertEquals(3, network.insert(INGOT, 3, false));
        network.tick();
        assertTrue(b.isFinished());
        assertFalse(a.isFinished());
        a.setSuspended(false);
        for (int i = 0; i < 10 && network.requested(INGOT) == 0; i++)
            network.tick();
        assertEquals(3, network.requested(INGOT));
        assertEquals(3, network.insert(INGOT, 3, false));
        network.tick();
        assertTrue(a.isFinished());
        assertEquals(6, stored.get(INGOT));
    }

    @Test
    void forcedPreviewUsesOnlyStockActuallyTaken() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        Planned plan = prepare(network, new Hub());
        stored.put(ORE, 1L);
        assertNotNull(network.startForced(plan, null).job());
        network.tick();
        assertEquals(0, network.requested(INGOT));
        assertEquals(0, stored.get(ORE));
        network.jobs().get(0).cancel();
        assertEquals(1, stored.get(ORE));
    }

    @Test
    void missingStockAfterConfirmationTellsOnlyTheBuyerOnce() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        Planned plan = prepare(network, new Hub());
        UUID buyer = UUID.randomUUID();
        stored.put(ORE, 1L);
        NetworkJob pending = network.submit(plan, buyer, false).job();
        assertNotNull(pending);
        assertEquals(Map.entry(buyer, Text.of("message.twinstar.replan.pending", INGOT)), net.notices.poll());
        drain();
        assertTrue(net.notices.isEmpty());
        network.tick();
        network.tick();
        assertEquals(Map.entry(buyer, Text.of("message.twinstar.replan.missing", INGOT, ORE, "3")), net.notices.poll());
        assertTrue(net.notices.isEmpty());
        assertTrue(pending.isFinished());
        assertTrue(network.jobs().isEmpty());
        assertEquals(1, stored.get(ORE));
    }

    @Test
    void aLateWorkerCannotStartAnOrderAfterItsTimeoutNotice() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        UUID buyer = UUID.randomUUID();
        NetworkJob pending = queueRetry(network, prepare(network, new Hub()), buyer);
        Thread.sleep(2100);
        network.tick();
        assertTrue(pending.isFinished());
        assertEquals(Map.entry(buyer, Text.of("message.twinstar.replan.timeout", INGOT)), net.notices.poll());
        drain();
        network.tick();
        assertTrue(net.notices.isEmpty());
        assertTrue(network.jobs().isEmpty());
        assertEquals(10, stored.get(ORE));
    }

    @Test
    void stalledWorkerDoesNotBlockTicksAndOnlyTheServerClaimsStock() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        Planned plan = prepare(network, new Hub());
        NetworkJob pending = queueRetry(network, plan);
        assertFalse(work.isEmpty());
        for (int i = 0; i < 4; i++)
            network.tick();
        assertEquals(List.of(pending), network.jobs());
        assertEquals(0, pending.held());
        assertEquals(6, pending.left());
        assertEquals(0, network.requested(INGOT));
        pending.setSuspended(true);
        drain();
        assertEquals(10, stored.get(ORE));
        network.tick();
        assertSame(pending, network.jobs().get(0));
        assertEquals(6, pending.total());
        assertEquals(6, stored.get(ORE));
        assertEquals(0, network.requested(INGOT));
        pending.setSuspended(false);
        network.tick();
        assertEquals(6, network.requested(INGOT));
        assertEquals(6, network.insert(INGOT, 6, false));
        network.tick();
        assertTrue(pending.isFinished());
        assertTrue(network.jobs().isEmpty());
        assertEquals(6, stored.get(INGOT));
        assertEquals(6, stored.get(ORE));
    }

    @Test
    void twoRetriesDoNotClaimTheSameStockOrChangeTheirHandles() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        stored.put(ORE, 4L);
        Planned plan = prepare(network, new Hub());
        NetworkJob first = queueRetry(network, plan);
        NetworkJob second = queueRetry(network, plan);
        drain();
        network.tick();
        assertEquals(0, stored.get(ORE));
        assertEquals(List.of(first, second), network.jobs());
        network.tick();
        assertTrue(second.isFinished());
        assertEquals(List.of(first), network.jobs());
        assertEquals(6, network.requested(INGOT));
        first.cancel();
        assertTrue(network.jobs().isEmpty());
    }

    @Test
    void cancelledOrBrokenRetryNeverClaimsStock() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        Hub host = new Hub();
        Planned plan = prepare(network, host);
        NetworkJob cancelled = queueRetry(network, plan, UUID.randomUUID());
        cancelled.cancel();
        NetworkJob broken = queueRetry(network, plan);
        drain();
        network.broken(host, (key, n) -> { throw new AssertionError(key); });
        network.tick();
        assertTrue(cancelled.isFinished());
        assertTrue(broken.isFinished());
        assertTrue(net.notices.isEmpty());
        assertTrue(network.jobs().isEmpty());
        assertEquals(10, stored.get(ORE));
    }

    @Test
    void resumePendingOrderOnAnotherNetworkOnlyOnce() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        Hub host = new Hub();
        UUID buyer = UUID.randomUUID();
        NetworkJob original = queueRetry(network, prepare(network, host), buyer);
        network.removed(host);
        assertTrue(original.isFinished());
        NetworkEngine next = new NetworkEngine(net, work::add);
        next.added(host);
        next.tick();
        assertEquals(1, next.jobs().size());
        drain();
        network.tick();
        next.tick();
        assertEquals(6, stored.get(ORE));
        assertEquals(6, next.requested(INGOT));
        assertEquals(0, network.requested(INGOT));
        assertEquals(Map.entry(buyer, Text.of("message.twinstar.replan.started", INGOT)), net.notices.poll());
        assertTrue(net.notices.isEmpty());
    }

    @Test
    void aRetryRechecksCapacityAndNeverRetriesTwice() throws Exception {
        NetworkEngine network = new NetworkEngine(net, work::add);
        Hub host = new Hub();
        Planned plan = prepare(network, host);
        UUID buyer = UUID.randomUUID();
        NetworkJob tooBig = queueRetry(network, plan, buyer);
        drain();
        host.capacity = BigInteger.ZERO;
        network.tick();
        assertTrue(tooBig.isFinished());
        assertEquals(Map.entry(buyer, Text.of("message.twinstar.replan.capacity", INGOT)), net.notices.poll());
        host.capacity = null;
        NetworkJob stale = queueRetry(network, plan, buyer);
        drain();
        stored.put(ORE, 1L);
        network.tick();
        assertTrue(stale.isFinished());
        assertEquals(Map.entry(buyer, Text.of("message.twinstar.replan.changed", INGOT)), net.notices.poll());
        assertTrue(net.notices.isEmpty());
        assertTrue(network.jobs().isEmpty());
        assertEquals(1, stored.get(ORE));
        assertEquals(0, network.requested(INGOT));
    }

    /** Ticks until it is so. */
    private void until(java.util.function.BooleanSupplier so) throws InterruptedException {
        for (int i = 0; i < 2000 && !so.getAsBoolean(); i++) {
            engine.tick();
            Thread.sleep(1);
        }
        assertTrue(so.getAsBoolean());
    }

    @Test
    void whatIsToBeInStockIsOrderedBatchByBatch() throws Exception {
        Hub hub = new Hub();
        engine.added(hub);
        StockRequests requests = engine.requests();
        requests.set(INGOT, 9, 3, true);
        StockRequests.Request ingots = requests.all().get(0);
        until(() -> engine.jobs().size() == 1);
        assertEquals(3, engine.jobs().get(0).amount(), "a batch at once");
        assertEquals(Restock.State.WORKING, ingots.state());
        for (int i = 0; i < 50; i++)
            engine.tick();
        assertEquals(1, engine.jobs().size(), "never twice at a time");
        assertEquals(3, engine.insert(INGOT, 3, false));
        stored.merge(INGOT, 0L, Long::sum);
        until(() -> stored.getOrDefault(INGOT, 0L) == 3 && engine.jobs().size() == 1);     // the next batch
        engine.insert(INGOT, 3, false);
        until(() -> stored.get(INGOT) == 6 && engine.jobs().size() == 1);
        engine.insert(INGOT, 3, false);
        until(() -> stored.get(INGOT) == 9 && engine.jobs().isEmpty());
        for (int i = 0; i < 50; i++)
            engine.tick();
        assertTrue(engine.jobs().isEmpty(), "there is enough");
        assertEquals(Restock.State.IDLE, ingots.state());
        assertEquals(1, hub.requests.getList("requests").size(), "kept with the hub");
    }

    @Test
    void whatCannotBeMadeIsTriedAgainLater() throws Exception {
        engine.added(new Hub());
        engine.requests().set(PLATE, 5, 0, true);
        until(() -> engine.requests().all().get(0).state() == Restock.State.WAITING);
        engine.requests().set(PLATE, 5, 0, false);
        until(() -> engine.requests().all().get(0).state() == Restock.State.IDLE);
    }

    @Test
    void aRequestKnowsItsJobAfterTheWorldWasLoaded() throws Exception {
        Hub hub = new Hub();
        engine.added(hub);
        engine.requests().set(INGOT, 3, 0, true);
        until(() -> engine.jobs().size() == 1);
        engine.removed(hub);
        engine.added(hub);
        assertEquals(1, engine.requests().all().size());
        until(() -> !engine.jobs().isEmpty() && engine.requests().all().get(0).state() == Restock.State.WORKING);
        for (int i = 0; i < 50; i++)
            engine.tick();
        assertEquals(1, engine.jobs().size(), "it is not ordered again");
    }

    @Test
    void aMarkIsMadeWhenTheMaterialsAreInTheMachine() throws Exception {
        engine.added(new Hub());
        net.offers = List.of(new Network.Offer(pattern(NetworkPattern.Kind.PROCESSING, ORE, 2, MARK, 1), 0, false));
        assertNotNull(order(MARK, 3).job());
        until(() -> engine.jobs().isEmpty());
        assertEquals(4, stored.get(ORE), "the ore went into the machine");
        assertEquals(0, stored.getOrDefault(MARK, 0L), "and no mark into the network");
        net.offers = List.of(new Network.Offer(pattern(NetworkPattern.Kind.PROCESSING, MARK, 1, PLATE, 1), 0, false));
        engine.requests().set(MARK, 5, 0, true);
        assertTrue(engine.requests().all().isEmpty(), "nor to be kept in stock");
        assertFalse(engine.plan(PLATE, Amount.of(1), false).get().isComplete(), "a mark is no material");
    }
}
