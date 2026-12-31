package com.lumina.bridge.content;

import com.lumina.bridge.effect.SceneSpec;

import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;

/** Where a mod says what it adds to the game; only while it starts. */
public interface Registrar {
    void block(BlockSpec spec);

    void item(ItemSpec spec);

    default void controller(ControllerSpec spec) {
    }

    default void armor(ArmorSpec spec) {
    }

    default void key(KeySpec spec) {
    }

    /** Only a look with a joined picture, for blocks of a formed structure to have; there is no such block. */
    default void look(BlockSpec spec) {
    }

    void screen(ScreenSpec spec);

    void terminal(TerminalSpec spec);

    void part(PartSpec spec);

    default void page(PageSpec spec) {
        PageLine.add(spec);
    }

    default void explosions(ExplosionWatch watch) {
    }

    default void matter(MatterSpec spec) {
    }

    default void scene(SceneSpec spec) {
    }

    default void natural(NaturalSpec spec) {
    }

    default void world(OwnWorldSpec spec) {
    }

    /** {@code words} as typed after the slash, "gvt hub build"; for operators. */
    void command(String words, Command run);
}
