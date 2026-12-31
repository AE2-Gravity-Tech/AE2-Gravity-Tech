package com.lumina.bridge.port;

/** The network's energy, in the platform's own unit. */
public interface Power {
    /** Takes up to {@code amount}; returns what came out. {@code simulate}: only asks. */
    double extract(double amount, boolean simulate);

    /** Puts in up to {@code amount}; returns what went in. */
    default double insert(double amount) {
        return 0;
    }

    /** What it still has room for; 0 for one without an end, as with a creative energy cell. */
    default double room() {
        return 0;
    }
}
