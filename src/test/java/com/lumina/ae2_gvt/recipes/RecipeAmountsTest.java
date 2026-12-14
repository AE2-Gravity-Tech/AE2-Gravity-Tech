package com.lumina.ae2_gvt.recipes;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RecipeAmountsTest {
    @Test
    void costsOfTheSameKeyArePaidTogether() {
        record Cost(String key, long amount) {}
        var costs = java.util.List.of(new Cost("lightning", 100), new Cost("data", 2), new Cost("lightning", 100));
        var totals = RecipeAmounts.totals(costs, Cost::key, Cost::amount);
        assertEquals(200L, totals.get("lightning"));
        assertEquals(2L, totals.get("data"));
        assertThrows(ArithmeticException.class, () -> RecipeAmounts.totals(
                java.util.List.of(new Cost("data", Long.MAX_VALUE), new Cost("data", 1)), Cost::key, Cost::amount));
    }

    @Test
    void rejectsOverflowAtFirstFusionSearchMidpoint() {
        assertFalse(RecipeAmounts.fits(1L << 25, 1L << 38));
        assertTrue(RecipeAmounts.fits(1L << 25, (1L << 38) - 1));
        assertFalse(RecipeAmounts.fits(1L << 32, 1L << 32));
        assertTrue(RecipeAmounts.fits(Long.MAX_VALUE, 1));
        assertFalse(RecipeAmounts.fits(0, 1));
        assertFalse(RecipeAmounts.fits(1, 0));
    }
}
