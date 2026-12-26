package com.lumina.ae2_gvt.elevator;

import java.util.Map;

/** Where up and down the overworld an ore is at its most, from the blocks of it in each 16 high layer; layer 0 is from Y 0 up. */
final class OreLayers {
    /** As good as the best: the amounts are drawn, so what is the same all the way up differs a little. */
    private static final double SAME = 0.9;

    private OreLayers() {
    }

    /** Whether the best layer is below Y 0, in the deepslate; when many are as good, whether most of them are. */
    static boolean deep(Map<Integer, Double> layers) {
        double best = layers.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        int below = 0, above = 0;
        for (Map.Entry<Integer, Double> layer : layers.entrySet())
            if (layer.getValue() > 0 && layer.getValue() >= best * SAME) {
                if (layer.getKey() < 0)
                    below++;
                else
                    above++;
            }
        return below > above;
    }
}
