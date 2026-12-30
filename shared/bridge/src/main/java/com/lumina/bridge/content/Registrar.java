package com.lumina.bridge.content;

import com.lumina.bridge.screen.ScreenSpec;

/** Where a mod says what it adds to the game; only while it starts. */
public interface Registrar {
    void block(BlockSpec spec);

    void item(ItemSpec spec);

    void screen(ScreenSpec spec);

    /** {@code words} as typed after the slash, "gvt hub build"; for operators. */
    void command(String words, Command run);
}
