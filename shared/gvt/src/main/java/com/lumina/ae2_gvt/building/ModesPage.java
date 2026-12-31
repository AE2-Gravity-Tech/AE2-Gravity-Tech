package com.lumina.ae2_gvt.building;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;

/** The builder's modes, each with a switch. */
final class ModesPage implements Page {
    private static final int EDGE = 0xFF413F54, PLATE = 0xFFC9CAD6, SHINE = 0xFFF2F2F2, BUTTON = 0xFFADB0C4, HOT = 0xFFD5D8EC, DARK = 0xFF14141A;
    private static final int WIDE = 170, ROW = 22, TOP = 24, SWITCH = 24;
    private Window window;
    private int modes, left, top;

    @Override
    public void opened(Window window) {
        this.window = window;
    }

    @Override
    public void told(Data said) {
        modes = said.getInt(Builder.MODE);
    }

    private static void box(Brush g, int x, int y, int width, int height, int inside) {
        g.fill(x, y, width, height, EDGE);
        g.fill(x + 1, y + 1, width - 2, height - 2, inside);
    }

    private int row(double x, double y) {
        double my = y - top - TOP;
        return x < left + 8 || x >= left + WIDE - 8 || my < 0 || my >= ROW * Builder.MODES.length ? -1 : (int) (my / ROW);
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        int high = TOP + ROW * Builder.MODES.length + 8;
        left = (window.width() - WIDE) / 2;
        top = (window.height() - high) / 2;
        g.fill(0, 0, window.width(), window.height(), 0xA0101010);
        g.to(left, top, 1);
        box(g, 0, 0, WIDE, high, SHINE);
        g.fill(2, 2, WIDE - 3, high - 3, PLATE);
        g.text(window.words(Text.of(Builder.SAYS + "modes")), 8, 9, EDGE);
        for (int i = 0; i < Builder.MODES.length; i++) {
            int y = TOP + i * ROW;
            boolean on = (modes & Builder.MODES[i]) != 0;
            box(g, 8, y, WIDE - 16, ROW - 2, row(mouseX, mouseY) == i ? HOT : SHINE);
            g.text(window.cut(window.words(Text.of(Builder.SAYS + "mode." + Builder.NAMES[i])), WIDE - SWITCH - 32), 14, y + 6, EDGE);
            // the knob to the right and a filled track: on
            int x = WIDE - 12 - SWITCH;
            box(g, x, y + 4, SWITCH, 12, on ? DARK : BUTTON);
            g.fill(on ? x + SWITCH - 11 : x + 1, y + 5, 10, 10, on ? SHINE : EDGE);
        }
        g.back();
    }

    @Override
    public void pressed(double x, double y, int button) {
        int row = row(x, y);
        if (row >= 0)
            window.tell(new Data().putInt(Builder.MODE, Builder.MODES[row]));
    }
}
