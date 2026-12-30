package com.lumina.bridge.screen;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;

/** A {@link View} with its buttons and scrollbar, the same in every version: a version's screen passes on the mouse and draws where it is told. */
public final class OpenView implements View.Controls {
    private static final int SIZE = 16, KNOB = 15, BAR = 12;

    private final ScreenSpec spec;
    private final View view;
    private final ObjIntConsumer<String> act;
    private final BooleanSupplier shift;
    private final List<View.Button> all = new ArrayList<>();
    /** those that are there now */
    private List<View.Button> buttons = List.of();
    private final Function<Data, @Nullable Key> read;
    private final Map<String, Integer> there = new HashMap<>();
    private Bar bar;
    private boolean dragging;

    /**
     * @param act   sends it to the {@link Panel}
     * @param shift the player holds that key
     * @param read  a thing from what the panel wrote of it
     */
    public OpenView(ScreenSpec spec, ObjIntConsumer<String> act, BooleanSupplier shift, Function<Data, @Nullable Key> read) {
        this.read = read;
        this.spec = spec;
        this.act = act;
        this.shift = shift;
        view = spec.view().get();
        view.opened(this);
    }

    private static final class Bar implements View.Scroll {
        final int left, top, height;
        int last, row;

        Bar(int left, int top, int height) {
            this.left = left;
            this.top = top;
            this.height = height;
        }

        @Override
        public void rows(int last) {
            this.last = Math.max(0, last);
            row = Math.min(row, this.last);
        }

        @Override
        public int row() {
            return row;
        }

        int knob() {
            return last == 0 ? 0 : (int) ((long) row * (height - KNOB) / last);
        }

        void to(double y) {
            row = (int) Math.round(Math.max(0, Math.min(1, (y - top - KNOB / 2.0) / (height - KNOB))) * last);
        }
    }

    // ── View.Controls ──

    @Override
    public void act(String what, int value) {
        act.accept(what, value);
    }

    @Override
    public void button(View.Button button) {
        all.add(button);
    }

    @Override
    public View.Scroll scroll(int left, int top, int height) {
        return bar = new Bar(left, top, height);
    }

    @Override
    public void slots(String name, int there) {
        this.there.put(name, there);
    }

    @Override
    public boolean isShiftDown() {
        return shift.getAsBoolean();
    }

    @Override
    public @Nullable Key read(Data key) {
        return key.size() == 0 ? null : read.apply(key);
    }

    // ── for the version's screen; places are from the screen's upper left corner ──

    /** Before each frame. */
    public void update(Data shown) {
        view.update(shown);
        buttons = all.stream().filter(View.Button::isThere).toList();
    }

    /** Whether the slot with that number in its block is to be seen. */
    public boolean isThere(String block, int slot) {
        return slot < there.getOrDefault(block, Integer.MAX_VALUE);
    }

    /** Under the items. */
    public void draw(Canvas canvas, int mouseX, int mouseY) {
        canvas.image(spec.texture(), 0, 0, spec.width(), spec.height(), 0, 0);
        view.draw(canvas);
        for (int i = 0; i < buttons.size(); i++) {
            boolean under = i == buttonAt(mouseX, mouseY);
            int left = buttonLeft(), top = buttonTop(i);
            canvas.fill(left, top, SIZE, SIZE, under ? 0xFFA082F0 : 0xFF4E4474);
            canvas.fill(left + 1, top + 1, SIZE - 2, SIZE - 2, under ? 0xFF2C2642 : 0xFF1E1C2C);
            List<String> icon = buttons.get(i).icon();
            for (int row = 0; row < icon.size(); row++)
                for (int column = 0; column < icon.get(row).length(); column++)
                    if (icon.get(row).charAt(column) == '#')
                        canvas.fill(left + 4 + column, top + 4 + row, 1, 1, 0xFFDEDEEA);
            String label = buttons.get(i).label();
            if (label != null)
                canvas.text(Text.plain(label), left + (SIZE - canvas.width(Text.plain(label))) / 2 + 1, top + 4, 0xFFDEDEEA);
            Key thing = buttons.get(i).thing();
            if (thing != null)
                canvas.key(thing, left + 2, top + 2, SIZE - 4);
        }
        if (bar != null) {
            int top = bar.top + bar.knob();
            boolean on = bar.last > 0;
            canvas.fill(bar.left, top, BAR, KNOB, on ? 0xFF413F54 : 0xFF8A8CA0);
            canvas.fill(bar.left + 1, top + 1, BAR - 2, KNOB - 2, on ? 0xFFDCDCE4 : 0xFFB4B6C6);
            for (int line = 4; line <= 10; line += 3)
                canvas.fill(bar.left + 3, top + line, BAR - 6, 1, on ? 0xFF8B8DA8 : 0xFFA0A2B6);
        }
    }

    public List<Text> hint(int mouseX, int mouseY) {
        int button = buttonAt(mouseX, mouseY);
        return button >= 0 ? buttons.get(button).hint() : view.hint(mouseX, mouseY);
    }

    /** @param mouse 0 left, 1 right; true when something here was meant */
    public boolean clicked(double x, double y, int mouse) {
        int button = buttonAt((int) Math.floor(x), (int) Math.floor(y));
        if (button >= 0) {
            if (mouse == 0)
                buttons.get(button).pressed();
            else if (mouse == 1)
                buttons.get(button).pressedBack();
            return true;
        }
        if (view.clicked((int) Math.floor(x), (int) Math.floor(y), mouse))
            return true;
        if (mouse != 0 || bar == null || x < bar.left || x >= bar.left + BAR || y < bar.top || y >= bar.top + bar.height)
            return false;
        dragging = true;
        bar.to(y);
        return true;
    }

    public boolean dragged(double y) {
        if (dragging)
            bar.to(y);
        return dragging;
    }

    public boolean released() {
        boolean was = dragging;
        dragging = false;
        return was;
    }

    /** @param up how far, away from the player */
    public boolean wheel(double x, double y, double up) {
        if (bar == null || bar.last == 0 || up == 0 || x < 0 || y < 0 || x >= spec.width() || y >= spec.height())
            return false;
        bar.row = Math.max(0, Math.min(bar.last, bar.row - (int) Math.signum(up)));
        return true;
    }

    /** A click here is not one beside the screen, which would drop what the mouse holds. */
    public boolean isButton(double x, double y) {
        return buttonAt((int) Math.floor(x), (int) Math.floor(y)) >= 0;
    }

    private static int buttonLeft() {
        return -SIZE - 2;
    }

    private static int buttonTop(int button) {
        return 6 + button * (SIZE + 2);
    }

    private int buttonAt(int x, int y) {
        for (int i = 0; i < buttons.size(); i++)
            if (x >= buttonLeft() && x < buttonLeft() + SIZE && y >= buttonTop(i) && y < buttonTop(i) + SIZE)
                return i;
        return -1;
    }
}
