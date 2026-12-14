package com.lumina.ae2_gvt.recipes;

/** An unrepresentable batch never fits. Keep the predicate monotone for parallel run searches. */
public final class RecipeAmounts {
    private RecipeAmounts() {
    }

    public static boolean fits(long amount, long runs) {
        return amount > 0 && runs > 0 && amount <= Long.MAX_VALUE / runs;
    }
}
