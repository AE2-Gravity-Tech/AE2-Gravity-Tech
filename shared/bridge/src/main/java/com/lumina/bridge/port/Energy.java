package com.lumina.bridge.port;

/** What a machine takes in from cables, in FE, and what they may draw from it. */
public interface Energy {
    /** Returns how much went in. */
    long insert(long amount, boolean simulate);

    /** Returns how much came out. */
    default long extract(long amount, boolean simulate) {
        return 0;
    }

    /** Cables may draw from it. */
    default boolean gives() {
        return false;
    }

    /** Cables may bring it some. */
    default boolean takes() {
        return true;
    }

    long stored();

    long capacity();
}
