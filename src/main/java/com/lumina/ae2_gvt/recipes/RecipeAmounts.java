package com.lumina.ae2_gvt.recipes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/** An unrepresentable batch never fits. Keep the predicate monotone for parallel run searches. */
public final class RecipeAmounts {
    private RecipeAmounts() {
    }

    static <T, K> Map<K, Long> totals(List<T> costs, Function<T, K> key, ToLongFunction<T> amount) {
        Map<K, Long> totals = new LinkedHashMap<>();
        for (T cost : costs) {
            long value = amount.applyAsLong(cost);
            if (value <= 0)
                throw new IllegalArgumentException("Non-positive network cost");
            totals.merge(key.apply(cost), value, Math::addExact);
        }
        return totals;
    }

    public static boolean fits(long amount, long runs) {
        return amount > 0 && runs > 0 && amount <= Long.MAX_VALUE / runs;
    }
}
