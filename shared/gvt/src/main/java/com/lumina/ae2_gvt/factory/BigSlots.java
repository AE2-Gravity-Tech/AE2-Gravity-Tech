package com.lumina.ae2_gvt.factory;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.View;

import java.util.List;

/**
 * Slots of a {@link Holding} on a screen. The game's own slots cannot show more than a stack, so these are drawn, and a click is told to the server: with
 * nothing on the mouse it takes a stack (right: half of one; with shift into the player's slots), else it puts all of it in (right: one).
 */
final class BigSlots {
    private static final int STEP = 18, SIZE = 16, UNDER = 0x80FFFFFF;
    private static final int RIGHT = 1 << 8, SHIFT = 1 << 9;

    private final String name;
    private final int left, top, columns, size;
    private View.Controls controls;
    private DataList shown = new DataList();

    BigSlots(String name, int left, int top, int columns, int size) {
        this.name = name;
        this.left = left;
        this.top = top;
        this.columns = columns;
        this.size = size;
    }

    // ── on the player's computer ──

    void opened(View.Controls controls) {
        this.controls = controls;
    }

    void update(Data shown) {
        this.shown = shown.getList(name);
    }

    private int x(int slot) {
        return left + slot % columns * STEP;
    }

    private int y(int slot) {
        return top + slot / columns * STEP;
    }

    int at(int x, int y) {
        for (int i = 0; i < size; i++)
            if (x >= x(i) && x < x(i) + SIZE && y >= y(i) && y < y(i) + SIZE)
                return i;
        return -1;
    }

    private Key key(int slot) {
        return controls.read(shown.getData(slot).getData("key"));
    }

    void draw(Canvas canvas) {
        for (int i = 0; i < size; i++) {
            Key key = key(i);
            if (key != null)
                canvas.key(key, x(i), y(i), SIZE);
        }
    }

    void drawOver(Canvas canvas, int mouseX, int mouseY) {
        for (int i = 0; i < size; i++) {
            Key key = key(i);
            if (key != null && shown.getData(i).getLong("amount") > 1)
                canvas.amount(Amounts.brief(key, shown.getData(i).getLong("amount")), x(i), y(i));
        }
        int under = at(mouseX, mouseY);
        if (under >= 0)
            canvas.fill(x(under), y(under), SIZE, SIZE, UNDER);
    }

    boolean clicked(int x, int y, int button) {
        int slot = at(x, y);
        if (slot < 0 || button > 1)
            return false;
        controls.act(name, slot | (button == 1 ? RIGHT : 0) | (controls.isShiftDown() ? SHIFT : 0));
        return true;
    }

    List<Text> hint(int x, int y) {
        int slot = at(x, y);
        Key key = slot < 0 ? null : key(slot);
        return key == null ? List.of() : Amounts.hint(key, shown.getData(slot).getLong("amount"));
    }

    // ── on the server ──

    /** @param puts the player may put things in, not only take them */
    static void clicked(Player player, Holding slots, int value, boolean puts) {
        int slot = value & 0xFF;
        boolean right = (value & RIGHT) != 0;
        if (value < 0 || slot >= slots.size())
            return;
        Key held = player.holding();
        if (held != null) {
            if (puts)
                player.letGo((int) slots.insert(slot, held, right ? 1 : player.holdingCount(), false));
            return;
        }
        Key key = slots.key(slot);
        if (key == null || key.kind() != Key.Kind.ITEM)
            return;
        int count = (int) Math.min(key.stackLimit(), slots.amount(slot));
        if (right)
            count = (count + 1) / 2;
        if ((value & SHIFT) != 0) {
            slots.extract(slot, player.store(key, count), false);
        } else {
            slots.extract(slot, count, false);
            player.hold(key, count);
        }
    }
}
