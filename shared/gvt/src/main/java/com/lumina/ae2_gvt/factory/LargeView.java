package com.lumina.ae2_gvt.factory;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * The large factory's screen as the player sees it: a card for each of the four lines round the black hole, a stream of matter lit from the card to the hole while
 * it works, and the totals. Top right: the parallel, set with less and more; its place says what it costs.
 */
final class LargeView implements View {
    private static final String GUI = "gui.ae2_gvt.large_factory.";
    private static final int TEXT = 0xFF413F54, WARN = 0xFF8A3E00;
    private static final int[] CARD_X = {6, 154, 6, 154}, CARD_Y = {18, 18, 75, 75};
    private static final int CARD_W = 96, CARD_H = 55, STRIP_Y = 133, STRIP_H = 17, HOLE_X = 105, HOLE_Y = 19, HALF_HOLE_W = 23;
    /** The first row of the upper and of the lower streams, and how many they have. */
    private static final int UPPER_STREAM = 25, LOWER_STREAM = 62, STREAM_ROWS = 22;
    private static final int LESS_X = 231, MORE_X = 241, BUTTON_Y = 5, BUTTON = 9, PARALLEL_X = 227, PARALLEL_W = 100;
    /** Steps of a click with shift: after so many the next ones cost twice as much. */
    private static final int MANY = Parallel.block();

    private Controls controls;
    private Data shown = new Data();
    private int mouseX, mouseY;

    @Override
    public void opened(Controls controls) {
        this.controls = controls;
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
    }

    private Data line(int line) {
        return shown.getList(LargePanel.LINES).getData(line);
    }

    private int steps() {
        return shown.getInt(LargePanel.STEPS);
    }

    private boolean isFormed() {
        return shown.getBoolean(LargePanel.FORMED);
    }

    private static Text parallel(int steps) {
        return Text.of(GUI + "parallel", steps < 63 ? digits(Parallel.runs(steps)) : String.format(Locale.ROOT, "%.2E", new BigDecimal(Parallel.exact(steps))).replace("E+", "E"));
    }

    /** All the digits as long as they fit. */
    private static String digits(long amount) {
        return amount < 100_000_000 ? Long.toString(amount) : Amounts.brief(amount);
    }

    @Override
    public void draw(Canvas canvas) {
        String texture = LargePanel.SCREEN.texture();
        canvas.text(Text.of("block.ae2_gvt.large_gravity_factory"), 8, 6, 112, TEXT);
        if (shown.getList(LargePanel.LINES).size() == 0)
            return;     // nothing told yet
        int busy = 0;
        for (int i = 0; i < LargeFactory.LINES; i++) {
            if (line(i).contains("key")) {
                busy++;
                int left = i % 2 == 0 ? 0 : HALF_HOLE_W, top = i < 2 ? UPPER_STREAM : LOWER_STREAM;
                canvas.image(texture, 512, HOLE_X + left, HOLE_Y + top, HALF_HOLE_W, STREAM_ROWS, 400 + left, top);
            }
            card(canvas, CARD_X[i], CARD_Y[i], line(i));
        }
        if (!isFormed()) {
            right(canvas, Text.of(GUI + "unformed"), 250, 6, 130, WARN);
        } else {
            right(canvas, parallel(steps()), PARALLEL_X, 6, PARALLEL_W, TEXT);
            button(canvas, LESS_X, 400, steps() > 0);
            button(canvas, MORE_X, 410, steps() < Parallel.last());
            if (!shown.getBoolean(LargePanel.CONNECTED)) {
                canvas.text(Text.of(GUI + "unconnected"), 10, 138, 236, WARN);
                return;
            }
        }
        canvas.text(Text.of(GUI + "power", Amounts.brief(shown.getLong(LargePanel.POWER))), 10, 138, 90, TEXT);
        canvas.text(Text.of(GUI + "per_minute", Amounts.brief(shown.getLong(LargePanel.PER_MINUTE))), 106, 138, 80, TEXT);
        right(canvas, Text.of(GUI + "lines", busy, LargeFactory.LINES), 246, 138, 54, TEXT);
    }

    private void card(Canvas canvas, int x, int y, Data line) {
        Key made = line.contains("key") ? controls.read(line.getData("key")) : null;
        if (made == null) {
            canvas.text(Text.of(GUI + "idle"), x + 24, y + 4, 69, TEXT);
            return;
        }
        canvas.key(made, x + 4, y + 4, 16);
        canvas.text(Text.of("%s", made), x + 24, y + 4, 69, TEXT);
        canvas.text(Text.plain("×" + digits(line.getLong("amount"))), x + 24, y + 14, 69, TEXT);
        canvas.text(Text.plain(Amounts.brief(line.getLong(LargePanel.ENERGY)) + " FE"), x + 4, y + 25, 88, TEXT);
        int row = y + 35;
        if (line.getLong(LargePanel.GRAVITONS) > 0) {
            canvas.text(Text.of("%s %s", Text.of("item.ae2_gvt.graviton"), digits(line.getLong(LargePanel.GRAVITONS))), x + 4, row, 88, TEXT);
            row += 10;
        }
        if (line.getLong(LargePanel.ANTIGRAVITONS) > 0)
            canvas.text(Text.of("%s %s", Text.of("item.ae2_gvt.antigraviton"), digits(line.getLong(LargePanel.ANTIGRAVITONS))), x + 4, row, 88, TEXT);
    }

    private static void right(Canvas canvas, Text text, int right, int y, int width, int colour) {
        canvas.text(text, right - Math.min(width, canvas.width(text)), y, width, colour);
    }

    private void button(Canvas canvas, int x, int u, boolean on) {
        canvas.image(LargePanel.SCREEN.texture(), 512, x, BUTTON_Y, BUTTON, BUTTON, u, !on ? 120 : inside(mouseX, mouseY, x, BUTTON_Y, BUTTON, BUTTON) ? 110 : 100);
    }

    private static boolean inside(int x, int y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    @Override
    public List<Text> hint(int x, int y) {
        mouseX = x;
        mouseY = y;
        if (isFormed() && inside(x, y, PARALLEL_X - PARALLEL_W, 4, MORE_X + BUTTON - PARALLEL_X + PARALLEL_W, 11)) {
            String cost = Amounts.exact(Parallel.cost(steps()));
            return List.of(parallel(steps()), Text.of(GUI + "parallel.cost", cost, cost), Text.of(GUI + "parallel.next", Amounts.exact(Parallel.costOfStep(steps() + 1))),
                    Text.of(GUI + "parallel.hint", Parallel.block()));
        }
        for (int i = 0; i < LargeFactory.LINES; i++) {
            Key made = inside(x, y, CARD_X[i], CARD_Y[i], CARD_W, CARD_H) && line(i).contains("key") ? controls.read(line(i).getData("key")) : null;
            if (made != null)
                return Amounts.hint(made, line(i).getLong("amount"));
        }
        if (isFormed() && !shown.getBoolean(LargePanel.CONNECTED) && inside(x, y, 6, STRIP_Y, 244, STRIP_H))
            return List.of(Text.of(GUI + "connect"));
        return List.of();
    }

    @Override
    public boolean clicked(int x, int y, int button) {
        int by = button != 0 || !isFormed() ? 0 : inside(x, y, MORE_X, BUTTON_Y, BUTTON, BUTTON) ? 1 : inside(x, y, LESS_X, BUTTON_Y, BUTTON, BUTTON) ? -1 : 0;
        if (by == 0)
            return false;
        controls.act(LargePanel.STEPS, Math.max(0, Math.min(Parallel.last(), steps() + by * (controls.isShiftDown() ? MANY : 1))));
        return true;
    }
}
