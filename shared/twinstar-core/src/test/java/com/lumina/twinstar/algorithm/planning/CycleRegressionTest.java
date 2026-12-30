package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.OrderMode;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.model.PatternLocation;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class CycleRegressionTest {
    private static final int A = 1, B = 2, PRODUCT = 3, ORE = 4;

    private TestGraphs ring() {
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.where(PatternLocation.EXTERNAL_PROCESS).input(A, 1).input(ORE, 1).output(B, 1));
        g.pattern(p -> p.where(PatternLocation.EXTERNAL_PROCESS).input(B, 1).output(PRODUCT, 1).output(A, 1));
        return g;
    }

    private Plan plan(TestGraphs g, Amount n) {
        return Planner.plan(g.flush(), g.stockSnapshot(), PRODUCT, n, new Overlay(), Deadline.NONE);
    }

    @Test
    void intermediateStartsTheLoopInEitherMode() {
        for (int b : new int[]{1, 2, 5, 9, 10}) {
            TestGraphs g = ring().stock(B, b).stock(ORE, 10 - b);
            var snap = g.flush();
            for (OrderMode mode : new OrderMode[]{OrderMode.EXACT, OrderMode.BEST_EFFORT}) {
                var result = Planner.order(snap, g.stockSnapshot(), PRODUCT, Amount.of(10), mode,
                        Amount.of(100000), new Overlay(), Deadline.NONE);
                Plan p = assertInstanceOf(OrderResult.Accepted.class, result).plan();
                assertTrue(p.isComplete(), p.toString());
                assertEquals(Amount.of(10), p.amount);
                assertEquals(Amount.of(10 - b), p.patternTimes.get(0));
                assertEquals(Amount.of(b), p.leftover.get(A));
                assertEquals(Amount.ZERO, p.pulled.get(A));
            }
        }
    }

    @Test
    void realShortagesRemain() {
        Plan p = plan(ring().stock(ORE, 10), Amount.of(10));
        assertFalse(p.isComplete());
        assertEquals(Amount.ONE, p.missing.total());
        assertTrue(p.missing.contains(A) || p.missing.contains(B));
        p = plan(ring().stock(B, 1).stock(ORE, 8), Amount.of(10));
        assertEquals(Amount.ONE, p.missing.get(ORE));
        assertEquals(Amount.ONE, p.missing.total());
    }

    @Test
    void durabilitySpansBatches() {
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(A, 1).tool(4, 10).output(B, 1));
        g.pattern(p -> p.input(B, 1).output(PRODUCT, 1).output(A, 1));
        g.stock(A, 1).stock(4, 1);
        Plan p = plan(g, Amount.of(10));
        assertTrue(p.isComplete(), p.toString());
        assertEquals(Amount.ONE, p.pulled.get(4));
        assertFalse(plan(g, Amount.of(11)).isComplete());
    }

    @Test
    void fixedSeedDoesNotExpandTheOrder() {
        Plan p = plan(ring().stock(A, 1).stock(ORE, 10000), Amount.of(10000));
        assertTrue(p.isComplete());
        assertTrue(p.contracts.values().iterator().next().patterns().length <= 4);
    }

    @Test
    void astronomicalOrderWithAndWithoutASeed() {
        Amount n = Amount.of(BigInteger.TEN.pow(1000));
        for (int seed : new int[]{1, 0}) {
            Plan p = plan(ring().stock(A, seed).stock(ORE, n), n);
            assertEquals(seed == 1, p.isComplete());
            assertEquals(Amount.of(1 - seed), p.missing.total());
            CycleContract c = p.contracts.values().iterator().next();
            assertTrue(c.patterns().length <= 4);
            assertEquals(n, c.rounds().add(1));
        }
    }

    @Test
    void nearNeutralRing() {
        int k = 1_000_000_000;
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(A, k).output(B, k));
        g.pattern(p -> p.input(B, k).output(A, k + 1));
        var s = g.stock(A, k).flush();
        assertTrue(s.scc(A) >= 0);
        var sc = s.sccAt(s.scc(A));
        Amount[] want = {Amount.ZERO, Amount.ZERO};
        want[sc.memberIndex(A)] = Amount.of(k);
        Amount[] runs = CycleSolver.runs(sc, want);
        assertNotNull(runs);
        assertTrue(Arrays.stream(runs).allMatch(r -> r.equals(Amount.of(k))));
        Plan p = Planner.plan(s, g.stockSnapshot(), A, Amount.of(k), new Overlay(), Deadline.startingNow());
        assertTrue(p.isComplete(), p.toString());
        assertTrue(p.contracts.values().iterator().next().patterns().length <= 4);
    }
}
