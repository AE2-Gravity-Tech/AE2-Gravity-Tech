package com.lumina.corelib.util;

import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Amount input of the twin-star order screen: plain numbers ({@code 64}, {@code 1,234}) and unit
 * suffixes and scientific notation:
 * {@code 64K}, {@code 1.5M}, {@code 3G}, {@code 2T}, {@code 1P}, {@code 3E}, {@code 2e18}, {@code 1.2e3K}.
 * <p>
 * K = 10³, M = 10⁶, G = 10⁹, T = 10¹², P = 10¹⁵, E = 10¹⁸, Z = 10²¹, Y = 10²⁴, R = 10²⁷, Q = 10³⁰
 * (case-insensitive; K–E are the units AE2 shows).
 * An {@code e} followed by digits is an exponent ({@code 2e18}); a trailing {@code E} on its own is
 * the unit ({@code 3E}). A leading {@code =} (AE2's
 * "craft only what is missing") and the separators {@code _ ,} and spaces are ignored.
 * <p>
 * Expressions are read too: {@code + - * / ^} (also {@code x} and the times sign for times), brackets, a sign in
 * front, each number as written above: {@code 64*3}, {@code (2+3)*1.5K}, {@code 2^10}, {@code 10K/4}. {@code ^} binds
 * tightest and goes from the right ({@code 2^3^2} = 2^9), then times and divided by, then plus and minus. A
 * division is worked out to 50 digits; a power takes a whole exponent, 0 or more. Past the largest order, or
 * dividing by 0, it is not an amount.
 */
public final class AmountParser {
    /**
     * Largest exponent the parser takes: 10^MAX_EXPONENT. A guard for the typing field (a typo like 1e999999999 must not
     * freeze the screen or the server), not a game limit: an order this large is the player's own risk, and the order
     * screen only warns from {@link #WARN_DIGITS} digits.
     */
    public static final int MAX_EXPONENT = 10_000_000;
    /** The order screen warns that planning may be slow and heavy from this many digits. */
    public static final int WARN_DIGITS = 10_000;
    private static final Pattern FORM = Pattern.compile(
            "([0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE]([+-]?[0-9]{1,8}))?([kKmMgGtTpPeEzZyYrRqQ])?");
    /** The units AE2 shows (3E = 3 × 10¹⁸), extended to Z Y R Q (10²¹ … 10³⁰) like our display. */
    private static final String SUFFIXES = "kmgtpezyrq";

    private AmountParser() {
    }

    /** The value in the field's display unit, or null when the text is not in this form. */
    public static @Nullable BigDecimal parse(String text) {
        if (text == null)
            return null;
        String s = text.trim();
        if (s.startsWith("="))
            s = s.substring(1);
        s = s.replace("_", "").replace(",", "").replace(" ", "");
        Matcher m = FORM.matcher(s);
        if (m.matches())
            return number(m);
        if (s.length() > 200)
            return null;
        try {
            Expr e = new Expr(s);
            BigDecimal v = e.expr();
            return e.at != s.length() ? null : finish(v);
        } catch (ArithmeticException | NumberFormatException | IllegalStateException ex) {
            return null;
        }
    }

    /** Display units accepted by a non-negative long field. Never round or wrap a partial base unit. */
    public static @Nullable BigDecimal parseDisplay(String text, long perUnit) {
        BigDecimal value = parse(text);
        if (value == null || value.signum() < 0 || perUnit <= 0)
            return null;
        BigDecimal base = value.multiply(BigDecimal.valueOf(perUnit)).stripTrailingZeros();
        return base.scale() <= 0 && base.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) <= 0 ? value : null;
    }

    /**
     * The amount typed in display units as base units (a number or an expression), worked out where the number is used.
     * Null when it is not a number, is negative, is not a whole number of base units (unless {@code rounding} rounds it)
     * or is past the largest order.
     */
    public static @Nullable BigInteger parseBaseUnits(String text, long perUnit, java.math.RoundingMode rounding) {
        BigDecimal value = parse(text);
        if (value == null || value.signum() < 0 || perUnit <= 0)
            return null;
        try {
            BigDecimal scaled = value.multiply(BigDecimal.valueOf(perUnit)).stripTrailingZeros();
            if (beyondLimit(scaled))
                return null;
            if (scaled.scale() > 0)
                scaled = scaled.setScale(0, rounding);
            // 1e10000000 as an integer takes about two seconds to build: only the zeros are built, and kept for the next time
            return scaled.scale() >= 0 ? scaled.toBigIntegerExact()
                    : scaled.unscaledValue().multiply(powerOfTen(-scaled.scale()));
        } catch (ArithmeticException e) {
            return null;
        }
    }

    private static final java.util.Map<Integer, BigInteger> TEN_POWERS = new java.util.LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<Integer, BigInteger> eldest) {
            return size() > 3;
        }
    };

    /** 10^n; the last few big ones are kept, since an order is often planned again with the same amount. */
    public static BigInteger powerOfTen(int n) {
        if (n < 5000)
            return BigInteger.TEN.pow(n);
        synchronized (TEN_POWERS) {
            return TEN_POWERS.computeIfAbsent(n, k -> BigInteger.TEN.pow(k));
        }
    }

    /** Base units for bounded settings. Invalid or unfinished expressions have no value. */
    public static OptionalLong parseUnits(String text, long perUnit, long min, long max) {
        BigDecimal value = parseDisplay(text, perUnit);
        if (value == null)
            return OptionalLong.empty();
        long base = value.multiply(BigDecimal.valueOf(perUnit)).longValueExact();
        return base >= min && base <= max ? OptionalLong.of(base) : OptionalLong.empty();
    }

    private static @Nullable BigDecimal number(Matcher m) {
        String exp = m.group(2);
        String suffix = m.group(3);
        BigDecimal v = new BigDecimal(m.group(1));
        int power = exp == null ? 0 : Integer.parseInt(exp);
        if (suffix != null)
            power += 3 * (SUFFIXES.indexOf(Character.toLowerCase(suffix.charAt(0))) + 1);
        if ((long) v.precision() - v.scale() + power > MAX_EXPONENT + 1)
            return null;    // too large (checked before building the number): the field shows it as invalid
        return finish(v.scaleByPowerOfTen(power));
    }

    /** Tidies a result and refuses what is past the largest order. */
    private static @Nullable BigDecimal finish(BigDecimal v) {
        v = v.stripTrailingZeros();
        if (size(v) > MAX_EXPONENT + 1)
            return null;
        // a plain number keeps scale 0; a huge one keeps its negative scale: 1e100000 stays "1 with a scale", not a hundred
        // thousand digits (stripping zeros from those one at a time is quadratic, and the order screen asks on every tick)
        if (v.scale() < 0 && size(v) <= 1000)
            v = v.setScale(0);
        return v;
    }

    /**
     * An amount as the amount field shows it: plain for a readable number, else as mantissa and exponent
     * ({@code 1e10000}), which the field reads back exactly.
     */
    public static String displayText(BigDecimal v) {
        v = v.stripTrailingZeros();
        int exponent = -v.scale();
        return exponent >= 6 && v.precision() <= 20 ? v.unscaledValue() + "e" + exponent : v.toPlainString();
    }

    /** Whether {@code v} has more digits than the parser takes (see {@link #MAX_EXPONENT}). */
    public static boolean beyondLimit(BigInteger v) {
        return v.bitLength() > (long) ((MAX_EXPONENT + 4) * 3.33);
    }

    /** Same, without building the integer. */
    public static boolean beyondLimit(BigDecimal v) {
        return size(v) > MAX_EXPONENT + 4;
    }

    /** Whether the order screen should warn about {@code v}. */
    public static boolean isHuge(BigDecimal v) {
        return size(v) > WARN_DIGITS;
    }

    /** The largest value the field steps up to, without building it. */
    public static BigDecimal maxValue() {
        return BigDecimal.ONE.scaleByPowerOfTen(MAX_EXPONENT);
    }

    /** Digits before the point, for refusing a result before it is built. */
    private static long size(BigDecimal v) {
        return (long) v.precision() - v.scale();
    }

    /** Recursive-descent reader of an expression; throws when it is not one. */
    private static final class Expr {
        final String s;
        int at;

        Expr(String s) {
            this.s = s;
        }

        private boolean eat(char c) {
            if (at < s.length() && s.charAt(at) == c) {
                at++;
                return true;
            }
            return false;
        }

        BigDecimal expr() {
            BigDecimal v = term();
            while (true) {
                if (eat('+'))
                    v = check(v.add(term()));
                else if (eat('-'))
                    v = check(v.subtract(term()));
                else
                    return v;
            }
        }

        private BigDecimal term() {
            BigDecimal v = power();
            while (true) {
                if (eat('*') || eat('x') || eat('X') || eat('\u00d7')) {
                    BigDecimal r = power();
                    if (size(v) + size(r) > MAX_EXPONENT + 2)
                        throw new ArithmeticException("too large");
                    v = check(v.multiply(r));
                } else if (eat('/')) {
                    BigDecimal r = power();
                    if (r.signum() == 0)
                        throw new ArithmeticException("divide by zero");
                    v = check(v.divide(r, new MathContext(50)));
                } else
                    return v;
            }
        }

        private BigDecimal power() {
            BigDecimal base = unary();
            if (!eat('^'))
                return base;
            BigDecimal e = power();        // from the right
            if (e.signum() < 0 || e.stripTrailingZeros().scale() > 0)
                throw new ArithmeticException("exponent");
            int n = e.intValueExact();
            if (n > MAX_EXPONENT)
                throw new ArithmeticException("exponent");
            if (base.abs().compareTo(BigDecimal.ONE) > 0 && size(base) * n > MAX_EXPONENT + 2)
                throw new ArithmeticException("too large");
            return check(base.pow(n));
        }

        private BigDecimal unary() {
            if (eat('-'))
                return unary().negate();
            if (eat('+'))
                return unary();
            if (eat('(')) {
                BigDecimal v = expr();
                if (!eat(')'))
                    throw new IllegalStateException("bracket");
                return v;
            }
            Matcher m = FORM.matcher(s).region(at, s.length());
            if (!m.lookingAt())
                throw new IllegalStateException("number");
            at = m.end();
            BigDecimal v = number(m);
            if (v == null)
                throw new ArithmeticException("too large");
            return v;
        }

        private static BigDecimal check(BigDecimal v) {
            if (size(v) > MAX_EXPONENT + 2)
                throw new ArithmeticException("too large");
            return v;
        }
    }
}
