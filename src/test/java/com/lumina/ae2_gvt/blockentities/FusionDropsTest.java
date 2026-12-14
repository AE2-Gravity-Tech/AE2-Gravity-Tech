package com.lumina.ae2_gvt.blockentities;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FusionDropsTest {
    @Test
    void oversizedSlotsStayWholeAndOnlyLooseStacksSpendTheBudget() {
        var drops = new FusionDrops();
        assertFalse(drops.reserve(1L << 40, 64));
        assertFalse(drops.reserve(Long.MAX_VALUE, 1));
        assertTrue(drops.reserve(65, 64));
        assertFalse(drops.reserve(31, 1));
        assertTrue(drops.reserve(30, 1));
        assertFalse(drops.reserve(1, 64));
    }
}
