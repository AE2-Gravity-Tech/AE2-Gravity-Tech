package com.lumina.ae2_gvt.elevator;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class OreLayersTest {
    private static final int DRAWS = 100_000;

    /** An ore's blocks spread between two heights: evenly, or most in the middle as the game's "triangle" does. */
    private static Map<Integer, Double> add(Map<Integer, Double> to, double blocks, int from, int up, boolean triangle) {
        for (int i = 0; i < DRAWS; i++) {
            double at = (i + 0.5) / DRAWS;
            if (triangle)
                at = at < 0.5 ? Math.sqrt(at / 2) : 1 - Math.sqrt((1 - at) / 2);
            to.merge(Math.floorDiv((int) Math.floor(from + at * (up - from)), 16), blocks / DRAWS, Double::sum);
        }
        return to;
    }

    @Test
    void vanillaCopperIsInStoneAndGoldInDeepslate() {
        assertFalse(OreLayers.deep(add(new HashMap<>(), 160, -16, 112, true)));
        assertTrue(OreLayers.deep(add(new HashMap<>(), 36, -64, 32, true)));
    }

    @Test
    void theBestLayerCountsNotWhereMostOfItIs() {
        // 60 thinly over the stone, 40 close together at the bottom
        Map<Integer, Double> ore = add(new HashMap<>(), 60, 0, 192, false);
        assertTrue(OreLayers.deep(add(ore, 40, -64, -32, false)));
        // and the other way round
        ore = add(new HashMap<>(), 60, -64, 0, false);
        assertFalse(OreLayers.deep(add(ore, 40, 16, 32, false)));
    }

    @Test
    void theSameAllTheWayUpGoesByMostOfTheLayers() {
        assertFalse(OreLayers.deep(add(new HashMap<>(), 50, -64, 128, false)));
        assertTrue(OreLayers.deep(add(new HashMap<>(), 50, -64, 16, false)));
        assertFalse(OreLayers.deep(Map.of()));
    }
}
