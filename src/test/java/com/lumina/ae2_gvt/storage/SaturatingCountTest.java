package com.lumina.ae2_gvt.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SaturatingCountTest {
    @Test
    void anAmountThatFitsIsAddedWhole() {
        assertEquals(5, SaturatingCount.fitting(10, 5));
        assertEquals(-5, SaturatingCount.fitting(10, -5));
    }

    @Test
    void aFullCountTakesNothingMore() {
        assertEquals(0, SaturatingCount.fitting(Long.MAX_VALUE, 2_147_483_647L));
        assertEquals(7, SaturatingCount.fitting(Long.MAX_VALUE - 7, 100));
    }

    @Test
    void theLowerEndStopsTooInsteadOfWrapping() {
        assertEquals(-1, SaturatingCount.fitting(Long.MIN_VALUE + 1, -100));
    }
}
