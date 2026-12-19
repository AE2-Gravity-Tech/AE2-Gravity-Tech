package com.lumina.corelib.util;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.NumberFormat;

/**
 * Amounts as text, any size. Short form uses the SI-style units AE2 also uses, extended past E:
 * K M G T P E Z Y R Q (10³ … 10³⁰); beyond 1000Q it falls back to scientific notation.
 */
public final class BigAmountFormat {
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);
    /** index = power of 1000 */
    static final String[] UNITS = {"", "K", "M", "G", "T", "P", "E", "Z", "Y", "R", "Q"};

    private BigAmountFormat() {
    }

    public static boolean fitsLong(BigInteger v) {
        return v.compareTo(LONG_MAX) <= 0 && v.compareTo(BigInteger.valueOf(Long.MIN_VALUE)) >= 0;
    }

    /** Short form, three significant digits at most: {@code 999}, {@code 1.23K}, {@code 45.6Z}, {@code 10Q}, {@code 1.23e40}. */
    public static String unitForm(BigInteger v) {
        if (v.bitLength() > SHORT_HUGE_BITS)
            return hugeForm(v, 1, "", false);
        return unitForm(new BigDecimal(v));
    }

    /** Short form of a value in display units ({@code perUnit} base units each, e.g. 1000 mB = 1 B). */
    public static String shortForm(BigInteger v, int perUnit, String unitSymbol) {
        if (v.bitLength() > SHORT_HUGE_BITS)
            return hugeForm(v, perUnit, unitSymbol, false);
        BigDecimal d = new BigDecimal(v).divide(BigDecimal.valueOf(Math.max(1, perUnit)), MathContext.DECIMAL128);
        return unitForm(d) + unitSymbol;
    }

    static String unitForm(BigDecimal d) {
        if (d.signum() < 0)
            return "-" + unitForm(d.negate());
        if (d.compareTo(BigDecimal.valueOf(1000)) < 0)
            return plain(d.round(new MathContext(3, RoundingMode.DOWN)));
        int digits = d.precision() - d.scale();          // digits before the decimal point
        int group = (digits - 1) / 3;
        if (group >= UNITS.length) {
            BigDecimal mant = d.round(new MathContext(3, RoundingMode.DOWN));
            int exp = digits - 1;
            return mant.movePointLeft(exp).setScale(2, RoundingMode.DOWN).toPlainString() + "e" + exp;
        }
        BigDecimal scaled = d.movePointLeft(3 * group).round(new MathContext(3, RoundingMode.DOWN));
        return plain(scaled) + UNITS[group];
    }

    private static String plain(BigDecimal d) {
        BigDecimal s = d.stripTrailingZeros();
        return (s.scale() < 0 ? s.setScale(0) : s).toPlainString();
    }

    /**
     * Every digit, grouped (tooltips), e.g. {@code 10,000,000,000,000,000,000,000}. Beyond
     * {@link #FULL_DIGITS} digits a line of digits is no longer readable (1e10000 has 10,001):
     * {@code 1.23456789012345678901234567890×10^10000} instead.
     */
    public static String fullForm(BigInteger v, int perUnit, String unitSymbol) {
        if (v.bitLength() > FULL_HUGE_BITS)
            return hugeForm(v, perUnit, unitSymbol, true);
        BigDecimal d = new BigDecimal(v);
        if (perUnit > 1)
            d = d.divide(BigDecimal.valueOf(perUnit), new MathContext(Math.max(34, d.precision() + 1)));
        int exponent = d.precision() - d.scale() - 1;
        if (exponent < FULL_DIGITS)
            return NumberFormat.getInstance().format(d.stripTrailingZeros()) + unitSymbol;
        BigDecimal mantissa = d.movePointLeft(exponent).round(new MathContext(30)).stripTrailingZeros();
        return mantissa.toPlainString() + "×10^" + exponent + unitSymbol;
    }

    private static final int FULL_DIGITS = 64;

    /**
     * Past these many bits a number is formatted from its logarithm instead of as a decimal (dividing or rounding a
     * big decimal takes seconds once it has millions of digits). The short form always reads in scientific notation from
     * 1000Q (about 110 bits) up, so 128 bits is safe for it; the full form lists every digit up to 64 digits (about 213
     * bits) and must stay exact there.
     */
    private static final int SHORT_HUGE_BITS = 128;
    private static final int FULL_HUGE_BITS = 256;
    private static final BigDecimal LOG10_2 = new BigDecimal("0.30102999566398119521373889472449302677");

    /**
     * Scientific form of a huge number from its leading bits and its length: about 12 digits right, which is plenty for a
     * display, in time that does not grow with the number. A number within 1e-10 of a power of ten reads as that power.
     */
    private static String hugeForm(BigInteger v, int perUnit, String unitSymbol, boolean full) {
        int shift = v.bitLength() - 100;
        double top = v.shiftRight(shift).doubleValue();
        BigDecimal log = BigDecimal.valueOf(shift).multiply(LOG10_2).add(BigDecimal.valueOf(Math.log10(top)));
        if (perUnit > 1)
            log = log.subtract(BigDecimal.valueOf(Math.log10(perUnit)));
        BigDecimal floor = log.setScale(0, RoundingMode.FLOOR);
        double frac = log.subtract(floor).doubleValue();
        long exponent = floor.longValueExact();
        if (frac > 1 - 1e-10) {
            exponent++;
            frac = 0;
        } else if (frac < 1e-10)
            frac = 0;
        // the double is off in its last digits: round those away before cutting to what is shown
        BigDecimal mantissa = new BigDecimal(Math.pow(10, frac)).round(new MathContext(12, RoundingMode.HALF_UP));
        if (full) {
            BigDecimal m = mantissa.stripTrailingZeros();
            return m.toPlainString() + "×10^" + exponent + unitSymbol;
        }
        return mantissa.setScale(2, RoundingMode.DOWN).toPlainString() + "e" + exponent + unitSymbol;
    }
}
