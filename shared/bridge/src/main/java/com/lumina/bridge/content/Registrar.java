package com.lumina.bridge.content;

/** Where a mod says what it adds to the game; only while it starts. */
public interface Registrar {
    void block(BlockSpec spec);

    /** {@code words} as typed after the slash, "gvt hub build"; for operators. */
    void command(String words, Command run);
}
