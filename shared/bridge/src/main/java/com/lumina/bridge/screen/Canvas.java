package com.lumina.bridge.screen;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;

/** Drawing on a screen, from its own upper left corner. Colours are ARGB. */
public interface Canvas {
    void fill(int left, int top, int width, int height, int argb);

    /** A piece of a 256 by 256 texture. */
    void image(String texture, int left, int top, int width, int height, int u, int v);

    /** Without a shadow. */
    void text(Text text, int left, int top, int argb);

    int width(Text text);

    /** An item, a fluid…, {@code size} wide. */
    void key(Key key, int left, int top, int size);

    /** As much of it as fits, with three dots where it is cut off. */
    void text(Text text, int left, int top, int width, int argb);
}
