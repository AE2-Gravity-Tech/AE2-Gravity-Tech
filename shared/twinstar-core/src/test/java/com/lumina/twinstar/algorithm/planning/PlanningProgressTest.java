package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.OrderMode;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.model.PatternLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(5)
class PlanningProgressTest {
    private Plan order(TestGraphs g, int item, int amount) {
        var result = Planner.order(g.flush(), g.stockSnapshot(), item, Amount.of(amount), OrderMode.EXACT,
                Amount.of(BigInteger.ONE.shiftLeft(64)), new Overlay(), Deadline.NONE);
        return assertInstanceOf(OrderResult.Accepted.class, result).plan();
    }

    @Test
    void anAlternateRouteCanMultiplyTheOnlyStarter() {
        // Random replay 10573
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(1, 3).input(2, 4).output(1, 6)
                .source(0).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(4, 4).input(2, 3).output(1, 4).output(3, 2)
                .source(1).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(5, 2).input(4, 2).output(2, 1).output(3, 3)
                .source(2).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(1, 2).input(2, 1).output(1, 5)
                .source(3).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(1, 1).output(4, 1)
                .source(4).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(3, 1).input(1, 1).output(3, 1)
                .source(5).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(1, 1).output(5, 6)
                .source(6).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(4, 1).input(3, 4).output(3, 5)
                .source(7).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(4, 2).input(1, 1).output(3, 5)
                .source(8).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(5, 3).output(1, 4)
                .source(9).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(1, 2).input(5, 2).input(3, 4).output(1, 3)
                .source(10).where(PatternLocation.EXTERNAL_PROCESS));
        g.stock(1, 1);
        g.stock(2, 38);
        Plan plan = order(g, 3, 349);
        assertTrue(plan.isComplete());
        assertEquals(Amount.ONE, plan.pulled.get(1));
        assertTrue(plan.patternTimes.get(9).isPositive());
        assertFalse(plan.contracts.isEmpty());
    }

    @Test
    void anExternalDemandCannotExpandBackIntoItsOwnPolicy() {
        // Random replay 10837
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(3, 3).input(4, 1).output(4, 6)
                .source(0).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(3, 3).output(1, 5)
                .source(1).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(4, 1).input(3, 1).output(2, 2)
                .source(2).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(2, 2).output(4, 1)
                .source(3).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(1, 1).input(3, 1).input(2, 4).output(3, 4)
                .source(4).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(4, 3).input(2, 1).output(2, 3)
                .source(5).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(4, 2).input(1, 3).input(2, 4).output(1, 6)
                .source(6).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(2, 1).output(2, 1)
                .source(7).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(2, 4).input(1, 1).output(4, 2)
                .source(8).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(1, 4).output(4, 1)
                .source(9).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(1, 2).output(1, 3)
                .source(10).where(PatternLocation.EXTERNAL_PROCESS));
        g.stock(2, 15);
        Plan plan = order(g, 4, 9);
        assertFalse(plan.isComplete());
        assertTrue(plan.missing.total().isPositive());
        assertFalse(plan.usage.isBig());
    }

    @Test
    void infeasibleTrialsStopAtTheFirstShortage() {
        // Random replay 6684
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(5, 1).input(2, 4).input(9, 1).output(8, 1)
                .source(0).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(10, 2).input(5, 4).input(2, 2).output(4, 2)
                .source(1).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(9, 1).input(2, 3).input(3, 1).output(3, 3).output(6, 1)
                .source(2).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(3, 1).output(1, 1).output(6, 3)
                .source(3).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(4, 4).input(6, 1).output(6, 2).output(9, 1)
                .source(4).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(7, 4).input(3, 4).output(1, 1)
                .source(5).where(PatternLocation.EXTERNAL_PROCESS));
        g.pattern(p -> p.input(9, 2).input(6, 2).output(2, 3)
                .source(6).where(PatternLocation.EXTERNAL_PROCESS));
        g.stock(1, 1173);
        g.stock(3, 1);
        g.stock(4, 20);
        g.stock(5, 2);
        g.stock(6, 4192);
        g.stock(7, 2057);
        g.stock(8, 2288);
        g.stock(10, 1469);
        g.stock(11, 3);
        Plan plan = order(g, 1, 292);
        assertFalse(plan.isComplete());
        assertTrue(plan.missing.total().isPositive());
        assertFalse(plan.usage.isBig());
    }

    @Test
    void multipleGrowthAndFeedPointsUseTheSameBatchEquations() {
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(1, 2).input(4, 1).output(2, 9));
        g.pattern(p -> p.input(2, 3).input(5, 1).output(3, 5));
        g.pattern(p -> p.input(3, 5).output(1, 4));
        var snap = g.stock(1, 2).stock(4, 100).stock(5, 100).flush();
        var sc = snap.sccAt(0);
        assertTrue(sc.hasTransferRows());
        assertArrayEquals(new int[]{4, 5}, snap.bomItems(1));
        assertArrayEquals(new double[]{-1, Math.log10(0.3)}, snap.bomLog(1), 1e-10);
        Amount[] demand = new Amount[3];
        demand[sc.memberIndex(1)] = Amount.of(7);
        demand[sc.memberIndex(2)] = Amount.of(4);
        demand[sc.memberIndex(3)] = Amount.of(6);
        Amount[] runs = CycleSolver.runs(sc, demand);
        assertNotNull(runs);
        for (int i = 0; i < 3; i++) {
            Amount made = runs[i].mul(Amount.of(sc.net(i, i).num));
            int next = (i + 1) % 3;
            Amount used = runs[next].mul(Amount.of(sc.net(i, next).num.negate()));
            assertEquals(runs[i], demand[i].add(used).ceilDiv(Amount.of(sc.net(i, i).num)));
            assertTrue(made.sub(used).compareTo(demand[i]) >= 0);
        }
        assertTrue(order(g, 3, 98).isComplete());
    }
}
