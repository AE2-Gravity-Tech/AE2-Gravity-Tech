package com.lumina.corelib.util;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.*;

class AmountTextTest {
    @Test
    void shortNumbersStayDigits() {
        assertEquals("12345", AmountText.encode(BigInteger.valueOf(12345)));
        assertEquals(BigInteger.TEN.pow(20), AmountText.parse(AmountText.encode(BigInteger.TEN.pow(20))));
    }

    @Test
    void roundHugeNumbersGoWithTheirExponent() {
        BigInteger v = BigInteger.TEN.pow(90000);
        String text = AmountText.encode(v);
        assertEquals("1e90000", text);
        assertEquals(v, AmountText.parse(text));
        BigInteger w = BigInteger.valueOf(123).multiply(BigInteger.TEN.pow(95000));
        assertEquals(w, AmountText.parse(AmountText.encode(w)));
    }

    @Test
    void tooManySignificantDigitsHaveNoForm() {
        BigInteger v = BigInteger.valueOf(7).pow(50000);
        assertNull(AmountText.encode(v));
        assertTrue(AmountText.encodeApprox(v).length() < 32000);
    }

    @Test
    void refusesAHugeExponent() {
        assertThrows(NumberFormatException.class, () -> AmountText.parse("1e999999999"));
    }
}
