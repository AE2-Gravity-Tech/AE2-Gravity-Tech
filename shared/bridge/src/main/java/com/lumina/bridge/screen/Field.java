package com.lumina.bridge.screen;

import java.util.function.Predicate;

/** A line to type into. */
public final class Field {
    private static final int TEXT = 0xFFEEF0F3, DIM = 0xFFA9AEB9, MARK = 0xFF3D5F94, BLINK_MS = 500;

    private final Window window;
    private final int most;
    private final String hint;
    private final Predicate<String> allowed;
    private String text = "";
    private int at, first;
    private boolean focused, all;

    /**
     * @param hint    shown while nothing is typed
     * @param allowed what the whole line may be
     */
    public Field(Window window, int most, String hint, Predicate<String> allowed) {
        this.window = window;
        this.most = most;
        this.hint = hint;
        this.allowed = allowed;
    }

    public String text() {
        return text;
    }

    /** With all of it marked, so that typing replaces it. */
    public void text(String now) {
        text = now;
        at = now.length();
        first = 0;
        all = !now.isEmpty();
    }

    public boolean isFocused() {
        return focused;
    }

    public void focus(boolean on) {
        focused = on;
        if (!on)
            all = false;
    }

    private void change(String now, int to) {
        if (now.length() > most || !allowed.test(now))
            return;
        text = now;
        at = to;
        all = false;
    }

    public void typed(String what) {
        String kept = what.replaceAll("[\\p{Cntrl}§]", "");
        if (kept.isEmpty())
            return;
        if (all)
            change(kept, kept.length());
        else
            change(text.substring(0, at) + kept + text.substring(at), at + kept.length());
    }

    /** True when the key was for it. */
    public boolean pressed(Page.Press key) {
        switch (key) {
            case BACKSPACE -> {
                if (all)
                    change("", 0);
                else if (at > 0)
                    change(text.substring(0, step(-1)) + text.substring(at), step(-1));
            }
            case DELETE -> {
                if (all)
                    change("", 0);
                else if (at < text.length())
                    change(text.substring(0, at) + text.substring(step(1)), at);
            }
            case LEFT -> move(all ? 0 : step(-1));
            case RIGHT -> move(all ? text.length() : step(1));
            case HOME -> move(0);
            case END -> move(text.length());
            case SELECT_ALL -> all = !text.isEmpty();
            case COPY, CUT -> {
                window.clipboard(text);
                if (key == Page.Press.CUT)
                    change("", 0);
            }
            case PASTE -> typed(window.clipboard());
            default -> {
                return false;
            }
        }
        return true;
    }

    /** One character on: some are two of Java's. */
    private int step(int by) {
        int to = Math.max(0, Math.min(text.length(), at + by));
        return to > 0 && to < text.length() && Character.isLowSurrogate(text.charAt(to)) && Character.isHighSurrogate(text.charAt(to - 1)) ? to + by : to;
    }

    private void move(int to) {
        at = to;
        all = false;
    }

    /** @param x from its left edge, after a press on it */
    public void pressedAt(double x) {
        int to = first;
        while (to < text.length() && window.width(text.substring(first, to + 1)) <= x + 2)
            to++;
        move(to);
    }

    public void draw(Brush brush, int left, int top, int width) {
        if (text.isEmpty() && !focused) {
            brush.text(window.cut(hint, width), left, top, DIM);
            return;
        }
        first = Math.min(first, at);
        while (first < at && window.width(text.substring(first, at)) > width - 2)
            first++;
        int last = text.length();
        while (last > at && window.width(text.substring(first, last)) > width)
            last--;
        String seen = text.substring(first, last);
        if (all && focused)
            brush.fill(left - 1, top - 1, window.width(seen) + 2, 10, MARK);
        brush.text(seen, left, top, TEXT);
        if (focused && System.currentTimeMillis() / BLINK_MS % 2 == 0)
            brush.fill(left + window.width(text.substring(first, at)), top - 1, 1, 10, TEXT);
    }
}
