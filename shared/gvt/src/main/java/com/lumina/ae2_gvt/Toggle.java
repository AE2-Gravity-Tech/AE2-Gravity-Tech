package com.lumina.ae2_gvt;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Window;

/** A switch that says what it is: on is filled, its knob to the right; off is hollow, its knob to the left; and the word stands in it. */
public final class Toggle {
    public static final int WIDE = 36, HIGH = 12;
    private static final int KNOB = 10, EDGE = 0xFF413F54, ON = 0xFF2F6FB0, WORD_ON = 0xFFFFFFFF, OFF = 0xFFE4E4EA, WORD_OFF = 0xFF77788C, KNOB_ON = 0xFFF2F2F2, KNOB_OFF = 0xFF9A9CAE;

    private Toggle() {
    }

    public static void draw(Brush g, Window window, int x, int y, boolean on) {
        g.fill(x, y, WIDE, HIGH, EDGE);
        g.fill(x + 1, y + 1, WIDE - 2, HIGH - 2, on ? ON : OFF);
        g.fill(on ? x + WIDE - 1 - KNOB : x + 1, y + 1, KNOB, HIGH - 2, on ? KNOB_ON : KNOB_OFF);
        g.fill(on ? x + WIDE - 2 - KNOB : x + 1 + KNOB, y + 1, 1, HIGH - 2, EDGE);
        String word = window.words(Text.of("gui.twinstar.requests." + (on ? "on" : "off")));
        int from = on ? x + 1 : x + 2 + KNOB;
        g.text(word, from + (WIDE - 3 - KNOB - window.width(word) + 1) / 2, y + 2, on ? WORD_ON : WORD_OFF);
    }
}
