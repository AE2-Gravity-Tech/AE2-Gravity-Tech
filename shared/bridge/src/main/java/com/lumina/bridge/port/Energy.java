package com.lumina.bridge.port;

/** What a machine takes in from cables, in FE; nothing comes out. */
public interface Energy {
    /** Returns how much went in. */
    long insert(long amount, boolean simulate);

    long stored();

    long capacity();
}
