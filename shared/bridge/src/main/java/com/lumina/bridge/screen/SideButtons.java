package com.lumina.bridge.screen;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;

/** The buttons of a {@link View} on a screen that is not ours: the version says where each goes; there is room for four. */
public final class SideButtons implements View.Controls {
    private static final int SIZE = 16;

    /** The upper left corner of a button's 16 by 16. */
    public record Spot(int left, int top) {
    }

    private final View view;
    private final List<Spot> spots;
    private final ObjIntConsumer<String> act;
    private final BooleanSupplier shift;
    private final Function<Data, @Nullable Key> read;
    private final List<View.Button> buttons = new ArrayList<>();

    /** The others are as {@link OpenView}'s. */
    public SideButtons(View view, List<Spot> spots, ObjIntConsumer<String> act, BooleanSupplier shift, Function<Data, @Nullable Key> read) {
        this.view = view;
        this.spots = spots;
        this.act = act;
        this.shift = shift;
        this.read = read;
        view.opened(this);
    }

    @Override
    public void act(String what, int value) {
        act.accept(what, value);
    }

    @Override
    public void button(View.Button button) {
        if (buttons.size() == spots.size())
            throw new IllegalStateException("no place for another button");
        buttons.add(button);
    }

    @Override
    public View.Scroll scroll(int left, int top, int height) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void slots(String name, int there) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isShiftDown() {
        return shift.getAsBoolean();
    }

    @Override
    public @Nullable Key read(Data key) {
        return key.size() == 0 ? null : read.apply(key);
    }

    // ── for the version's screen; places are from the same corner as the spots ──

    /** Before each frame. */
    public void update(Data shown) {
        view.update(shown);
    }

    public void draw(Canvas canvas, int mouseX, int mouseY) {
        int under = at(mouseX, mouseY);
        for (int i = 0; i < buttons.size(); i++)
            draw(canvas, buttons.get(i), spots.get(i).left, spots.get(i).top, i == under);
    }

    static void draw(Canvas canvas, View.Button button, int left, int top, boolean under) {
        if (button.isSlot()) {
            Key thing = button.thing();
            if (thing != null)
                canvas.key(thing, left, top, SIZE);
            else {      // two thick and of an even length, to be in the middle
                canvas.fill(left + 4, top + 7, 8, 2, 0x50202040);
                canvas.fill(left + 7, top + 4, 2, 8, 0x50202040);
            }
            if (under)
                canvas.fill(left, top, SIZE, SIZE, 0x60FFFFFF);
            return;
        }
        face(canvas, button.icon(), left, top, under);
        String label = button.label();
        if (label != null)
            canvas.text(Text.plain(label), left + (SIZE - canvas.width(Text.plain(label))) / 2 + 1, top + 4, 0xFFDEDEEA);
        Key thing = button.thing();
        if (thing != null)
            canvas.key(thing, left + 2, top + 2, SIZE - 4);
    }

    /** One without words, as all of ours look. */
    public static void face(Canvas canvas, List<String> icon, int left, int top, boolean under) {
        canvas.fill(left, top, SIZE, SIZE, under ? 0xFFA082F0 : 0xFF4E4474);
        canvas.fill(left + 1, top + 1, SIZE - 2, SIZE - 2, under ? 0xFF2C2642 : 0xFF1E1C2C);
        for (int row = 0; row < icon.size(); row++)
            for (int column = 0; column < icon.get(row).length(); column++)
                if (icon.get(row).charAt(column) == '#')
                    canvas.fill(left + 4 + column, top + 4 + row, 1, 1, 0xFFDEDEEA);
    }

    /** Empty while the mouse is on none. */
    public List<Text> hint(int mouseX, int mouseY) {
        int at = at(mouseX, mouseY);
        return at < 0 ? List.of() : buttons.get(at).hint();
    }

    /** @param mouse 0 left, 1 right; true when one was meant */
    public boolean clicked(double x, double y, int mouse) {
        int at = at((int) Math.floor(x), (int) Math.floor(y));
        if (at < 0)
            return false;
        if (mouse == 0)
            buttons.get(at).pressed();
        else if (mouse == 1)
            buttons.get(at).pressedBack();
        return true;
    }

    public boolean isButton(double x, double y) {
        return at((int) Math.floor(x), (int) Math.floor(y)) >= 0;
    }

    private int at(int x, int y) {
        for (int i = 0; i < buttons.size(); i++)
            if (x >= spots.get(i).left && x < spots.get(i).left + SIZE && y >= spots.get(i).top && y < spots.get(i).top + SIZE)
                return i;
        return -1;
    }
}
