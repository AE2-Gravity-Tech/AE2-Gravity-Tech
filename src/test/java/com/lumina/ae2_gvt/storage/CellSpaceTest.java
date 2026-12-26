package com.lumina.ae2_gvt.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CellSpaceTest {
    private static final int ITEMS = 8, FLUID = 8000;
    private final CellSpace space = new CellSpace(1024, 8, 63);

    @Test
    void anEmptyCellHoldsWhatAe2sDoes() {
        assertEquals((1024 - 8) * 8, space.room(0, 0, true, 0, ITEMS));
        assertEquals((1024 - 8) * 8000, space.room(0, 0, true, 0, FLUID));
    }

    @Test
    void typesShareTheBytesButNotAByte() {
        // 9 items: 2 bytes, one bucket and a bit: 2 bytes; two keys
        long bytes = CellSpace.bytes(9, ITEMS) + CellSpace.bytes(8001, FLUID);
        assertEquals(4, bytes);
        assertEquals(4 + 16, space.used(2, bytes));
        // the 7 left in the items' last byte are for items, and only the free bytes are for both
        assertEquals((1024 - 20) * 8 + 7, space.room(2, bytes, false, 9, ITEMS));
        assertEquals((1024 - 20) * 8000L + 7999, space.room(2, bytes, false, 8001, FLUID));
    }

    @Test
    void aNewKeyNeedsItsBytesAndAFreePlace() {
        assertEquals(0, space.room(1, 1024 - 8 - 7, true, 800, ITEMS));
        assertEquals(0, space.room(63, 63, true, 63, ITEMS));
        assertEquals((1024 - 63 * 8 - 63) * 8 + 7 * 1, space.room(63, 63, false, 1, ITEMS));
    }

    @Test
    void aCellFullUnderTheOldPriceTakesNothingMore() {
        CellSpace large = new CellSpace(256 * 1024, 2048, 63);
        long bytes = 256 * 1024 - 8;
        assertEquals(0, large.room(1, bytes, false, bytes * 10_000, 10_000));
    }

    @Test
    void theSmallestUniversalCellHasRoomForAllItsTypes() {
        CellSpace small = new CellSpace(1024, 2, 256);
        assertEquals((1024 - 2) * 8, small.room(0, 0, true, 0, ITEMS));
        // 255 keys with a byte each: the last one still fits, and one more has no place
        assertEquals((1024 - 256 * 2 - 255) * 8, small.room(255, 255, true, 255 * 8, ITEMS));
        assertEquals(0, small.room(256, 256, true, 256 * 8, ITEMS));
    }

    @Test
    void theLargestCellDoesNotOverflow() {
        long total = 256L << 20;
        CellSpace large = new CellSpace(total, 2 << 18, 256);
        assertEquals((total - (2 << 18)) * 10_000, large.room(0, 0, true, 0, 10_000));
        assertEquals((total - 256L * (2 << 18)) * 10_000 / 256, large.evenShare(256, 10_000));
    }

    @Test
    void evenShares() {
        assertEquals((1024 - 16) * 8 / 2, space.evenShare(2, ITEMS));
        assertEquals(0, space.evenShare(200, ITEMS));
    }
}
