package com.lumina.twinstar.algorithm.planning;

import com.lumina.twinstar.algorithm.TestGraphs;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.Overlay;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What one order may not do: patterns out of use, one pattern only for an item, at most so many runs of a pattern. */
class OrderLimitsTest {
    static final int ORE = 0, DUST = 1, INGOT = 2, PLATE = 3, GEM = 4;

    /** P0 ore → ingot, P1 dust → ingot, P2 ingot → plate. */
    private static TestGraphs ingots() {
        TestGraphs g = new TestGraphs();
        g.pattern(b -> b.input(ORE, 1).output(INGOT, 1).priority(1));
        g.pattern(b -> b.input(DUST, 1).output(INGOT, 1));
        g.pattern(b -> b.input(INGOT, 1).output(PLATE, 1));
        return g.stock(ORE, 1000).stock(DUST, 1000);
    }

    private static Plan plan(TestGraphs g, int target, long amount, Overlay o) {
        return Planner.plan(g.flush(), g.stockSnapshot(), target, Amount.of(amount), o, Deadline.NONE);
    }

    @Test
    void runsOverTheLimitGoToTheOtherPattern() {
        Overlay o = new Overlay();
        o.maxRuns.put(0, Amount.of(10));
        Plan p = plan(ingots(), PLATE, 64, o);
        assertTrue(p.isComplete(), p.toString());
        assertEquals(Amount.of(10), p.patternTimes.get(0));
        assertEquals(Amount.of(54), p.patternTimes.get(1));
        assertEquals(Amount.of(64), p.patternTimes.get(2));
    }

    @Test
    void runsOverTheLimitAreMissingWithoutAnotherPattern() {
        Overlay o = new Overlay();
        o.maxRuns.put(2, Amount.of(10));
        Plan p = plan(ingots(), PLATE, 64, o);
        assertFalse(p.isComplete());
        assertEquals(Amount.of(10), p.patternTimes.get(2));
        assertEquals(Amount.of(54), p.missing.get(PLATE));
    }

    @Test
    void limitOfZeroRunsKeepsThePatternOut() {
        Overlay o = new Overlay();
        o.maxRuns.put(0, Amount.ZERO);
        Plan p = plan(ingots(), INGOT, 5, o);
        assertTrue(p.isComplete(), p.toString());
        assertEquals(Amount.of(5), p.patternTimes.get(1));
    }

    @Test
    void theOnlyPatternDoesNotFallBack() {
        Overlay o = new Overlay();
        o.onlyPattern.put(INGOT, 1);
        TestGraphs g = ingots();
        assertEquals(Amount.of(5), plan(g, INGOT, 5, o).patternTimes.get(1));
        Plan tooMany = plan(g, INGOT, 1500, o);
        assertFalse(tooMany.isComplete());
        assertEquals(Amount.ZERO, tooMany.patternTimes.get(0));
    }

    /** One pattern fixed for one of its products still makes the other product of its rival. */
    @Test
    void theOnlyPatternCountsForItsItemAlone() {
        TestGraphs g = new TestGraphs();
        g.pattern(b -> b.input(ORE, 1).output(INGOT, 1).output(GEM, 1));
        g.pattern(b -> b.input(DUST, 1).output(INGOT, 1));
        g.stock(ORE, 100).stock(DUST, 100);
        Overlay o = new Overlay();
        o.onlyPattern.put(INGOT, 1);
        assertEquals(Amount.of(3), plan(g, GEM, 3, o).patternTimes.get(0));
        assertEquals(Amount.of(3), plan(g, INGOT, 3, o).patternTimes.get(1));
    }

    /** ingot + 1 ore → 2 ingots grows by itself; out of use, it may not run although the loop is solved as one node. */
    @Test
    void patternOutOfUseDoesNotRunInALoopEither() {
        TestGraphs g = new TestGraphs();
        g.pattern(b -> b.input(INGOT, 1).input(ORE, 1).output(INGOT, 2).priority(5));
        g.pattern(b -> b.input(DUST, 1).output(INGOT, 1));
        g.stock(ORE, 100).stock(DUST, 100).stock(INGOT, 1);
        Plan free = plan(g, INGOT, 10, new Overlay());
        assertTrue(free.isComplete(), free.toString());
        assertTrue(free.patternTimes.get(0).signum() > 0, free.toString());
        Overlay o = new Overlay();
        o.disabled.set(0);
        Plan p = plan(g, INGOT, 10, o);
        assertTrue(p.isComplete(), p.toString());
        assertEquals(Amount.ZERO, p.patternTimes.get(0));
        Overlay limited = new Overlay();
        limited.maxRuns.put(0, Amount.of(4));
        assertTrue(plan(g, INGOT, 10, limited).patternTimes.get(0).compareTo(Amount.of(4)) <= 0);
    }
}
