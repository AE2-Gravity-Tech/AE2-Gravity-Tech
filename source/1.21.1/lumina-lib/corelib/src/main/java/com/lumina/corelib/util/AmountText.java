package com.lumina.corelib.util;

import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;

/**
 * An exact amount as text for the places that carry a string (a menu sync, a client action): plain digits while they
 * fit, else the digits without their trailing zeros and the number of zeros, {@code 1e60000}. A string on the wire holds
 * at most 32767 characters, which is why 1e40000 cannot go as digits. A number with more than {@link #MAX_DIGITS}
 * significant digits has no such form: {@link #encode} gives null for it.
 */
public final class AmountText {
    /** well under the 32767 characters one string may have, with room for the exponent and a JSON wrapper */
    public static final int MAX_DIGITS = 30_000;

    private AmountText() {
    }

    /** The text of {@code v}, or null when it needs more than {@link #MAX_DIGITS} significant digits. */
    public static @Nullable String encode(BigInteger v) {
        if (v.bitLength() <= 63 || v.bitLength() < MAX_DIGITS * 3)
            return v.toString();
        String s = v.toString();
        if (s.length() <= MAX_DIGITS)
            return s;
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '0')
            end--;
        return end > MAX_DIGITS ? null : s.substring(0, end) + "e" + (s.length() - end);
    }

    /** Like {@link #encode}, but rounds down to {@link #MAX_DIGITS} significant digits when it must (for a display). */
    public static String encodeApprox(BigInteger v) {
        String exact = encode(v);
        if (exact != null)
            return exact;
        String s = v.toString();
        return s.substring(0, MAX_DIGITS) + "e" + (s.length() - MAX_DIGITS);
    }

    /** Reads {@link #encode}'s text (plain digits too); the exponent may not be above {@code maxExponent}. */
    public static BigInteger parse(String text, int maxExponent) {
        int e = text.indexOf('e');
        if (e < 0)
            return new BigInteger(text);
        BigInteger mantissa = new BigInteger(text.substring(0, e));
        int zeros = Integer.parseInt(text.substring(e + 1));
        if (zeros < 0 || zeros > maxExponent)
            throw new NumberFormatException("exponent");
        return mantissa.multiply(BigInteger.TEN.pow(zeros));
    }

    public static BigInteger parse(String text) {
        return parse(text, AmountParser.MAX_EXPONENT + 4);
    }
}
