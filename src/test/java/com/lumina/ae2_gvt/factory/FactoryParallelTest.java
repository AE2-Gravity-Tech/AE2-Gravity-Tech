package com.lumina.ae2_gvt.factory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FactoryParallelTest {
    private static final ParallelCost COST = new ParallelCost(32, 16);

    @Test
    void everySixteenStepsTheNextOnesCostTwiceAsMuch() {
        assertEquals(0, COST.cost(0));
        assertEquals(32, COST.cost(1));
        assertEquals(512, COST.cost(16));
        assertEquals(512 + 64, COST.cost(17));
        assertEquals(512 + 1024, COST.cost(32));
        assertEquals(512 + 1024 + 128, COST.cost(33));
    }

    @Test
    void costIsTheSumOfTheStepsAndNeverOverflows() {
        long sum = 0;
        for (int step = 1; step <= COST.lastPayableStep(); step++) {
            sum = Math.addExact(sum, COST.costOfStep(step));
            assertEquals(sum, COST.cost(step));
        }
        assertTrue(Long.MAX_VALUE - sum < COST.costOfStep(COST.lastPayableStep() + 1));
    }

    @Test
    void paysForAsManyStepsAsThereIs() {
        assertEquals(3, COST.payable(16, 100));
        assertEquals(17, COST.payable(100, 512 + 64 + 63));
        assertEquals(5, COST.payable(5, Long.MAX_VALUE));
        assertEquals(0, COST.payable(5, 31));
    }

    @Test
    void runsStopAtWhatAnOrderCanHold() {
        assertEquals(65536, ParallelCost.runs(16));
        assertEquals(1L << 62, ParallelCost.runs(62));
        assertEquals(Long.MAX_VALUE, ParallelCost.runs(63));
        assertEquals(Long.MAX_VALUE, ParallelCost.runs(COST.lastPayableStep()));
    }

    @Test
    void whateverTheConfigSaysTheLastStepIsStillPayable() {
        for (long first : new long[] {1, 7, 32, 1_000_000})
            for (int block : new int[] {1, 5, 16, 1024}) {
                ParallelCost cost = new ParallelCost(first, block);
                int last = cost.lastPayableStep();
                long before = 0;
                for (int step = 1; step <= last; step++) {
                    before = Math.addExact(before, cost.costOfStep(step));
                    assertEquals(before, cost.cost(step));
                }
                assertEquals(last, cost.payable(Integer.MAX_VALUE, Long.MAX_VALUE));
            }
    }
}
