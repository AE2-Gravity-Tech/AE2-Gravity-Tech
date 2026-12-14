package com.lumina.ae2_gvt.blockentities;

/** Bound the number of loose stacks across the whole controller. Oversized slots stay intact on disk. */
final class FusionDrops {
    private int remaining = 32;

    boolean reserve(long amount, int stackSize) {
        if (amount <= 0 || stackSize <= 0 || amount > (long) remaining * stackSize)
            return false;
        remaining -= (int) (1 + (amount - 1) / stackSize);
        return true;
    }
}
