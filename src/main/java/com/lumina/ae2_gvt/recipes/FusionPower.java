package com.lumina.ae2_gvt.recipes;

import com.lumina.ae2_gvt.config.ServerConfig;

/** The energy the fusion generator gives while a reaction runs. */
public final class FusionPower {
    private FusionPower() {
    }

    /** A cold, unpowered chamber. */
    public static double ambient() {
        return ServerConfig.of(ServerConfig.FUSION_AMBIENT);
    }

    /** Equilibrium Kelvin per FE/t of input. */
    public static double kelvinPerFe() {
        return ServerConfig.of(ServerConfig.FUSION_KELVIN_PER_FE);
    }

    private static FusionBalance now() {
        return new FusionBalance(ambient(), kelvinPerFe(), ServerConfig.of(ServerConfig.FUSION_OUTPUT_LIMIT));
    }

    /** FE per tick that one reaction gives at just the temperature its recipe needs. */
    public static double atRecipeHeat(double power, int temperature) {
        return now().atRecipeHeat(power, temperature);
    }

    /**
     * FE per tick given for the FE per tick burnt by {@code runs} reactions. However hot it is and however many run at once, there is a
     * limit to it, a number of times {@link #atRecipeHeat}.
     */
    public static long given(long burnt, long runs, double power, int temperature) {
        return now().given(burnt, runs, power, temperature);
    }
}
