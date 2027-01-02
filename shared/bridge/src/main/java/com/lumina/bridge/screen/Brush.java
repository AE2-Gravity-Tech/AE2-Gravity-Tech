package com.lumina.bridge.screen;

import com.lumina.bridge.key.Key;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Drawing on a {@link Page}, one over the other in the order it is done. It can be moved and scaled; the version only draws where it is told, in the
 * window's own units. Colours are ARGB.
 */
public final class Brush {
    /** What a version draws. */
    public interface Surface {
        void fill(double left, double top, double right, double bottom, int argb);

        /** Without a shadow. */
        void text(String text, double left, double top, double scale, int argb);

        /** A straight line of any slope. */
        void line(double x1, double y1, double x2, double y2, double width, int argb);

        /** A piece of a picture ("twinstar:textures/gui/inset.png"), stretched; in pixels of it, whose size is {@code wide} and {@code high}. */
        void picture(String picture, double left, double top, double width, double height, int u, int v, int across, int down, int wide, int high);

        /** An item, a fluid…, {@code size} units wide. */
        void key(Key key, double left, double top, double size);

        /** Only inside of it from now on. */
        void clip(int left, int top, int right, int bottom);

        void unclip();

        /** All that comes after it lies over all that was drawn, things too. */
        void raise();

        /** Beside the mouse, over everything. */
        void tip(List<String> lines, int mouseX, int mouseY);
    }

    private final Surface surface;
    private double x, y, scale = 1;
    private final Deque<double[]> before = new ArrayDeque<>();
    private int[] clip;

    public Brush(Surface surface) {
        this.surface = surface;
        Hovers.begin(0, 0);
    }

    /** What comes after it is moved, and scaled from there, until {@link #back}. */
    public void to(double left, double top, double scale) {
        before.push(new double[]{x, y, this.scale});
        x += left * this.scale;
        y += top * this.scale;
        this.scale *= scale;
    }

    public void back() {
        double[] was = before.pop();
        x = was[0];
        y = was[1];
        scale = was[2];
    }

    public void fill(double left, double top, double width, double height, int argb) {
        surface.fill(x + left * scale, y + top * scale, x + (left + width) * scale, y + (top + height) * scale, argb);
    }

    public void text(String text, double left, double top, int argb) {
        surface.text(text, x + left * scale, y + top * scale, scale, argb);
    }

    public void line(double x1, double y1, double x2, double y2, double width, int argb) {
        surface.line(x + x1 * scale, y + y1 * scale, x + x2 * scale, y + y2 * scale, width * scale, argb);
    }

    public void picture(String picture, double left, double top, double width, double height, int u, int v, int across, int down, int wide, int high) {
        if (width > 0 && height > 0)
            surface.picture(picture, x + left * scale, y + top * scale, width * scale, height * scale, u, v, across, down, wide, high);
    }

    public void key(Key key, double left, double top, double size) {
        double wide = size * scale, fromLeft = x + left * scale, fromTop = y + top * scale;
        surface.key(key, fromLeft, fromTop, wide);
        if (clip == null || fromLeft + wide > clip[0] && fromTop + wide > clip[1] && fromLeft < clip[2] && fromTop < clip[3])
            Hovers.add(key, fromLeft, fromTop, wide);
    }

    /** In the window's own units, wherever the brush is. */
    public void clip(int left, int top, int right, int bottom) {
        surface.clip(left, top, right, bottom);
        clip = new int[]{left, top, right, bottom};
    }

    public void unclip() {
        surface.unclip();
        clip = null;
    }

    public void raise() {
        surface.raise();
    }

    public void tip(List<String> lines, int mouseX, int mouseY) {
        surface.tip(lines, mouseX, mouseY);
    }
}
