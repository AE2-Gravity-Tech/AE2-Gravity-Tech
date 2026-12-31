package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.factory.Amounts;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;

import java.util.ArrayList;
import java.util.List;

/**
 * The pattern assembly's screen as the player sees it. A pattern the machine has no recipe for wears a triangle, and its place says so. At the right, what
 * the assembly holds: the materials of its orders, with a button to give them back, and what waits to go into the network.
 */
final class PatternAssemblyView implements View {
    static final int TEXT = 0xFF413F54, WARN = 0xFF8A3E00, HANDLE = 0xFF878FA5;
    static final String GUI = "gui.ae2_gvt.pattern_assembly.";
    /** The two lists at the right: the materials above, what goes back to the network below. */
    private static final int COLUMNS = 4, ROWS = 4, LIST_X = 185, BAR_X = 261, BAR_H = 71;
    private static final int[] LIST_Y = {18, 109};
    private static final int BUTTON_X = 254, BUTTON_Y = 4, BUTTON = 11;

    private Controls controls;
    private Data shown = new Data();
    private final int[] scroll = new int[2];
    private int mouseX, mouseY;

    @Override
    public void opened(Controls controls) {
        this.controls = controls;
    }

    @Override
    public void update(Data shown) {
        this.shown = shown;
    }

    private DataList list(int which) {
        return shown.getList(which == 0 ? PatternAssemblyPanel.MATERIALS : PatternAssemblyPanel.RETURNING);
    }

    private int lastRow(int which) {
        return Math.max(0, (list(which).size() + COLUMNS - 1) / COLUMNS - ROWS);
    }

    private boolean overButton(int x, int y) {
        return x >= BUTTON_X && x < BUTTON_X + BUTTON && y >= BUTTON_Y && y < BUTTON_Y + BUTTON;
    }

    @Override
    public void draw(Canvas canvas) {
        String texture = PatternAssemblyPanel.SCREEN.texture(), state = shown.getString(PatternAssemblyPanel.STATE);
        canvas.text(Text.of("block.ae2_gvt.pattern_assembly"), 8, 6, TEXT);
        if (!state.isEmpty())
            canvas.text(Text.of(GUI + state), 8, 17, state.equals("ready") ? TEXT : WARN);
        canvas.text(Text.of(GUI + "materials"), LIST_X, 6, TEXT);
        canvas.text(Text.of(GUI + "returning"), LIST_X, 97, TEXT);
        canvas.image(texture, 512, BUTTON_X, BUTTON_Y, BUTTON, BUTTON, 20, list(0).size() == 0 ? 224 : overButton(mouseX, mouseY) ? 212 : 200);
        for (int which = 0; which < 2; which++) {
            int range = lastRow(which), handle = range == 0 ? BAR_H : Math.max(8, BAR_H * ROWS / (range + ROWS));
            scroll[which] = Math.min(scroll[which], range);
            canvas.fill(BAR_X, LIST_Y[which] + (range == 0 ? 0 : (BAR_H - handle) * scroll[which] / range), 4, handle, HANDLE);
            each(which, (key, amount, x, y) -> canvas.key(key, x, y, 16));
        }
    }

    private interface Place {
        void at(Key key, long amount, int x, int y);
    }

    private void each(int which, Place place) {
        DataList list = list(which);
        for (int i = 0; i < COLUMNS * ROWS && scroll[which] * COLUMNS + i < list.size(); i++) {
            Data data = list.getData(scroll[which] * COLUMNS + i);
            Key key = controls.read(data.getData("key"));
            if (key != null)
                place.at(key, data.getLong("amount"), LIST_X + i % COLUMNS * 18, LIST_Y[which] + i / COLUMNS * 18);
        }
    }

    @Override
    public void drawOver(Canvas canvas) {
        for (int which = 0; which < 2; which++)
            each(which, (key, amount, x, y) -> canvas.amount(Amounts.brief(key, amount), x, y));
        for (int i = 0; i < PatternAssembly.SLOTS; i++)
            if (isUnknown(i))
                canvas.image(PatternAssemblyPanel.SCREEN.texture(), 512, 8 + i % 9 * 18 + 3, 30 + i / 9 * 18 + 9, 13, 7, 0, 200);
    }

    private boolean isUnknown(int slot) {
        return (shown.getLong(PatternAssemblyPanel.UNKNOWN) >> slot & 1) != 0;
    }

    private int listAt(int x, int y) {
        for (int which = 0; which < 2; which++)
            if (x >= LIST_X && x < BAR_X + 5 && y >= LIST_Y[which] && y < LIST_Y[which] + BAR_H)
                return which;
        return -1;
    }

    @Override
    public List<Text> hint(int x, int y) {
        mouseX = x;
        mouseY = y;
        if (overButton(x, y))
            return List.of(Text.of(GUI + "return"), Text.of(GUI + "return.hint"));
        List<Text> hint = new ArrayList<>();
        if (listAt(x, y) >= 0)
            each(listAt(x, y), (key, amount, left, top) -> {
                if (x >= left && x < left + 16 && y >= top && y < top + 16)
                    hint.addAll(Amounts.hint(key, amount));
            });
        int column = Math.floorDiv(x - 8, 18), row = Math.floorDiv(y - 30, 18);
        if (column >= 0 && column < 9 && row >= 0 && row < 4 && isUnknown(row * 9 + column))
            hint.add(Text.of(GUI + "unknown"));
        return hint;
    }

    @Override
    public boolean clicked(int x, int y, int button) {
        if (button != 0 || !overButton(x, y))
            return false;
        if (list(0).size() > 0)
            controls.act(PatternAssemblyPanel.RETURN, 0);
        return true;
    }

    @Override
    public boolean wheel(int x, int y, int up) {
        int which = listAt(x, y);
        if (which >= 0)
            scroll[which] = Math.max(0, Math.min(lastRow(which), scroll[which] - up));
        return which >= 0;
    }
}
