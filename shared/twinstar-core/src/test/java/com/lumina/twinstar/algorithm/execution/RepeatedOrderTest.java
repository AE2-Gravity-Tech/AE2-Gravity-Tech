package com.lumina.twinstar.algorithm.execution;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.NumberedKeys;
import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.AmountMap;
import com.lumina.twinstar.algorithm.model.ByteUnits;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.planning.Planner;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RepeatedOrderTest {
    private final KeyIndex index = new KeyIndex();
    private final Map<Key, Amount> stock = new HashMap<>();
    private final SaveCodec codec = new SaveCodec() {
        public Data writeKey(Key key) { return new Data().putString("name", key.id()); }
        public Key readKey(Data data) { return NumberedKeys.item(data.getString("name"), 0); }
        public Data writeSource(Object source) { return null; }
        public Object readSource(Data data) { return null; }
    };

    private ExecutionEnv env() {
        Stock store = new Stock() {
            public Amount insert(Key key, Amount n) {
                stock.merge(key, n, Amount::add);
                return n;
            }
            public Amount extract(Key key, Amount n) {
                Amount have = stock.getOrDefault(key, Amount.ZERO);
                Amount taken = n.min(have);
                stock.put(key, have.sub(taken));
                return taken;
            }
            public boolean isInfinite(Key key) { return false; }
        };
        return new ExecutionEnv(index, store, (amount, simulate) -> amount, null, p -> List.of(),
                List.of(), Amount.ONE, System.nanoTime(), 100_000_000L, null);
    }

    @Test
    void aRecipeInAnUnusedCycleMustNotReserveTheFeedForAnotherCycle() {
        runWithSharedFeed(false);
    }

    @Test
    void loadingAnOldJobReleasesOnlyTheUnplannedReservation() {
        runWithSharedFeed(true);
    }

    private void runWithSharedFeed(boolean loadOldSave) {
        // Reduced from seed 2452. One feed makes the seed, the other goes into the final recipe.
        int base = 1, product = 2, seed = 3, feed = 4;
        for (int i = 0; i <= feed; i++)
            index.idOf(NumberedKeys.item("item" + i, 0));
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(seed, 1).output(seed, 3));
        g.pattern(p -> p.input(product, 1).input(seed, 4).input(base, 4).output(feed, 1));
        g.pattern(p -> p.input(feed, 1).input(seed, 2).output(product, 2));
        g.pattern(p -> p.input(feed, 1).output(seed, 1));
        g.pattern(p -> p.input(feed, 2).output(base, 1));
        g.pattern(p -> p.input(seed, 3).output(feed, 1));
        var snap = g.stock(base, 4260).stock(product, 36).stock(feed, 4).flush();
        var plan = Planner.plan(snap, g.stockSnapshot(), product, Amount.ONE, new Overlay(), Deadline.NONE);
        assertTrue(plan.isComplete());
        assertEquals(Amount.of(2), plan.pulled.get(feed));
        int unused = snap.scc(product);
        assertNotEquals(-1, unused);
        assertFalse(plan.loopSeeds.containsKey(unused));
        stock.put(index.key(base), Amount.of(4260));
        stock.put(index.key(product), Amount.of(36));
        stock.put(index.key(feed), Amount.of(4));
        HubState hub = new HubState();
        Job job = hub.submit(plan, snap, env(), new HubState.Prepared(plan, snap));
        assertNotNull(job);
        if (loadOldSave) {
            AmountMap extra = new AmountMap();
            extra.add(feed, Amount.of(8));
            extra.add(product, Amount.ONE);
            if (job.sccSeeds.putIfAbsent(unused, extra) == null)
                extra.forEach(job.protectedSeeds::add);
            Data data = JobStore.save(hub, index, codec, System.nanoTime(), j -> new Data());
            hub = new HubState();
            job = JobStore.load(hub, data, index, codec, new AtomicInteger(10)::getAndIncrement,
                    ByteUnits.ITEMS, System.nanoTime(), warning -> fail(warning)).get(0).job();
        }
        assertEquals(Amount.ONE, job.protectedSeeds.get(seed));
        for (int i = 0; i < 10 && !job.isFinished(); i++)
            hub.hubTick(env());
        assertTrue(job.isFinished());
        assertEquals(Amount.of(2), stock.get(index.key(feed)));
        assertEquals(Amount.of(38), stock.get(index.key(product)));
        assertEquals(Amount.ONE, stock.get(index.key(seed)));
        assertEquals(Amount.ZERO, hub.used());
    }

    @Test
    void streamProductsButProtectTheCarrier() {
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(1, 1).output(2, 1));
        g.pattern(p -> p.input(2, 1).output(1, 1).output(3, 1));
        g.pattern(p -> p.input(3, 1).output(4, 1));
        g.pattern(p -> p.input(1, 1).output(5, 1));
        var contract = new com.lumina.twinstar.algorithm.planning.CycleContract(-2,
                new int[]{0, 1}, new Amount[]{Amount.ONE, Amount.ONE}, 0, 2, Amount.of(100));
        var orders = Map.of(-2, contract);
        OrderGates gates = new OrderGates(orders, g.flush(), new int[]{0, 1, 2, 3});
        assertEquals(Amount.ONE, gates.cap(orders, Map.of(-2, 0), Map.of(-2, Amount.ONE), 2, Amount.ONE));
        assertEquals(Amount.ZERO, gates.cap(orders, Map.of(-2, 0), Map.of(-2, Amount.ONE), 3, Amount.ONE));
    }

    @Test
    void resumeAfterSomeTasksFinishAndReleaseTheSeedOnlyAtTheEnd() {
        for (int i = 0; i <= 7; i++)
            index.idOf(NumberedKeys.item("item" + i, 0));
        stock.put(index.key(6), Amount.ONE);
        stock.put(index.key(7), Amount.of(34));
        TestGraphs graph = new TestGraphs();
        graph.pattern(p -> p.input(6, 1).input(7, 1).output(1, 4));
        for (int i = 1; i < 6; i++) {
            int from = i;
            graph.pattern(p -> p.input(from, 1).output(from + 1, 1));
        }
        var snap = graph.stock(6, 1).stock(7, 34).flush();
        var plan = Planner.plan(snap, graph.stockSnapshot(), 3, Amount.of(100), new Overlay(), Deadline.NONE);
        assertTrue(plan.isComplete());
        HubState hub = new HubState();
        Job job = hub.submit(plan, snap, env());
        assertNotNull(job);
        assertEquals(6, job.unfinishedTasks);
        assertEquals(1, job.targetConsumers);
        for (int i = 0; i < 1000 && job.unfinishedTasks == 6; i++) {
            assertTrue(job.delivered.isZero());
            hub.hubTick(env());
        }
        assertEquals(5, job.unfinishedTasks);
        assertEquals(0, job.targetConsumers);
        assertFalse(job.sccSeeds.isEmpty());

        Data data = JobStore.save(hub, index, codec, System.nanoTime(), j -> new Data());
        HubState restored = new HubState();
        Job copy = JobStore.load(restored, data, index, codec, new AtomicInteger(10)::getAndIncrement,
                ByteUnits.ITEMS, System.nanoTime(), warning -> fail(warning)).get(0).job();
        assertEquals(job.unfinishedTasks, copy.unfinishedTasks);
        assertEquals(job.targetConsumers, copy.targetConsumers);
        for (int i = 0; i < 1000 && !copy.isFinished(); i++) {
            assertFalse(copy.sccSeeds.isEmpty());
            restored.hubTick(env());
        }
        assertTrue(copy.isFinished());
        assertTrue(copy.sccSeeds.isEmpty());
        assertEquals(0, copy.unfinishedTasks);
        assertEquals(Amount.of(100), stock.get(index.key(3)));
        assertEquals(Amount.ZERO, stock.get(index.key(7)));
        assertEquals(Amount.ZERO, restored.used());
    }

    @Test
    void resumeInTheMiddleOfABatchAndCompleteTheTail() {
        run(31, 3, 14);
    }

    @Test
    void oldOrderWithoutRepeatFieldsStillLoads() {
        run(4, 2, 1);
    }

    private void run(int count, int seeds, int ticks) {
        for (int i = 0; i <= 4; i++)
            index.idOf(NumberedKeys.item("item" + i, 0));
        stock.put(index.key(1), Amount.of(seeds));
        stock.put(index.key(4), Amount.of(count));
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(1, 1).input(4, 1).output(2, 1));
        g.pattern(p -> p.input(2, 1).output(3, 1).output(1, 1));
        var snap = g.stock(1, seeds).stock(4, count).flush();
        var plan = Planner.plan(snap, g.stockSnapshot(), 3, Amount.of(count), new Overlay(), Deadline.NONE);
        assertTrue(plan.isComplete());
        HubState hub = new HubState();
        Job job = hub.submit(plan, snap, env());
        assertNotNull(job);
        for (int i = 0; i < ticks; i++)
            hub.hubTick(env());
        if (count == 31) {
            assertFalse(job.gates().roundsLeft.isEmpty());
            assertTrue(job.contractLeft.containsValue(Amount.ONE));
        }
        Data data = JobStore.save(hub, index, codec, System.nanoTime(), j -> new Data());
        HubState restored = new HubState();
        AtomicInteger ids = new AtomicInteger(10);
        var loaded = JobStore.load(restored, data, index, codec, ids::getAndIncrement, ByteUnits.ITEMS,
                System.nanoTime(), warning -> fail(warning));
        assertEquals(1, loaded.size());
        Job copy = loaded.get(0).job();
        assertEquals(job.gates().roundsLeft, copy.gates().roundsLeft);
        assertEquals(job.contractLeft, copy.contractLeft);
        for (int i = 0; i < count * 2 + 5 && !restored.jobs().isEmpty(); i++)
            restored.hubTick(env());
        assertTrue(restored.jobs().isEmpty());
        assertEquals(Amount.of(count), stock.get(index.key(3)));
        assertEquals(Amount.of(seeds), stock.get(index.key(1)));
        assertEquals(Amount.ZERO, stock.get(index.key(4)));
    }
}
