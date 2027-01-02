package com.lumina.twinstar.client.order;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Canvas;
import com.lumina.bridge.screen.Window;

/** For what draws on a {@link Canvas}, on a page. */
record BrushCanvas(Brush to, Window window) implements Canvas {
    private static final int SHEET = 256;

    @Override
    public void fill(int left, int top, int width, int height, int argb) {
        to.fill(left, top, width, height, argb);
    }

    @Override
    public void image(String texture, int left, int top, int width, int height, int u, int v) {
        image(texture, SHEET, left, top, width, height, u, v);
    }

    @Override
    public void image(String texture, int sheet, int left, int top, int width, int height, int u, int v) {
        to.picture(texture, left, top, width, height, u, v, width, height, sheet, SHEET);
    }

    @Override
    public void text(Text text, int left, int top, int argb) {
        to.text(window.words(text), left, top, argb);
    }

    @Override
    public int width(Text text) {
        return window.width(window.words(text));
    }

    @Override
    public void key(Key key, int left, int top, int size) {
        to.key(key, left, top, size);
    }

    @Override
    public void amount(String amount, int left, int top) {
        to.text(amount, left + 16 - window.width(amount), top + 8, 0xFFFFFFFF);
    }

    @Override
    public void text(Text text, int left, int top, int width, int argb) {
        to.text(window.cut(window.words(text), width), left, top, argb);
    }
}
