package com.lumina.ae2_gvt.client.screen;

import java.util.function.IntConsumer;

import appeng.client.gui.widgets.AETextField;
import com.lumina.corelib.util.AmountParser;

/** Typed alternative to the slot and distance steppers. Only valid edits reach the menu. */
final class SmallAmountField {
    private final AETextField field;
    private final int min;
    private final int max;
    private int value;

    SmallAmountField(AETextField field, int value, int min, int max, IntConsumer changed) {
        this.field = field;
        this.min = min;
        this.max = max;
        this.value = value;
        field.setMaxLength(200);
        field.setBordered(false);
        field.setTextColor(0x404040);
        field.setValue(Integer.toString(value));
        field.setResponder(text -> {
            var parsed = AmountParser.parseUnits(text, 1, min, max);
            field.setTextColor(parsed.isPresent() ? 0x404040 : 0xCC2020);
            if (parsed.isPresent() && parsed.getAsLong() != this.value) {
                this.value = (int) parsed.getAsLong();
                changed.accept(this.value);
            }
        });
    }

    void move(int by) {
        field.setValue(Integer.toString(Math.max(min, Math.min(max, value + by))));
    }

    void setVisible(boolean visible) {
        field.visible = visible;
        if (!visible)
            field.setFocused(false);
    }
}
