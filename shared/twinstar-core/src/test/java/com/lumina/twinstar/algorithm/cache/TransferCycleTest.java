package com.lumina.twinstar.algorithm.cache;

import com.lumina.twinstar.algorithm.TestGraphs;
import org.junit.jupiter.api.Test;

import java.util.BitSet;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class TransferCycleTest {
    @Test
    void classifyingGrowthRequiresAllExternalFeedsButNotTheInternalCarrier() {
        TestGraphs g = new TestGraphs();
        g.pattern(p -> p.input(7, 1).input(42, 1).input(8, 2).output(14, 4));
        g.pattern(p -> p.input(14, 1).output(21, 1));
        g.pattern(p -> p.input(21, 1).output(42, 1));
        int[] members = {21, 14, 42};
        BitSet available = new BitSet();
        assertNull(TransferCycle.find(g.theory, members, available));
        available.set(7);
        assertNull(TransferCycle.find(g.theory, members, available));
        available.set(8);
        assertNotNull(TransferCycle.find(g.theory, members, available));
    }
}
