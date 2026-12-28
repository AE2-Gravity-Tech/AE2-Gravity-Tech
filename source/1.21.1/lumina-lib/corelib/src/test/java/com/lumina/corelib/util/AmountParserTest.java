package com.lumina.corelib.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AmountParserTest {
    @Test
    void settingsUseOrderSyntaxAndKeepExactUnits() {
        assertEquals(1_000_000_000L, AmountParser.parseUnits("1G", 1, 1, Long.MAX_VALUE / 4).orElseThrow());
        assertEquals(7500L, AmountParser.parseUnits("(2+3)*1.5K", 1, 0, 999999).orElseThrow());
        assertEquals(1500L, AmountParser.parseUnits("1.5", 1000, 0, 2000).orElseThrow());
        assertEquals(64L, AmountParser.parseUnits("2^6", 1, 1, 99).orElseThrow());
        assertEquals(0L, AmountParser.parseUnits("=2e3-2K", 1, 0, 99).orElseThrow());
        assertEquals(Long.MAX_VALUE, AmountParser.parseUnits("9,223,372,036,854,775.807", 1000, 0, Long.MAX_VALUE).orElseThrow());
    }

    @Test
    void settingsRejectOverflowFractionalItemsAndIncompleteEdits() {
        for (String text : new String[]{"", "1+", "2/0", "-1", "0.5", "10E", "2^64", "1Q"})
            assertEquals(OptionalLong.empty(), AmountParser.parseUnits(text, 1, 0, Long.MAX_VALUE), text);
        assertNull(AmountParser.parseDisplay("0.0001", 1000));
        assertNull(AmountParser.parseDisplay("9,223,372,036,854,775.808", 1000));
        assertEquals(OptionalLong.empty(), AmountParser.parseUnits("1G", 1, 0, 999999));
        assertEquals(OptionalLong.empty(), AmountParser.parseUnits("0", 1, 1, 99));
    }

    private static void is(String expected, String input) {
        assertEquals(new BigDecimal(expected), AmountParser.parse(input), input);
    }

    @Test
    void suffixes() {
        is("64000", "64K");
        is("1500000", "1.5m");
        is("3000000000", "3G");
        is("2000000000000", "2T");
        is("1000000000000000", "1P");
        is("9000000000000000000", "9000P");
        is("3000000000000000000", "3E");     // AE2 shows exa as E
        is("3000000000000000000", "3e");
        is("1500000000000000000000", "1.5e3E");
        is("1000000000000000000", "1e");    // a lone trailing e is the unit, not an exponent
    }

    @Test
    void scientific() {
        is("2000000000000000000", "2e18");
        is("2000000000000000000", "2E18");
        is("1200000", "1.2e3K");
        is("0.5", "5e-1");      // the field then reports "not an integer" for items
    }

    @Test
    void hugeExponents() {
        assertEquals(1_000_001, AmountParser.parse("1e1000000").precision() - AmountParser.parse("1e1000000").scale());
        assertEquals(java.math.BigInteger.TEN.pow(12345), AmountParser.parse("10e12344").toBigIntegerExact());
        assertNull(AmountParser.parse("1e10000001"));       // past the guard of the typing field
        assertNull(AmountParser.parse("1e999999999"));
        assertTrue(AmountParser.isHuge(AmountParser.parse("1e20000")));
        assertFalse(AmountParser.isHuge(AmountParser.parse("1e9000")));
    }

    @Test
    @org.junit.jupiter.api.Timeout(2)
    void hugeNumbersStayCheapToHandle() {
        java.math.BigDecimal v = AmountParser.parse("1e1000000");
        assertEquals(1_000_001, v.precision() - v.scale());
        // what the order screen does on every tick
        java.math.BigDecimal base = v.multiply(java.math.BigDecimal.valueOf(1000)).stripTrailingZeros();
        assertTrue(base.scale() <= 0);
        assertFalse(AmountParser.beyondLimit(base));
        assertTrue(AmountParser.isHuge(base));
    }

    @Test
    void decorations() {
        is("2000000000000000000", "=2e18");
        is("1000000", " 1_000K ");
        is("1000", "1,000e0");
    }

    @Test
    void plainNumbers() {
        is("1", "1");
        is("64", "64");
        is("1234", "1,234");
        is("5", "=5");
        is("2.5", "2.5");
        is("123456789012345678901234567890", "123456789012345678901234567890");
    }

    @Test
    void rejectsOtherInput() {
        assertNull(AmountParser.parse("abc"));
        assertNull(AmountParser.parse("e3"));
        assertNull(AmountParser.parse("3EE"));
        assertNull(AmountParser.parse(""));
    }

    @Test
    void expressions() {
        is("192", "64*3");
        is("192", "64 x 3");
        is("1024", "2^10");
        is("512", "2^3^2");                    // from the right: 2^(3^2)
        is("7500", "(2+3)*1.5K");
        is("2500", "10K/4");
        is("14", "2+3*4");
        is("20", "(2+3)*4");
        is("8", "10-2");
        is("-5", "-5");
        is("3000", "1K*3");
        is("5", "=2+3");
    }

    @Test
    void badExpressions() {
        assertNull(AmountParser.parse("1/0"));
        assertNull(AmountParser.parse("2^-1"));
        assertNull(AmountParser.parse("2^0.5"));
        assertNull(AmountParser.parse("(1+2"));
        assertNull(AmountParser.parse("1+"));
        assertNull(AmountParser.parse("*3"));
        assertNull(AmountParser.parse("2^50000000"));
        assertNull(AmountParser.parse("1e10000000*10"));
    }
}
