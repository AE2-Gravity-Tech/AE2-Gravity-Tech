package com.lumina.ae2_gvt.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class PouringTest {
    @Test
    void whatIsRefusedStaysAndTheRestLeaves() {
        Map<String, BigInteger> contents = new HashMap<>(Map.of("iron", BigInteger.TEN, "gold", BigInteger.TEN));
        assertTrue(Pouring.pour(contents, (key, amount) -> key.equals("iron") ? amount : 3L));
        assertEquals(Map.of("gold", BigInteger.valueOf(7)), contents);
        assertFalse(Pouring.pour(contents, (key, amount) -> 0L));
    }

    @Test
    void moreThanALongGoesOverSeveralCalls() {
        BigInteger twice = BigInteger.valueOf(Long.MAX_VALUE).shiftLeft(1);
        Map<String, BigInteger> contents = new HashMap<>(Map.of("water", twice));
        Pouring.pour(contents, (key, amount) -> amount);
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE), contents.get("water"));
        Pouring.pour(contents, (key, amount) -> amount);
        assertTrue(contents.isEmpty());
    }
}
