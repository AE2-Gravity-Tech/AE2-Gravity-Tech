package com.lumina.twinstar.algorithm.model;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.BitSet;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReturnAmountMapTest {
    @Test
    void serialReturnsCanChangeItemAndPromoteWithoutLosingTheFirst() {
        AmountMap amounts = AmountMap.forReturns();
        for (int i = 0; i < 5000; i++) {
            amounts.add(i, Amount.of(3));
            amounts.set(i + 1, Amount.ZERO);
            assertTrue(amounts.trySubtract(i, 2));
            assertFalse(amounts.trySubtract(i, 2));
            assertEquals(Amount.ZERO, amounts.remove(i + 1));
            assertEquals(Amount.ONE, amounts.remove(i));
            assertTrue(amounts.isEmpty());
        }
        Amount huge = Amount.of(BigInteger.ONE.shiftLeft(85));
        amounts.add(5000, huge);
        assertEquals(huge, amounts.total());
        AmountMap copy = amounts.copy();
        assertTrue(amounts.trySubtract(5000, 3));
        assertEquals(huge, copy.get(5000));
        assertEquals(huge.sub(Amount.of(3)), amounts.get(5000));
        BitSet tracked = new BitSet();
        amounts.markKeys(tracked);
        assertTrue(tracked.get(5000));
        amounts.add(3, Amount.ONE);
        assertArrayEquals(new int[]{3, 5000}, amounts.keys());
        assertEquals(huge.sub(Amount.of(2)), amounts.total());
        amounts.clear();
        assertTrue(amounts.isEmpty());
    }

    @Test
    void entryViewStaysLiveAndSorted() {
        AmountMap amounts = AmountMap.forReturns();
        amounts.add(9, Amount.ONE);
        var view = amounts.entries();
        amounts.add(2, Amount.of(8));
        assertEquals(Map.entry(2, Amount.of(8)), view.iterator().next());
        amounts.clear();
        assertFalse(view.iterator().hasNext());
    }

    @Test
    void partialAndOverlappingReturnsMatchTheOrdinaryLedger() {
        Random random = new Random(398);
        for (int trial = 0; trial < 60; trial++) {
            AmountMap ordinary = new AmountMap();
            AmountMap returns = AmountMap.forReturns();
            for (int step = 0; step < 100; step++) {
                int key = step < 20 ? trial : random.nextInt(12);
                Amount delta = Amount.of(random.nextInt(21) - 10);
                int op = random.nextInt(5);
                for (AmountMap m : new AmountMap[]{ordinary, returns}) {
                    switch (op) {
                        case 0 -> m.set(key, delta);
                        case 1 -> m.add(key, delta);
                        case 2 -> m.sub(key, delta);
                        case 3 -> m.remove(key);
                        default -> m.clear();
                    }
                }
                assertArrayEquals(ordinary.keys(), returns.keys());
                assertEquals(ordinary.get(key), returns.get(key));
                assertEquals(ordinary.contains(key), returns.contains(key));
                assertEquals(ordinary.total(), returns.total());
                assertEquals(ordinary.size(), returns.size());
                Map<Integer, Amount> seen = new TreeMap<>();
                returns.forEach(seen::put);
                assertEquals(ordinary.toString(), seen.toString());
            }
        }
    }
}
