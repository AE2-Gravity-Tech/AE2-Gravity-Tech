package com.lumina.ae2_gvt.recipes;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RecipeAmountsTest {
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
