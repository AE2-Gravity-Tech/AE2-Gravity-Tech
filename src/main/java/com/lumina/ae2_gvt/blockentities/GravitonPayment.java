package com.lumina.ae2_gvt.blockentities;

import java.util.function.LongBinaryOperator;

/** A short withdrawal must be returned before another payment. Index 0 is gravity, 1 is anti-gravity. */
final class GravitonPayment {
    long gravity;
    long anti;

    boolean pending() {
        return gravity > 0 || anti > 0;
    }

    boolean pay(long first, long second, boolean simulate, LongBinaryOperator extract, LongBinaryOperator insert) {
        if (pending())
            return false;
        long got = first == 0 ? 0 : extract.applyAsLong(0, first);
        long other = got != first || second == 0 ? 0 : extract.applyAsLong(1, second);
        if (got == first && other == second)
            return true;
        if (!simulate) {
            gravity = got;
            anti = other;
            refund(insert);
        }
        return false;
    }

    void refund(LongBinaryOperator insert) {
        if (gravity > 0)
            gravity -= insert.applyAsLong(0, gravity);
        if (anti > 0)
            anti -= insert.applyAsLong(1, anti);
    }
}
