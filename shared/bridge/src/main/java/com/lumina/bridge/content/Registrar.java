package com.lumina.bridge.content;

import com.lumina.bridge.effect.SceneSpec;

import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;

/** Where a mod says what it adds to the game; only while it starts. */
public interface Registrar {
    /** Before what belongs in it. The tabs stand in this order. */
    default void tab(TabSpec spec) {
    }

    default void beside(com.lumina.bridge.screen.Beside beside) {
        com.lumina.bridge.screen.Beside.Line.all = beside;
    }

    default void held(HeldBlock held) {
        HeldBlock.Line.all = held;
    }

    void block(BlockSpec spec);

    void item(ItemSpec spec);

    default void recipes(com.lumina.bridge.recipe.RecipePage page) {
        com.lumina.bridge.recipe.RecipeShelf.PAGES.add(page);
    }

    /** Crystals another mod may grow, by their names: a seed of each, (name)_growth_seed, and the pure crystal it becomes, pure_(name)_crystal. Only where that mod is. */
    default void grown(String... crystals) {
    }

    /** A page a player opens from the game's video settings; its words are never heard by a server. */
    default void videoPage(String title, java.util.function.Supplier<com.lumina.bridge.screen.Page> page) {
        com.lumina.bridge.look.VideoPage.title = title;
        com.lumina.bridge.look.VideoPage.page = page;
    }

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

    /** One that more words may follow. */
    default void typed(String words, Typed run) {
    }
}
