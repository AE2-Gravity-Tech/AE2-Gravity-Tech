package com.lumina.bridge.content;

import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;

/** Where a mod says what it adds to the game; only while it starts. */
public interface Registrar {
    void block(BlockSpec spec);

    void item(ItemSpec spec);

    void screen(ScreenSpec spec);

    void terminal(TerminalSpec spec);

    void part(PartSpec spec);

    default void page(PageSpec spec) {
        PageLine.add(spec);
    }

    /** {@code words} as typed after the slash, "gvt hub build"; for operators. */
    void command(String words, Command run);
}
