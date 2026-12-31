package com.lumina.bridge.modern.viewer;

import com.lumina.bridge.key.Key;

/** Amounts as recipe viewers have room for them. */
final class Shapes {
    private Shapes() {
    }

    /** As the corner of a slot has it. */
    static String brief(Key key, long amount) {
        double units = (double) amount / Math.max(1, key.amountPerUnit());
        if (units < 1000)
            return units == Math.rint(units) ? String.valueOf((long) units) : String.format(java.util.Locale.ROOT, "%.1f", units);
        int step = 0;
        while (units >= 1000 && step < 6) {
            units /= 1000;
            step++;
        }
        String text = units < 10 ? String.format(java.util.Locale.ROOT, "%.1f", Math.floor(units * 10) / 10) : String.valueOf((long) units);
        return (text.endsWith(".0") ? text.substring(0, text.length() - 2) : text) + "KMGTPE".charAt(step - 1);
    }
}
