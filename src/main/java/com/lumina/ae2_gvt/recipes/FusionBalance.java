package com.lumina.ae2_gvt.recipes;

/** The numbers {@link FusionPower} goes by: a cold chamber's Kelvin, Kelvin per FE/t of input, and the most it gives in times {@link #atRecipeHeat}. */
record FusionBalance(double ambient, double kelvinPerFe, double limit) {
    double atRecipeHeat(double power, int temperature) {
        return Math.max(0, temperature - ambient) / kelvinPerFe * power;
    }

    /**
     * {@code runs} reactions give N*F*(P-1)+F, as the energy burnt (F) comes back once and each reaction adds its gain on top. A recipe
     * that gives nothing (P = 0) would go below zero there.
     */
    long given(long burnt, long runs, double power, int temperature) {
        double all = burnt * (runs * (power - 1.0) + 1);
        return (long) Math.max(0, Math.min(all, limit * atRecipeHeat(power, temperature)));
    }
}
