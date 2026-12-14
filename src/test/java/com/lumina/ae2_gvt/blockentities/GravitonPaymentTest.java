package com.lumina.ae2_gvt.blockentities;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GravitonPaymentTest {
    @Test
    void shortSecondWithdrawalKeepsOnlyRefusedRefund() {
        var payment = new GravitonPayment();
        assertFalse(payment.pay(10, 8, false, (i, n) -> i == 0 ? n : 5, (i, n) -> i == 0 ? 7 : 1));
        assertEquals(3, payment.gravity);
        assertEquals(4, payment.anti);
        assertFalse(payment.pay(10, 8, false, (i, n) -> fail(), (i, n) -> fail()));
        payment.refund((i, n) -> n);
        assertFalse(payment.pending());
        assertTrue(payment.pay(10, 8, false, (i, n) -> n, (i, n) -> fail()));
    }

    @Test
    void simulationNeverRefundsOrRecordsDebt() {
        var payment = new GravitonPayment();
        assertFalse(payment.pay(10, 8, true, (i, n) -> 3, (i, n) -> fail()));
        assertFalse(payment.pending());
    }
}
