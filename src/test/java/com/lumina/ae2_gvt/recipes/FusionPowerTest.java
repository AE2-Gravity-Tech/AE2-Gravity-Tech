package com.lumina.ae2_gvt.recipes;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FusionPowerTest {
    private static final FusionBalance BALANCE = new FusionBalance(1500, 0.0005, 4);
    /** what 15,000 K takes */
    private static final long HEAT = 27_000_000;

    @Test
    void oneReactionAtItsOwnHeatGivesTheMultiplier() {
        assertEquals(40_500_000, BALANCE.given(HEAT, 1, 1.5, 15_000));
    }

    @Test
    void reactionsTogetherStopAtFourTimesThat() {
        assertEquals(148_500_000, BALANCE.given(HEAT, 9, 1.5, 15_000));
        assertEquals(162_000_000, BALANCE.given(HEAT, 10, 1.5, 15_000));
        assertEquals(162_000_000, BALANCE.given(HEAT, Long.MAX_VALUE >>> 24, 1.5, 15_000));
    }

    @Test
    void moreHeatStopsAtTheSameLimit() {
        assertEquals(121_500_000, BALANCE.given(3 * HEAT, 1, 1.5, 15_000));
        assertEquals(162_000_000, BALANCE.given(Long.MAX_VALUE, 1, 1.5, 15_000));
    }

    @Test
    void aRecipeWithoutPowerGivesNone() {
        assertEquals(0, BALANCE.given(HEAT, 5, 0, 15_000));
    }
}
