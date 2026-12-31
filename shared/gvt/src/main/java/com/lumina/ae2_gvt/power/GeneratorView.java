package com.lumina.ae2_gvt.power;

import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** A generator's screen as the player sees it: what it makes and what it burns. */
final class GeneratorView implements View {
    private static final String GUI = "gui.ae2_gvt.generator.";
    private static final int TEXT = 0xFF413F54, LEFT = 8, WIDE = 160;
    /** Either of the two: one in each corner. */
    private static final List<String> EITHER = List.of("###.....", "###.....", "###.....", "........", "........", ".....###", ".....#.#", ".....###");

    private Data shown = new Data();

    private boolean is(Generator.Kind kind) {
        return shown.contains(GeneratorPanel.KIND) && shown.getInt(GeneratorPanel.KIND) == kind.ordinal();
    }

    private int take() {
        return shown.getInt(GeneratorPanel.TAKE);
    }

    @Override
    public void opened(Controls controls) {
        controls.button(new Button() {
            @Override
            public boolean isThere() {
                return is(Generator.Kind.GRAVITON);
            }

            @Override
            public List<String> icon() {
                return take() == 0 ? EITHER : List.of();
            }

            @Override
            public @Nullable Key thing() {
                return take() == 0 ? null : take() == 1 ? Gravitons.graviton() : Gravitons.antigraviton();
            }

            @Override
            public List<Text> hint() {
                return List.of(Text.of(GUI + "take"), Text.of(GUI + "take." + take()));
            }

            @Override
            public void pressed() {
                controls.act(GeneratorPanel.TAKE, take() + 1);
            }
        });
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
    }

    @Override
    public void draw(Canvas canvas) {
        if (!shown.contains(GeneratorPanel.KIND))
            return;
        Generator.Kind kind = Generator.Kind.values()[shown.getInt(GeneratorPanel.KIND)];
        canvas.text(Text.of("block.ae2_gvt." + kind.id), LEFT, 6, WIDE, TEXT);
        long output = shown.getLong(GeneratorPanel.OUTPUT);
        canvas.text(output > 0 ? Text.of(GUI + "output", String.format("%,d", output)) : Text.of(GUI + "idle"), LEFT, 20, WIDE, TEXT);
        if (kind == Generator.Kind.CRYSTAL)
            canvas.text(Text.of(GUI + "burn", String.format(Locale.ROOT, "%.1f", shown.getInt(GeneratorPanel.BURN) / (double) Generator.TICKS)), LEFT, 52, WIDE, TEXT);
        else if (kind == Generator.Kind.ACCRETION)
            canvas.text(Text.of(GUI + "holes", shown.getInt(GeneratorPanel.HOLES)), LEFT, 34, WIDE, TEXT);
    }
}
