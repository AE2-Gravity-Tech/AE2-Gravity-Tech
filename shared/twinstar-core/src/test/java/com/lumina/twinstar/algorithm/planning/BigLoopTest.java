package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.cache.Scc;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.OrderMode;
import com.lumina.twinstar.algorithm.model.Overlay;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A loop of more than a hundred items: counted and ordered the same way as a small one
 * (a modpack with a loop of 560 items never finished building).
 */
@Timeout(60)
class BigLoopTest {
    /** item i → item i+1, the last back to item 1; item 1 also takes an ore, so the ring makes more than it eats */
    private static TestGraphs ring(int size) {
        return BigLoopRun.ring(size, false);
    }

    @ParameterizedTest
    @ValueSource(ints = {120, 560, 1000, 5000})
    void externalRingDeliversAndReleasesEverything(int size) {
        BigLoopRun.Result r = new BigLoopRun(size).run();
        // Three complete laps (1, 4, 16 growth runs), then 13 growth runs and half a lap.
        assertEquals(3 * size + size / 2, r.pushes());
        assertTrue(r.ticks() >= r.pushes() + 1);
        System.out.printf("size=%d ticks=%d pushes=%d graph=%.2f plan=%.2f submit=%.2f execute=%.2f ms"
                        + " insert=%.2f maxTick=%.2f ms submitBytes=%d executeBytes=%d%n",
                size, r.ticks(), r.pushes(), r.graphNs() / 1e6, r.planNs() / 1e6, r.submitNs() / 1e6, r.executeNs() / 1e6,
                r.insertNs() / 1e6, r.maxTickNs() / 1e6, r.submitBytes(), r.executeBytes());
    }

    @ParameterizedTest
    @ValueSource(ints = {120, 560, 1000, 5000})
    void aBigGrowingLoopIsPlanned(int size) {
        long before = System.nanoTime();
        TestGraphs g = ring(size).stock(size + 1, 1_000_000).stock(size, 1);
        long added = System.nanoTime();
        Snapshot s = g.flush();
        long built = System.nanoTime();
        assertEquals(1, s.sccCount());
        assertEquals(size, s.sccAt(0).memberCount());

        OrderResult r = Planner.order(s, g.stockSnapshot(), size / 2, Amount.of(100), OrderMode.EXACT,
                Amount.of(BigInteger.ONE.shiftLeft(64)), new Overlay(), Deadline.startingNow());
        System.out.printf("size=%d add=%.2f flush=%.2f order=%.2f ms%n", size,
                (added - before) / 1e6, (built - added) / 1e6, (System.nanoTime() - built) / 1e6);
        Plan p = assertInstanceOf(OrderResult.Accepted.class, r).plan();
        assertTrue(p.isComplete(), p.toString());
        // 100 of a member: ceil(100 / (4 − 1)) = 34 rounds of the ring cover them and what goes round
        assertEquals(Amount.of(34), p.patternTimes.get(0));
    }

    @ParameterizedTest
    @ValueSource(ints = {120, 560, 1000, 5000})
    void theLoopGetsAnOrderThatNeverLacksAnything(int size) {
        TestGraphs g = ring(size).stock(size + 1, 1_000_000).stock(size, 1);
        Snapshot s = g.flush();
        Plan p = Planner.plan(s, g.stockSnapshot(), size / 2, Amount.of(100), new Overlay(), Deadline.NONE);
        assertTrue(p.isComplete(), p.toString());
        CycleContract order = p.contracts.size() == 1 ? p.contracts.values().iterator().next() : null;
        assertTrue(order != null, "no order for the loop");
        java.util.Map<Integer, BigInteger> held = new java.util.HashMap<>();
        p.pulled.forEach((item, a) -> held.put(item, a.bigValue()));
        java.util.Map<Integer, BigInteger> ran = new java.util.HashMap<>();
        for (int step = 0; step < order.patterns().length; step++) {
            var pat = s.pattern(order.patterns()[step]);
            BigInteger n = order.batches()[step].bigValue();
            for (int slot = 0; slot < pat.inputCount(); slot++) {
                BigInteger left = held.merge(pat.inputItem(slot), pat.inputAmount(slot).bigValue().multiply(n).negate(), BigInteger::add);
                assertTrue(left.signum() >= 0, "step " + step + " lacks item " + pat.inputItem(slot));
            }
            for (int o = 0; o < pat.outputCount(); o++)
                held.merge(pat.outputItem(o), pat.outputAmount(o).bigValue().multiply(n), BigInteger::add);
            ran.merge(order.patterns()[step], n, BigInteger::add);
        }
        p.patternTimes.forEach((id, a) -> assertEquals(a.bigValue(), ran.get(id), "runs of " + id));
    }

    @Test
    void growingTheIndexOneItemAtATimePreservesTheRing() {
        int size = 5000;
        TestGraphs g = new TestGraphs();
        for (int i = 1; i < size; i++) {
            int from = i;
            g.pattern(p -> p.input(from, 1).output(from + 1, 1));
        }
        Snapshot open = g.theory.flush();
        assertEquals(size + 1, open.itemCount());
        assertEquals(size - 1, open.patternCount());
        assertEquals(0, open.sccCount());
        g.pattern(p -> p.input(size, 1).input(size + 1, 1).output(1, 4));
        Snapshot closed = g.stock(size + 1, 1_000_000).stock(size, 1).flush();
        assertEquals(size + 2, closed.itemCount());
        assertEquals(size, closed.patternCount());
        assertEquals(size, closed.sccAt(0).memberCount());
        assertEquals(0, open.sccCount());
        assertEquals(0, open.producers(1).length);
        Plan rotated = Planner.plan(closed, g.stockSnapshot(), size / 2, Amount.of(100), new Overlay(), Deadline.NONE);
        TestGraphs plain = ring(size).stock(size + 1, 1_000_000).stock(size, 1);
        Plan original = Planner.plan(plain.flush(), plain.stockSnapshot(), size / 2, Amount.of(100), new Overlay(), Deadline.NONE);
        assertTrue(rotated.isComplete() && original.isComplete());
        for (int i = 0; i < size; i++)
            assertEquals(original.patternTimes.get((i + 1) % size), rotated.patternTimes.get(i));
    }

    @Test
    void nearlyAWholeLapCanComeFromStockWithoutClosingTheLoop() {
        int size = 5000;
        TestGraphs g = ring(size).stock(size, 1).stock(size + 1, 1);
        Snapshot s = g.flush();
        Plan plan = Planner.plan(s, g.stockSnapshot(), size - 1, Amount.of(3), new Overlay(), Deadline.NONE);
        assertTrue(plan.isComplete(), plan.toString());
        assertEquals(Amount.ONE, plan.pulled.get(size));
        assertEquals(Amount.ONE, plan.pulled.get(size + 1));
        assertEquals(Amount.ONE, plan.patternTimes.get(0));
        assertEquals(Amount.of(3), plan.patternTimes.get(size - 2));
        assertEquals(Amount.ZERO, plan.patternTimes.get(size - 1));
    }

    @Test
    void oneLapStartsAfterAnySeedAndRequiresAllFeed() {
        Snapshot s = ring(7).flush();
        LoopSearch search = new LoopSearch(s, new int[]{0, 1, 2, 3, 4, 5, 6}, i -> i - 1, 8);
        Amount[] runs = new Amount[7];
        java.util.Arrays.fill(runs, Amount.ONE);
        for (int seed = 1; seed <= 7; seed++) {
            Amount[] stock = LoopSearch.zeros(8);
            stock[seed - 1] = Amount.ONE;
            assertNull(search.find(runs, stock, Deadline.NONE));
            stock[7] = Amount.ONE;
            var order = search.find(runs, stock, Deadline.NONE);
            assertNotNull(order);
            assertEquals(7, order.size());
            for (int i = 0; i < 7; i++) {
                assertEquals((seed + i) % 7, order.get(i).j());
                assertEquals(Amount.ONE, order.get(i).batch());
            }
            stock[seed % 7] = Amount.ONE;
            assertNotNull(search.find(runs, stock, Deadline.NONE));
        }
    }

    @Test
    void repeatedEdgesKeepFirstUseAndHoldersPrecedeConsumers() {
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(9, 1).output(1, 1).output(2, 1));
        g.pattern(p -> p.catalyst(1, 1).input(2, 1).output(3, 1));
        g.pattern(p -> p.input(4, Amount.ONE, InputKind.CONSUME, 0, new int[]{1}).output(5, 1));
        g.pattern(p -> p.container(1, 1).output(6, 1));
        int[][] edges = LoopGroups.takers(g.flush(), new int[]{0, 1, 2, 3});
        assertArrayEquals(new int[]{1, 2, 3}, edges[0]);
        assertArrayEquals(new int[]{2}, edges[1]);
        assertArrayEquals(new int[]{2}, edges[3]);
    }

    @Test
    void rotatedSeedAndSeveralDemands() {
        TestGraphs g = ring(7).stock(8, 100);
        Snapshot empty = g.flush();
        assertTrue(!Planner.plan(empty, g.stockSnapshot(), 3, Amount.of(100), new Overlay(), Deadline.NONE).isComplete());
        Snapshot s = g.stock(5, 1).flush();
        assertTrue(Planner.plan(s, g.stockSnapshot(), 3, Amount.of(100), new Overlay(), Deadline.NONE).isComplete());
        Scc sc = s.sccAt(0);
        assertTrue(sc.hasTransferRows());
        for (int i = 1; i <= 7; i++) {
            assertEquals(s.logRawPrice(8) - Math.log10(3), s.logCost(i), 1e-10);
            assertEquals(8, s.bomItems(i)[0]);
            assertEquals(-Math.log10(3), s.bomLog(i)[0], 1e-10);
        }
        Amount[] demand = new Amount[7];
        java.util.Arrays.fill(demand, Amount.ZERO);
        demand[sc.memberIndex(1)] = Amount.of(2);
        demand[sc.memberIndex(3)] = Amount.of(5);
        demand[sc.memberIndex(7)] = Amount.of(4);
        Amount[] runs = CycleSolver.runs(sc, demand);
        long[] expected = {4, 13, 13, 8, 8, 8, 8};
        for (int j = 0; j < runs.length; j++)
            assertEquals(Amount.of(expected[sc.pattern(j)]), runs[j]);
    }

    @Test
    void secondGrowthPointUsesTheGeneralSolver() {
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(2, 1).output(3, 1));
        g.pattern(p -> p.input(3, 1).output(1, 4));
        g.pattern(p -> p.input(1, 1).output(2, 2));
        Snapshot s = g.stock(1, 1).flush();
        assertTrue(s.sccAt(0).hasTransferRows());
        assertTrue(Planner.plan(s, g.stockSnapshot(), 3, Amount.of(100), new Overlay(), Deadline.NONE).isComplete());
    }

    @Test
    void aTemplateGivenBackIsThereBeforeTheRunThatUsesIt() {
        TestGraphs g = new TestGraphs();
        int template = 1;
        // template (given back) + ore → one more of it: the run needs one in hand already
        g.pattern(b -> b.input(template, Amount.ONE, com.lumina.twinstar.algorithm.model.InputKind.CONTAINER, 0, new int[0]).input(2, 1).output(template, 1));
        Snapshot s = g.stock(2, 10).flush();
        LoopSearch order = new LoopSearch(s, new int[]{0}, item -> item == template ? 0 : -1, 1);
        Amount[] runs = {Amount.of(5)};
        assertTrue(order.find(runs, new Amount[]{Amount.ZERO}, Deadline.NONE) == null, "ordered without a template");
        var steps = order.find(runs, new Amount[]{Amount.ONE}, Deadline.NONE);
        assertTrue(steps != null);
        assertEquals(Amount.ONE, order.needed(steps)[0]);
    }

    @ParameterizedTest
    @ValueSource(ints = {120, 560, 1000, 5000})
    void runsCoverTheDemandAndWhatTheLoopEats(int size) {
        Snapshot s = ring(size).stock(size + 1, 1_000_000).flush();
        Scc scc = s.sccAt(0);
        Amount[] demand = new Amount[size];
        java.util.Arrays.fill(demand, Amount.ZERO);
        demand[scc.memberIndex(size)] = Amount.of(BigInteger.TEN.pow(30));
        long start = System.nanoTime();
        Amount[] runs = CycleSolver.runs(scc, demand);
        System.out.printf("size=%d count 10^30=%.2f ms%n", size, (System.nanoTime() - start) / 1e6);
        for (int i = 0; i < size; i++) {
            BigInteger net = BigInteger.ZERO;
            for (int j = 0; j < scc.patternCount(); j++)
                net = net.add(scc.net(i, j).floor().multiply(runs[j].bigValue()));
            assertTrue(net.compareTo(demand[i].bigValue()) >= 0, "member " + scc.member(i));
        }
    }
}
