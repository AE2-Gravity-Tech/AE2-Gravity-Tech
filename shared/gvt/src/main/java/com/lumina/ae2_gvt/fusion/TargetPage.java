package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.Window;
import com.lumina.corelib.util.AmountParser;

import java.util.List;

/** Where the temperature is typed, or changed by steps, as AE2 has its priority. "5M" and sums are read, too. What is typed counts at once. */
final class TargetPage implements Page {
    private static final int EDGE = 0xFF413F54, PLATE = 0xFFC9CAD6, SHINE = 0xFFF2F2F2, BUTTON = 0xFFADB0C4, HOT = 0xFFD5D8EC, FIELD = 0xFF3C3E4E, WRONG = 0xFFB0601C;
    private static final int WIDE = 196, HIGH = 116, STEP_WIDE = 42, STEP_HIGH = 16, STEP_LEFT = 8, UP_Y = 24, FIELD_Y = 46, DOWN_Y = 66, OK_Y = 90, SMALL = 12;
    private static final int[] STEPS = {100, 1_000, 10_000, 100_000};

    private Window window;
    private Field field;
    private int left, top;
    private boolean known;

    @Override
    public void opened(Window window) {
        this.window = window;
        field = new Field(window, 24, "", text -> true);
        field.focus(true);
        window.typing(true);
    }

    @Override
    public void told(Data said) {
        known = true;
        field.text(String.valueOf(said.getInt(TargetDesk.KELVIN)));
    }

    /** -1 for what is no temperature. */
    private int read() {
        return (int) AmountParser.parseUnits(field.text(), 1, (long) Plasma.ambient(), FusionController.HOTTEST).orElse(-1);
    }

    private void send() {
        if (known && read() >= 0)
            window.tell(new Data().putInt(TargetDesk.KELVIN, read()));
    }

    private void step(int by) {
        long now = Math.max((long) Plasma.ambient(), read());
        // from the coldest up to round numbers
        long to = by > 0 && now == (long) Plasma.ambient() && by > now ? by : now + by;
        field.text(String.valueOf(Math.max((long) Plasma.ambient(), Math.min(FusionController.HOTTEST, to))));
        send();
    }

    private void back() {
        send();
        window.tell(new Data().putBoolean(TargetDesk.BACK, true));
    }

    @Override
    public boolean escaped() {
        back();
        return true;
    }

    private static boolean in(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private static int stepLeft(int i) {
        return STEP_LEFT + i * (STEP_WIDE + 4);
    }

    private void button(Brush g, String text, int x, int y, int width, int height, double mx, double my) {
        g.fill(x, y, width, height, EDGE);
        g.fill(x + 1, y + 1, width - 2, height - 2, SHINE);
        g.fill(x + 2, y + 2, width - 3, height - 3, in(mx, my, x, y, width, height) ? HOT : BUTTON);
        g.text(text, x + (width - window.width(text)) / 2.0, y + (height - 8) / 2.0, EDGE);
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        left = (window.width() - WIDE) / 2;
        top = (window.height() - HIGH) / 2;
        double mx = mouseX - left, my = mouseY - top;
        g.fill(0, 0, window.width(), window.height(), 0xC0101010);
        g.to(left, top, 1);
        g.fill(0, 0, WIDE, HIGH, EDGE);
        g.fill(1, 1, WIDE - 2, HIGH - 2, SHINE);
        g.fill(2, 2, WIDE - 3, HIGH - 3, PLATE);
        g.text(window.cut(window.words(Text.of("gui.ae2_gvt.fusion.cap")), WIDE - 32), 8, 8, EDGE);
        button(g, "×", WIDE - SMALL - 6, 5, SMALL, SMALL, mx, my);
        for (int i = 0; i < STEPS.length; i++) {
            button(g, "+" + name(i), stepLeft(i), UP_Y, STEP_WIDE, STEP_HIGH, mx, my);
            button(g, "-" + name(i), stepLeft(i), DOWN_Y, STEP_WIDE, STEP_HIGH, mx, my);
        }
        boolean wrong = known && read() < 0;
        g.fill(STEP_LEFT, FIELD_Y, WIDE - 2 * STEP_LEFT, 15, wrong ? WRONG : EDGE);
        g.fill(STEP_LEFT + 1, FIELD_Y + 1, WIDE - 2 * STEP_LEFT - 2, 13, FIELD);
        field.draw(g, STEP_LEFT + 5, FIELD_Y + 4, WIDE - 2 * STEP_LEFT - 22);
        g.text("K", WIDE - STEP_LEFT - 11, FIELD_Y + 4, SHINE);
        button(g, window.words(Text.of("gui.ae2_gvt.fusion.done")), WIDE - STEP_LEFT - 60, OK_Y, 60, STEP_HIGH, mx, my);
        if (!wrong)
            g.text(window.cut(window.words(Text.of("gui.ae2_gvt.fusion.in", Amounts.brief(Plasma.burntFor(read())))), WIDE - 80), STEP_LEFT, OK_Y + 4, EDGE);
        g.back();
        if (wrong && in(mx, my, STEP_LEFT, FIELD_Y, WIDE - 2 * STEP_LEFT, 15))
            g.tip(List.of(window.words(Text.of("gui.ae2_gvt.fusion.range", Amounts.exact((long) Plasma.ambient()), Amounts.exact(FusionController.HOTTEST)))), mouseX, mouseY);
    }

    private static String name(int i) {
        return STEPS[i] < 1000 ? String.valueOf(STEPS[i]) : STEPS[i] / 1000 + "K";
    }

    @Override
    public void pressed(double x, double y, int button) {
        double mx = x - left, my = y - top;
        if (button != 0)
            return;
        for (int i = 0; i < STEPS.length; i++) {
            if (in(mx, my, stepLeft(i), UP_Y, STEP_WIDE, STEP_HIGH))
                step(STEPS[i]);
            if (in(mx, my, stepLeft(i), DOWN_Y, STEP_WIDE, STEP_HIGH))
                step(-STEPS[i]);
        }
        if (in(mx, my, STEP_LEFT, FIELD_Y, WIDE - 2 * STEP_LEFT, 15))
            field.pressedAt(mx - STEP_LEFT - 5);
        else if (in(mx, my, WIDE - SMALL - 6, 5, SMALL, SMALL) || in(mx, my, WIDE - STEP_LEFT - 60, OK_Y, 60, STEP_HIGH))
            back();
    }

    @Override
    public void pressed(Press key) {
        if (key == Press.ENTER) {
            back();
        } else if (field.pressed(key)) {
            send();
        }
    }

    @Override
    public void typed(String text) {
        field.typed(text);
        send();
    }
}
