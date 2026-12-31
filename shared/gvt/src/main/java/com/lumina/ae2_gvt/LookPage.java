package com.lumina.ae2_gvt;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;
import com.lumina.corelib.settings.Setting;

import java.util.List;

/** What a player chooses of the mod's looks on their own computer, from the game's video settings. No server has a say in it. */
final class LookPage implements Page {
    private static final int EDGE = 0xFF413F54, PLATE = 0xFFC9CAD6, SHINE = 0xFFF2F2F2, BUTTON = 0xFFADB0C4, HOT = 0xFFD5D8EC, DARK = 0xFF14141A;
    private static final int WIDE = 230, ROW = 22, TOP = 24, SWITCH = 24, LEVEL = 34;
    private static final String SAYS = "gui.ae2_gvt.video";

    private record Choice(String name, Setting setting, boolean levels) {
    }

    private static final List<Choice> ALL = List.of(new Choice("collector", Options.COLLECTOR, false), new Choice("hub", Options.HUB, false), new Choice("fusion", Options.FUSION, false),
            new Choice("collider", Options.COLLIDER, false), new Choice("hole_detail", Options.HOLE_DETAIL, true), new Choice("hub_detail", Options.HUB_DETAIL, true));
    private Window window;
    private int left, top;

    @Override
    public void opened(Window window) {
        this.window = window;
    }

    @Override
    public void told(Data said) {
    }

    private static void box(Brush g, int x, int y, int width, int height, int inside) {
        g.fill(x, y, width, height, EDGE);
        g.fill(x + 1, y + 1, width - 2, height - 2, inside);
    }

    private int row(double x, double y) {
        double my = y - top - TOP;
        return x < left + 8 || x >= left + WIDE - 8 || my < 0 || my >= ROW * ALL.size() ? -1 : (int) (my / ROW);
    }

    private String words(String key) {
        return window.words(Text.of(SAYS + key));
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        int high = TOP + ROW * ALL.size() + 8, over = row(mouseX, mouseY);
        left = (window.width() - WIDE) / 2;
        top = (window.height() - high) / 2;
        g.fill(0, 0, window.width(), window.height(), 0xC0101010);
        g.to(left, top, 1);
        box(g, 0, 0, WIDE, high, SHINE);
        g.fill(2, 2, WIDE - 3, high - 3, PLATE);
        g.text(words(""), 8, 9, EDGE);
        for (int i = 0; i < ALL.size(); i++) {
            Choice each = ALL.get(i);
            int y = TOP + i * ROW, right = WIDE - 12;
            box(g, 8, y, WIDE - 16, ROW - 2, over == i ? HOT : SHINE);
            g.text(window.cut(words("." + each.name), WIDE - 130), 14, y + 6, EDGE);
            if (each.levels) {
                // as many bars as the level is high, and its name
                int level = each.setting.number();
                for (int bar = 0; bar < 3; bar++)
                    g.fill(right - 12 + bar * 4, y + 13 - bar * 3, 3, 3 + bar * 3, bar <= level ? DARK : BUTTON);
                String name = words(".level." + level);
                g.text(name, right - LEVEL + 14 - window.width(name), y + 6, EDGE);
            } else {
                boolean on = each.setting.on();
                box(g, right - SWITCH, y + 4, SWITCH, 12, on ? DARK : BUTTON);
                g.fill(on ? right - 11 : right - SWITCH + 1, y + 5, 10, 10, on ? SHINE : EDGE);
            }
        }
        g.back();
        if (over >= 0 && window.hasWords(SAYS + "." + ALL.get(over).name + ".hint"))
            g.tip(List.of(words("." + ALL.get(over).name + ".hint")), mouseX, mouseY);
    }

    @Override
    public void pressed(double x, double y, int button) {
        int row = row(x, y);
        if (row < 0)
            return;
        Choice each = ALL.get(row);
        if (each.levels)
            each.setting.set((each.setting.number() + (button == 1 ? 2 : 1)) % 3);
        else
            each.setting.set(!each.setting.on());
    }
}
